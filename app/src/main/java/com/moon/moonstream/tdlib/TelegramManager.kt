package com.moon.moonstream.tdlib

import android.content.Context
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.resume
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi

class TelegramManager private constructor(private val context: Context) {

    private var client: Client? = null

    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    // Telegram safety gate (moon 2026-12-22, after the account freeze):
    // server-facing requests are paced, and a FloodWait answer pauses
    // every later server request instead of letting loops hammer on.
    private val paceMutex = Mutex()
    private var lastServerRequestAt = 0L
    @Volatile private var floodCooldownUntil = 0L

    private var apiId: Int = 0
    private var apiHash: String = ""
    private var isWaitingForParameters = false

    init {
        val prefs = context.getSharedPreferences("moonstream_tdlib", Context.MODE_PRIVATE)
        apiId = prefs.getInt("api_id", 0)
        apiHash = prefs.getString("api_hash", "") ?: ""
    }

    fun setApiCredentials(apiId: Int, apiHash: String) {
        this.apiId = apiId
        this.apiHash = apiHash
        context.getSharedPreferences("moonstream_tdlib", Context.MODE_PRIVATE)
            .edit()
            .putInt("api_id", apiId)
            .putString("api_hash", apiHash)
            .apply()

        if (isWaitingForParameters && apiId != 0 && apiHash.isNotBlank()) {
            sendParameters()
        }
    }

    fun start() {
        if (client != null) return
        // One-time wipe (moon 2026-12-17): the cached scan history
        // had grown to 79 MB and the library DB already holds the
        // index. Wiping the TDLib dir forces one fresh login; scan
        // history then comes from the network. The message cache
        // stays off (see sendParameters), so it does not regrow.
        val prefs = context.getSharedPreferences("moonstream_tdlib", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("tdlib_msgdb_restore_v2", false)) {
            java.io.File(context.filesDir, "tdlib").deleteRecursively()
            prefs.edit().putBoolean("tdlib_msgdb_restore_v2", true).apply()
            context.getSharedPreferences("moonstream_prefs", Context.MODE_PRIVATE)
                .edit().putBoolean("logged_in", false).apply()
            Log.i("TelegramManager", "TDLib database wiped, message database restored")
        }

        try { client = Client.create({ update -> handleUpdate(update) }, { error -> Log.e("TelegramManager", "Update exception", error) }, { error -> Log.e("TelegramManager", "Default exception", error) }) } catch (t: Throwable) { Log.e("TelegramManager", "Failed to start TDLib client", t) }
    }

    private fun handleUpdate(update: TdApi.Object) {
        when (update) {
            is TdApi.UpdateAuthorizationState -> {
                when (val state = update.authorizationState) {
                    is TdApi.AuthorizationStateWaitTdlibParameters -> {
                        isWaitingForParameters = true
                        // Only send parameters if we already have api credentials
                        if (apiId != 0 && apiHash.isNotBlank()) {
                            sendParameters()
                        }
                    }
                    is TdApi.AuthorizationStateWaitPhoneNumber -> {
                        isWaitingForParameters = false
                        _authState.value = AuthState.WaitingPhoneNumber
                    }
                    is TdApi.AuthorizationStateWaitCode -> {
                        _authState.value = AuthState.WaitingCode
                    }
                    is TdApi.AuthorizationStateWaitPassword -> {
                        _authState.value = AuthState.WaitingPassword(state.passwordHint ?: "")
                    }
                    is TdApi.AuthorizationStateReady -> {
                        _authState.value = AuthState.Ready
                    }
                    is TdApi.AuthorizationStateLoggingOut -> {
                        _authState.value = AuthState.LoggedOut
                    }
                    is TdApi.AuthorizationStateClosed -> {
                        _authState.value = AuthState.LoggedOut
                        client = null
                    }
                    else -> {}
                }
            }
        }
    }

    private fun sendParameters() {
        isWaitingForParameters = false
        val parameters = TdApi.SetTdlibParameters().apply {
            databaseDirectory = context.filesDir.absolutePath + "/tdlib"
            filesDirectory = context.filesDir.absolutePath + "/tdlib_files"
            databaseEncryptionKey = ByteArray(0)
            useFileDatabase = true
            useChatInfoDatabase = true
            // No message cache (moon 2026-12-19): the message database was
            // the part that kept growing with every scan, and the app does
            // not need it — file ids are resolved on demand with GetMessage
            // and drop out of the cache when TDLib replaces them. Chat info
            // stays on, so GetChat and the chat list work without waiting
            // for the server, and login survives a restart.
            useMessageDatabase = false
            useSecretChats = false
            apiId = this@TelegramManager.apiId
            apiHash = this@TelegramManager.apiHash
            systemLanguageCode = "en"
            deviceModel = "MoonStream"
            systemVersion = "Android"
            applicationVersion = "0.15.221"
        }
        client?.send(parameters, null)
    }

    fun setPhoneNumber(phone: String) {
        client?.send(TdApi.SetAuthenticationPhoneNumber(phone, null), null)
    }

