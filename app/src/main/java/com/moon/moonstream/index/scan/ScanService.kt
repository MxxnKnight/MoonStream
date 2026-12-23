package com.moon.moonstream.index.scan

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.moon.moonstream.R
import com.moon.moonstream.backend.BackendProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground service that runs [ScanManager] so a scan keeps going when the
 * user navigates to another screen — or puts the app in the background.
 * (moon's finding #1: the old fake scan died with the Channels screen.)
 *
 * This is a NEW service; the existing MoonStreamServerService (moon's AI,
 * Phase 4) is untouched.
 */
class ScanService : Service() {

    companion object {
        private const val TAG = "ScanService"
        private const val ACTION_START = "com.moon.moonstream.index.scan.START"
        private const val ACTION_STOP = "com.moon.moonstream.index.scan.STOP"
        private const val ACTION_RECHECK = "com.moon.moonstream.index.scan.RECHECK"
        private const val NOTIF_ID = 42
        private const val CHANNEL_ID = "moonstream_scan"

        private const val EXTRA_IDS = "ids"
        private const val EXTRA_TITLES = "titles"
        private const val EXTRA_ANIME = "anime"
        private const val EXTRA_MANUAL = "manual"
        private const val EXTRA_MODE = "mode"

        /** Starts a scan run. Safe to call from any screen. */
        fun start(context: Context, targets: List<ScanTarget>, mode: ScanMode) {
            if (targets.isEmpty()) return
            val intent = Intent(context, ScanService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_IDS, targets.map { it.channelId }.toLongArray())
                putExtra(EXTRA_TITLES, targets.map { it.title }.toTypedArray())
                putExtra(EXTRA_ANIME, targets.map { it.isAnime }.toBooleanArray())
                putExtra(EXTRA_MANUAL, targets.map { it.manualOnly }.toBooleanArray())
                putExtra(EXTRA_MODE, mode.name)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            // Same path as the notification Stop action, so the scan job
            // is cancelled cooperatively instead of only destroying the
            // service around work that may swallow cancellation.
            context.startService(
                Intent(context, ScanService::class.java).apply { action = ACTION_STOP },
            )
        }

        /** Starts a re-check of the unmatched list (moon's 2026-11-14). */
        fun startRecheck(context: Context) {
            val intent = Intent(context, ScanService::class.java).apply {
                action = ACTION_RECHECK
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var running = false
    @Volatile private var scanJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Stop-scan (moon's 2026-11-07): the notification's Stop action
        // and the Channels-screen Stop button land here. Cancel the scan
        // work, drop the notification and stop the service at once —
        // closing the app (or tapping Stop) now actually ends the scan.
        if (intent?.action == ACTION_STOP) {
            Log.i(TAG, "stop requested — cancelling scan")
            running = false
            scanJob?.cancel()
            ScanUiState.finishRun()
            com.moon.moonstream.util.AppLog.i("SCAN", "Stop pressed — cancelling scan")
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        val isRecheck = intent?.action == ACTION_RECHECK
        if (intent?.action != ACTION_START && !isRecheck) return START_NOT_STICKY
        if (running) {
            Log.i(TAG, "scan already running — ignoring duplicate start")
            return START_NOT_STICKY
        }
        running = true

        // Re-check (moon's 2026-11-14): same foreground service, same Stop
        // handling — but it re-runs the unmatched list instead of scanning
        // channels, then shares the post-run backup.
        if (isRecheck) {
            ensureChannel()
            startForegroundCompat(buildNotification("Re-checking unmatched files…", "MoonStream re-check"))
            scanJob = scope.launch {
                try {
                    ScanManager.recheckUnmatched(this@ScanService)
                    runAutoBackupIfChanged()
                } catch (e: CancellationException) {
                    Log.i(TAG, "re-check stopped")
                } catch (e: Exception) {
                    Log.e(TAG, "re-check run failed: ${e.message}")
                } finally {
                    running = false
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
            return START_NOT_STICKY
        }

        val ids = intent.getLongArrayExtra(EXTRA_IDS) ?: longArrayOf()
        val titles = intent.getStringArrayExtra(EXTRA_TITLES) ?: emptyArray()
        val anime = intent.getBooleanArrayExtra(EXTRA_ANIME) ?: BooleanArray(0)
        val manual = intent.getBooleanArrayExtra(EXTRA_MANUAL) ?: BooleanArray(0)
        val mode = try {
            ScanMode.valueOf(intent.getStringExtra(EXTRA_MODE) ?: "INCREMENTAL")
        } catch (e: Exception) {
            ScanMode.INCREMENTAL
        }
        val targets = ids.mapIndexed { i, id ->
            ScanTarget(
                id,
                titles.getOrElse(i) { "Channel" },
                anime.getOrElse(i) { false },
                manual.getOrElse(i) { false },
            )
        }
        if (targets.isEmpty()) {
            running = false
            stopSelf()
            return START_NOT_STICKY
        }

        ensureChannel()
        startForegroundCompat(buildNotification("Starting scan…"))

        scanJob = scope.launch {
            try {
                updateNotification("Scanning ${targets.size} channel(s)…")
                val completed = ScanManager.scanAll(
                    this@ScanService, BackendProvider.backend, targets, mode,
                )
                // Stopped early (frozen/deleted account): send nothing
                // more to Telegram, not even the backup.
                if (completed) runAutoBackupIfChanged()
            } catch (e: CancellationException) {
                Log.i(TAG, "scan stopped")
            } catch (e: Exception) {
                Log.e(TAG, "scan run failed: ${e.message}")
            } finally {
                running = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scanJob?.cancel()
        scope.cancel()
        running = false
        super.onDestroy()
    }

    /**
     * Post-run cloud backup (shared by scans and re-checks): pushes to
     * Telegram + Gist only when the library actually changed.
     */
    private suspend fun runAutoBackupIfChanged() {
        try {
            val prefs = getSharedPreferences("moonstream_prefs", Context.MODE_PRIVATE)
            val autoBackup = prefs.getBoolean("auto_backup_sync", true)
            if (autoBackup) {
                // Changed-only (moon's 2026-11-06): a scan that finds
                // nothing new must not push another copy. The content
                // hash ignores the timestamp, so an unchanged library
                // hashes identically. Telegram and Gist keep SEPARATE
                // hashes, so a failed push on one side retries on the
                // next scan even when the other side succeeded.
                val json = com.moon.moonstream.backup.BackupManager.buildBackupJson(this@ScanService)
                val hash = com.moon.moonstream.backup.BackupManager.contentHash(json)
                val lastHash = prefs.getString(
                    com.moon.moonstream.backup.BackupManager.PREF_LAST_BACKUP_HASH, null,
                )
                if (hash == lastHash) {
                    Log.i(TAG, "Library unchanged since last backup — skipping auto backup")
                } else {
                    Log.i(TAG, "Library changed — pushing post-scan automatic cloud backup")
                    val gz = com.moon.moonstream.backup.BackupManager.gzip(json.toString().toByteArray(Charsets.UTF_8))
                    val name = com.moon.moonstream.backup.BackupManager.backupFileName()
                    val result = com.moon.moonstream.backup.BackupManager.uploadBackupReplacingOld(
                        BackendProvider.backend, gz, name,
                    )
                    if (result.messageId != null && result.verified) {
                        prefs.edit()
                            .putLong("last_backup_at", System.currentTimeMillis())
                            .putString(com.moon.moonstream.backup.BackupManager.PREF_LAST_BACKUP_HASH, hash)
                            .apply()
                        Log.i(TAG, "Post-scan auto backup pushed (msg ${result.messageId})")
                    } else if (result.messageId != null) {
                        // Uploaded but unverified — old backups kept by
                        // the helper; do NOT stamp last_backup_at/hash,
                        // so the next scan retries the push.
                        Log.w(TAG, "Post-scan auto backup uploaded msg ${result.messageId} but unverified")
                    }
                }
                // Second backup (moon's 2026-11-06): GitHub Gist, same
                // changed-only rule, independent of Telegram's result.
                val gistToken = com.moon.moonstream.index.scan.ScanPrefs.getGistToken(this@ScanService)
                if (gistToken.isNotBlank()) {
                    val lastGistHash = prefs.getString(
                        com.moon.moonstream.backup.GistBackup.PREF_LAST_GIST_HASH, null,
                    )
                    if (hash == lastGistHash) {
                        Log.i(TAG, "Gist backup unchanged — skipping")
                    } else {
                        val gistGz = com.moon.moonstream.backup.BackupManager.gzip(json.toString().toByteArray(Charsets.UTF_8))
                        if (com.moon.moonstream.backup.GistBackup.push(this@ScanService, gistGz)) {
                            prefs.edit()
                                .putLong(com.moon.moonstream.backup.GistBackup.PREF_LAST_GIST_BACKUP_AT, System.currentTimeMillis())
                                .putString(com.moon.moonstream.backup.GistBackup.PREF_LAST_GIST_HASH, hash)
                                .apply()
                            Log.i(TAG, "Post-scan Gist backup pushed")
                        } else {
                            Log.w(TAG, "Post-scan Gist backup failed — will retry next scan")
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Post-scan auto backup failed", e)
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
            mgr.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Library scan",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply { description = "Shows while MoonStream scans your channels" },
            )
        }
    }

    private fun buildNotification(text: String, title: String = "MoonStream scan"): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_stat_scan)
            .setOngoing(true)
            // Stop-scan (moon's 2026-11-07): a Stop action right on the
            // notification, so the scan can be cancelled without
            // reopening the app. FLAG_IMMUTABLE is required on Android 12+.
            .addAction(R.drawable.ic_stat_stop, "Stop", stopPendingIntent())
            .build()

    private fun stopPendingIntent(): PendingIntent {
        val intent = Intent(this, ScanService::class.java).apply {
            action = ACTION_STOP
        }
        return PendingIntent.getService(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun startForegroundCompat(notif: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_ID,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            @Suppress("DEPRECATION")
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun updateNotification(text: String) {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        mgr.notify(NOTIF_ID, buildNotification(text))
    }
}
