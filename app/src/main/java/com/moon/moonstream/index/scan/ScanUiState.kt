package com.moon.moonstream.index.scan

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * App-level scan state. A singleton object (not screen-local) so the scan
 * keeps its progress when the user navigates to Server / Library / Settings
 * — or when the app goes to the background. The Channels screen's scan
 * panel and per-channel progress bars observe these flows.
 */
object ScanUiState {

    enum class ChState { IDLE, SCANNING, DONE, FAILED }

    data class ChProgress(
        val channelId: Long,
        val title: String,
        /** 0f..1f while scanning */
        val progress: Float,
        val state: ChState,
    )

    data class Totals(
        val indexed: Int,
        val existing: Int,
        val unmatched: Int,
        val checked: Int,
    )

    private val _channels = MutableStateFlow<Map<Long, ChProgress>>(emptyMap())
    val channels: StateFlow<Map<Long, ChProgress>> = _channels.asStateFlow()

    private val _totals = MutableStateFlow(Totals(0, 0, 0, 0))
    val totals: StateFlow<Totals> = _totals.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _panelVisible = MutableStateFlow(false)
    val panelVisible: StateFlow<Boolean> = _panelVisible.asStateFlow()

    /** Why the last run stopped early / which channels failed, shown in
     *  the scan panel instead of a false "finished" (moon 2026-12-23). */
    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _panelFinished = MutableStateFlow(false)
    val panelFinished: StateFlow<Boolean> = _panelFinished.asStateFlow()

    /** Re-check run progress (moon's 2026-11-14): done/total files. Null
     *  when no re-check is running. Survives finishRun on purpose — the
     *  results panel reads it to say "Re-check finished" instead of
     *  "Last scan finished"; cleared by the next run or a dismiss. */
    data class RecheckState(val done: Int, val total: Int)

    private val _recheck = MutableStateFlow<RecheckState?>(null)
    val recheck: StateFlow<RecheckState?> = _recheck.asStateFlow()

    /** Called by ScanService when a run starts. */
    fun beginRun(targets: List<Pair<Long, String>>) {
        _totals.value = Totals(0, 0, 0, 0)
        _channels.value = targets.associate { (id, title) ->
            id to ChProgress(id, title, 0f, ChState.SCANNING)
        }
        _scanning.value = true
        _panelFinished.value = false
        _panelVisible.value = true
        _recheck.value = null
        _errorMessage.value = null
    }

    /** Called by ScanService when a re-check run starts. */
    fun beginRecheck(total: Int) {
        _totals.value = Totals(0, 0, 0, 0)
        _channels.value = emptyMap()
        _scanning.value = true
        _panelFinished.value = false
        _panelVisible.value = true
        _recheck.value = RecheckState(0, total)
    }

    fun updateRecheck(done: Int) {
        _recheck.update { it?.copy(done = done) }
    }

    fun updateProgress(channelId: Long, progress: Float) {
        _channels.update { map ->
            map[channelId]?.let {
                map + (channelId to it.copy(progress = progress.coerceIn(0f, 1f)))
            } ?: map
        }
    }

    fun markFailed(channelId: Long) {
        _channels.update { map ->
            map[channelId]?.let {
                map + (channelId to it.copy(state = ChState.FAILED))
            } ?: map
        }
    }

    fun setError(message: String?) {
        _errorMessage.value = message
    }

    fun markDone(channelId: Long) {
        _channels.update { map ->
            map[channelId]?.let {
                map + (channelId to it.copy(progress = 1f, state = ChState.DONE))
            } ?: map
        }
    }

    fun addTotals(indexed: Int, existing: Int, unmatched: Int, checked: Int) {
        _totals.update {
            it.copy(
                indexed = it.indexed + indexed,
                existing = it.existing + existing,
                unmatched = it.unmatched + unmatched,
                checked = it.checked + checked,
            )
        }
    }

    /** Called by ScanService when the whole run finishes (or is cancelled). */
    fun finishRun() {
        _scanning.value = false
        _panelFinished.value = true
        // Library stats changed — channel rows cached by the UI are stale.
        _channelListVersion.value++
    }

    /**
     * Bumps whenever the underlying channel stats may have changed (scan
     * finished). Screens caching channel rows observe this to know when to
     * reload instead of refetching on every navigation.
     */
    private val _channelListVersion = MutableStateFlow(0)
    val channelListVersion: StateFlow<Int> = _channelListVersion.asStateFlow()

    /** Public bump for cases like restore-from-backup that change stats
     *  outside a scan run. */
    fun bumpChannelListVersion() {
        _channelListVersion.value++
    }

    /** User dismissed the results panel. */
    fun dismissPanel() {
        _panelVisible.value = false
        _recheck.value = null
        _errorMessage.value = null
        _panelFinished.value = false
        _channels.value = emptyMap()
    }
}