    fun checkCode(code: String) {
        client?.send(TdApi.CheckAuthenticationCode(code), null)
    }

    fun checkPassword(password: String) {
        client?.send(TdApi.CheckAuthenticationPassword(password), null)
    }

    fun logout() {
        client?.send(TdApi.LogOut(), null)
    }

    /** Requests that can reach Telegram's servers. Local TDLib reads
     *  (GetFile, ReadFilePart, GetChat) and playback downloads
     *  are not paced: pacing those would only stall the player. */
    private fun isServerFacing(query: TdApi.Function<*>): Boolean =
        query is TdApi.GetChatHistory ||
            query is TdApi.GetMessage ||
            query is TdApi.SearchChatMessages ||
            query is TdApi.LoadChats ||
            query is TdApi.CreateSupergroupChat ||
            query is TdApi.SendMessage ||
            query is TdApi.DeleteMessages

    /** Seconds Telegram asked us to wait, or null when this error is
     *  not a flood/rate-limit answer. Telegram sends FLOOD_WAIT_X
     *  (code 420) or "retry after X" (code 429); the number is a
     *  mandatory pause, never a hint to retry sooner. */
    private fun floodWaitSeconds(code: Int, message: String): Long? {
        val patterns = listOf(
            Regex("FLOOD_(?:PREMIUM_)?WAIT_(\\d+)", RegexOption.IGNORE_CASE),
            Regex("retry after (\\d+)", RegexOption.IGNORE_CASE),
            Regex("wait of (\\d+) seconds", RegexOption.IGNORE_CASE),
        )
        for (pattern in patterns) {
            pattern.find(message)?.groupValues?.get(1)?.toLongOrNull()?.let { return it }
        }
        return if (code == 420 || code == 429) 60L else null
    }

    /** Spaces server-facing request starts at least 400 ms apart and
     *  honours a running FloodWait cooldown. A cooldown longer than
     *  two minutes fails fast WITHOUT sending anything, so a loop
     *  stops instead of queueing up requests against the limit. */
    private suspend fun paceServerRequest(): Result<Unit> {
        paceMutex.withLock {
            val now = SystemClock.elapsedRealtime()
            val cooldownLeft = floodCooldownUntil - now
            if (cooldownLeft > 120_000L) {
                return Result.failure(
                    Exception(
                        "Telegram flood wait: ${cooldownLeft / 1000}s left, request not sent",
                    ),
                )
            }
            val wait = maxOf(lastServerRequestAt + 400L - now, cooldownLeft)
            if (wait > 0L) delay(wait)
            lastServerRequestAt = SystemClock.elapsedRealtime()
        }
        return Result.success(Unit)
    }

    private suspend fun <T : TdApi.Object> sendOnce(query: TdApi.Function<T>): Result<T> =
        suspendCancellableCoroutine { cont ->
            val c = client
            if (c == null) {
                cont.resume(Result.failure(IllegalStateException("TDLib client is not started")))
                return@suspendCancellableCoroutine
            }
            c.send(query) { result ->
                if (result is TdApi.Error) {
                    cont.resume(Result.failure(Exception("TDLib error ${result.code}: ${result.message}")))
                } else {
                    @Suppress("UNCHECKED_CAST")
                    cont.resume(Result.success(result as T))
                }
            }
        }

    suspend fun <T : TdApi.Object> send(query: TdApi.Function<T>): Result<T> {
        val serverFacing = isServerFacing(query)
        if (serverFacing) {
            val paced = paceServerRequest()
            if (paced.isFailure) {
                @Suppress("UNCHECKED_CAST")
                return paced as Result<T>
            }
        }
        var result = sendOnce(query)
        // One retry, only for a short flood wait on a server-facing
        // request, and only after the full wait Telegram named.
        // Longer waits are recorded as a cooldown and returned as a
        // failure so callers stop instead of retrying into the limit.
        val errorText = result.exceptionOrNull()?.message.orEmpty()
        val code = Regex("TDLib error (\\d+):").find(errorText)
            ?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val waitSeconds = if (result.isFailure) floodWaitSeconds(code, errorText) else null
        if (waitSeconds != null) {
            floodCooldownUntil =
                SystemClock.elapsedRealtime() + waitSeconds * 1000L
            Log.w(
                "TelegramManager",
                "Telegram flood wait ${waitSeconds}s — pausing server requests",
            )
            if (serverFacing && waitSeconds in 1L..60L) {
                delay(waitSeconds * 1000L + 1_000L)
                val paced = paceServerRequest()
                if (paced.isSuccess) result = sendOnce(query)
            }
        }
        return result
    }

    companion object {
        @Volatile
        private var INSTANCE: TelegramManager? = null

        fun getInstance(context: Context): TelegramManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: TelegramManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}

sealed class AuthState {
    object Idle : AuthState()
    object WaitingPhoneNumber : AuthState()
    object WaitingCode : AuthState()
    data class WaitingPassword(val hint: String) : AuthState()
    object Ready : AuthState()
    object LoggedOut : AuthState()
}


