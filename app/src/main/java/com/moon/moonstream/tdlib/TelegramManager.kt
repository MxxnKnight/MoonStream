package com.moon.moonstream.tdlib

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi

class TelegramManager private constructor(private val context: Context) {

    private var client: Client? = null

    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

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

    suspend fun <T : TdApi.Object> send(query: TdApi.Function<T>): Result<T> =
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


