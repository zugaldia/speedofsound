package com.zugaldia.speedofsound.app.portals

import com.zugaldia.speedofsound.core.desktop.portals.PortalsGateway
import com.zugaldia.stargate.sdk.globalshortcuts.ShortcutActivation
import com.zugaldia.speedofsound.core.desktop.settings.SettingsClient
import com.zugaldia.stargate.sdk.isSandboxed
import com.zugaldia.stargate.sdk.request.PortalRequestException
import com.zugaldia.stargate.sdk.request.RequestResponse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory

class PortalsSessionManager(
    private val portalsClient: PortalsGateway,
    private val settingsClient: SettingsClient,
    initialSessionDisconnected: Boolean = true,
    initialRemoteDesktopStatus: RemoteDesktopStatus = RemoteDesktopStatus.NeedToken,
) {
    private val logger = LoggerFactory.getLogger(PortalsSessionManager::class.java)

    private var portalsEventsJob: Job? = null
    private var sessionStartJob: Job? = null

    private val _isSessionDisconnected = MutableStateFlow(initialSessionDisconnected)
    val isSessionDisconnected: StateFlow<Boolean> = _isSessionDisconnected.asStateFlow()

    private val _remoteDesktopStatus = MutableStateFlow(initialRemoteDesktopStatus)
    val remoteDesktopStatus: StateFlow<RemoteDesktopStatus> = _remoteDesktopStatus.asStateFlow()

    private val _shortcutActivated = MutableSharedFlow<ShortcutActivation>(extraBufferCapacity = 1)
    val shortcutActivated: Flow<ShortcutActivation> = _shortcutActivated.asSharedFlow()

    fun initialize(scope: CoroutineScope) {
        scope.launch {
            // Registration must happen before any other portal call.
            // Otherwise, registration will result in an error.
            if (!isSandboxed()) {
                portalsClient.registerApplication()
            }

            // Attempt to create the Global Shortcuts session at startup on a best-effort basis.
            // Some desktop environments do not support this portal, failure is expected and non-fatal.
            portalsClient.createGlobalShortcutsSession()
                .onFailure { logger.warn("Global Shortcuts session creation failed: {}", it.message) }
                .onSuccess {
                    logger.info("Global Shortcuts session created successfully.")
                    // If the user previously configured a shortcut, rebind it silently on startup.
                    // (System UI is only shown to the user the first time.)
                    if (settingsClient.getShortcutConfigured()) {
                        portalsClient.bindGlobalShortcuts()
                            .onSuccess { logger.info("Global shortcut rebound successfully.") }
                            .onFailure { logger.warn("Failed to rebind global shortcut: {}", it.message) }
                    }
                    scope.launch {
                        portalsClient.observeShortcutActivated().collect { _shortcutActivated.emit(it) }
                    }
                }

            // We can still use portals even if registration above fails.
            // (Some portals might not work, e.g. Global Shortcuts, or have degraded experience though).
            val token = settingsClient.getPortalsRestoreToken()
            if (token.isBlank()) {
                logger.info("No previous session found.")
            } else {
                // The session is restored on demand (see [ensureSession]) rather than here, so that the
                // desktop does not show a screen sharing indicator while the app sits idle.
                logger.info("Session will be restored on demand.")
                _remoteDesktopStatus.value = RemoteDesktopStatus.Ready
            }
        }
    }

    fun startSession(scope: CoroutineScope, token: String? = null) {
        // Starting a session is asynchronous, and both the trigger action and the recording itself ask for
        // one. Without this guard the two calls race and leave an extra session open, which keeps the
        // desktop's screen sharing indicator lit.
        if (sessionStartJob?.isActive == true) {
            logger.info("A session start is already in progress, skipping.")
            return
        }

        sessionStartJob = scope.launch {
            val restoreToken = token?.ifBlank { null }
            logger.info(
                restoreToken?.let { "Trying to restore the previous session" } ?: "Starting a new session"
            )
            portalsClient.startRemoteDesktopSession(restoreToken).onSuccess { response ->
                val newToken = response.restoreToken
                if (!newToken.isNullOrBlank()) {
                    logger.info("Got a fresh restore token.")
                    settingsClient.setPortalsRestoreToken(newToken)
                }
                collectPortalsEvents(scope)
                _remoteDesktopStatus.value = if (newToken.isNullOrBlank()) {
                    RemoteDesktopStatus.NeedToken
                } else {
                    RemoteDesktopStatus.Ready
                }
                _isSessionDisconnected.value = false
            }.onFailure { error ->
                logger.error("Failed to start portals session", error)
                val isCancelled = error is PortalRequestException && error.response == RequestResponse.CANCELLED
                _remoteDesktopStatus.value = if (isCancelled) {
                    RemoteDesktopStatus.NeedToken
                } else {
                    RemoteDesktopStatus.NotSupported
                }
                _isSessionDisconnected.value = true
                settingsClient.setPortalsRestoreToken("")
            }
        }
    }

    /**
     * Makes sure a remote desktop session is available before a dictation starts. This is a no-op unless
     * the session was released while idle (or closed by the desktop, e.g. after the screen was locked).
     */
    fun ensureSession(scope: CoroutineScope) {
        attemptReconnect(scope)
    }

    /**
     * Closes the remote desktop session once a dictation is over, so that the desktop stops showing the
     * screen sharing indicator. The stored restore token keeps the next session silent (no permission
     * dialog), so this is transparent to the user.
     */
    fun releaseSession(scope: CoroutineScope) {
        if (_isSessionDisconnected.value) return

        // Publish the state change before the close is dispatched, not after it completes: a dictation
        // triggered while the close is still in flight reads this flag to decide whether it needs to
        // restore the session, and would otherwise skip the restore and have nothing to type through.
        _isSessionDisconnected.value = true
        portalsEventsJob?.cancel()
        portalsEventsJob = null
        scope.launch {
            withContext(Dispatchers.IO) { portalsClient.stopRemoteDesktopSession() }
                .onFailure { logger.warn("Failed to close the remote desktop session: {}", it.message) }
        }
    }

    fun attemptReconnect(scope: CoroutineScope) {
        if (_isSessionDisconnected.value && _remoteDesktopStatus.value != RemoteDesktopStatus.NotSupported) {
            logger.info("Portal session disconnected, attempting to reconnect.")
            val restoreToken = settingsClient.getPortalsRestoreToken()
            startSession(scope, restoreToken.ifBlank { null })
        }
    }

    private fun collectPortalsEvents(scope: CoroutineScope) {
        portalsEventsJob?.cancel()
        portalsEventsJob = scope.launch {
            portalsClient.sessionClosedEvents.collect { event ->
                logger.warn("Remote desktop portal session has been closed: $event")
                _isSessionDisconnected.value = true
            }
        }
    }

    fun shutdown() {
        logger.info("Shutting down portals session manager")
        portalsEventsJob?.cancel()
        portalsEventsJob = null
    }
}
