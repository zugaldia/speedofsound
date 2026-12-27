package com.zugaldia.speedofsound.app

import com.zugaldia.speedofsound.app.screens.main.MainViewModel
import com.zugaldia.speedofsound.app.screens.main.MainWindow
import com.zugaldia.speedofsound.app.screens.welcome.WelcomeWindow
import com.zugaldia.speedofsound.app.settings.GioStore
import com.zugaldia.speedofsound.app.status.StatusNotifierService
import com.zugaldia.speedofsound.core.desktop.settings.PropertiesStore
import com.zugaldia.speedofsound.core.desktop.settings.SettingsClient
import com.zugaldia.speedofsound.core.desktop.settings.SettingsStore
import com.zugaldia.speedofsound.core.APPLICATION_ID
import com.zugaldia.speedofsound.core.APPLICATION_SHORT
import com.zugaldia.speedofsound.core.desktop.portals.PortalsClient
import org.gnome.adw.Adw
import org.gnome.adw.Application
import org.gnome.adw.StyleManager
import org.gnome.gdk.Display
import org.gnome.gio.ApplicationFlags
import org.gnome.gio.Resource
import org.gnome.gio.SimpleAction
import org.gnome.gtk.IconTheme
import org.slf4j.LoggerFactory

private val logger = LoggerFactory.getLogger("com.zugaldia.speedofsound.app.App")

fun main(args: Array<String>) {
    logger.info("Running application.")
    SosApplication(APPLICATION_ID, setOf(ApplicationFlags.DEFAULT_FLAGS)).run(args)
}

class SosApplication(applicationId: String, flags: Set<ApplicationFlags>) : Application(applicationId, flags) {
    private var mainWindow: MainWindow? = null
    private var isHoldingForHiddenStart = false
    private var statusNotifierService: StatusNotifierService? = null

    private lateinit var settingsClient: SettingsClient
    private lateinit var portalsClient: PortalsClient
    private lateinit var mainViewModel: MainViewModel

    init {
        onStartup {
            val adwVersion = "${Adw.getMajorVersion()}.${Adw.getMinorVersion()}.${Adw.getMicroVersion()}"
            logger.info("Application started with Adw v$adwVersion.")
            if (!isAdwVersionAtLeast(MIN_ADW_MAJOR_VERSION, MIN_ADW_MINOR_VERSION)) {
                logger.warn(
                    "Detected libadwaita v$adwVersion, but v$MIN_ADW_MAJOR_VERSION.$MIN_ADW_MINOR_VERSION " +
                            "or newer is required. The application might not work correctly."
                )
            }

            // Override the color scheme if SOS_COLOR_SCHEME is set. Users should leave this unset
            // and rely on system preferences instead. Intended for development and troubleshooting
            // to verify the app's appearance in both light and dark modes.
            getColorSchemeOverride()?.let { colorScheme ->
                StyleManager.getDefault().colorScheme = colorScheme
                logger.info("Color scheme override set to: $colorScheme")
            }

            settingsClient = SettingsClient(buildSettingsStore())
            portalsClient = PortalsClient()
            mainViewModel = MainViewModel(
                settingsClient,
                portalsClient,
                onShortcutTriggered = { handleTrigger() },
                onStatusIconChanged = { statusNotifierService?.refreshIcon() },
            )
            registerTriggerAction()
            registerLanguageActions()
        }

        onActivate {
            logger.info("Application activated.")
            loadIconResources()
            ensureMainWindow()
            ensureStatusNotifier()

            val isFirstLaunch = !settingsClient.getWelcomeScreenShown()
            if (isFirstLaunch) {
                WelcomeWindow(this) {
                    settingsClient.setWelcomeScreenShown(true)
                    presentMainWindow()
                }.present()
            } else if (!settingsClient.getStayHiddenOnActivation()) {
                presentMainWindow()
            } else if (!isHoldingForHiddenStart) {
                // Keep the app alive without a visible window. GApplication auto-quits
                // when its use-count drops to zero (no visible windows), hold() prevents
                // that until the user triggers the global shortcut for the first time.
                // https://github.com/zugaldia/speedofsound/issues/141
                hold()
                isHoldingForHiddenStart = true
            }
        }

        onShutdown {
            logger.info("Application shutting down.")
            statusNotifierService?.close()
            mainViewModel.shutdown()
        }
    }

    private fun loadIconResources() {
        // See: https://java-gi.org/getting-started/getting_started_14/#custom-svg-icons
        // Alternatively, we could install the resource file using Meson.
        val stream = SosApplication::class.java.getResourceAsStream("/$APPLICATION_SHORT.gresource") ?: run {
            logger.warn("Bundled gresource file not found, custom icons will not be available")
            return
        }

        Resource.fromData(stream.use { it.readBytes() }).resourcesRegister()
        Display.getDefault()?.let { display ->
            IconTheme.getForDisplay(display).addResourcePath("/icons")
        }
    }

    private fun buildSettingsStore(): SettingsStore {
        if (isGioStoreDisabled()) {
            logger.info("GIO settings store disabled via $ENV_DISABLE_GIO_STORE, using properties store")
            return PropertiesStore()
        }

        val gioStore = GioStore()
        return if (gioStore.isAvailable()) {
            logger.info("Using GIO settings store")
            gioStore
        } else {
            logger.info("GIO settings not available, falling back to properties store")
            PropertiesStore()
        }
    }

    private fun ensureMainWindow() {
        if (mainWindow == null) {
            mainWindow = MainWindow(this, mainViewModel, settingsClient, portalsClient)
        }
    }

    private fun ensureStatusNotifier() {
        if (statusNotifierService == null) {
            statusNotifierService = StatusNotifierService(
                onTrigger = { token ->
                    token?.let { mainWindow?.setStartupId(it) }
                    handleTrigger()
                },
                onOpen = { token ->
                    token?.let { mainWindow?.setStartupId(it) }
                    presentMainWindow()
                },
                onQuit = { quit() },
                isMonochrome = { settingsClient.getMonochromeStatusIcon() },
            ).also { it.connect() }
        }
    }

    private fun presentMainWindow() {
        if (isHoldingForHiddenStart) {
            release()
            isHoldingForHiddenStart = false
        }
        mainWindow?.present()
    }

    private fun handleTrigger() {
        ensureMainWindow()
        if (!settingsClient.getBackgroundRecording()) presentMainWindow()
        mainWindow?.let { mainViewModel.onTriggerAction() }
    }

    /**
     * Registers the trigger action to handle D-Bus calls from scripts/trigger.sh
     */
    private fun registerTriggerAction() {
        val triggerAction = SimpleAction(TRIGGER_ACTION, null)
        triggerAction.onActivate { handleTrigger() }
        addAction(triggerAction)
    }

    /**
     * Registers the D-Bus counterparts of the in-window Shift_L / Shift_R shortcuts. The selected language is not
     * persisted, so these are no-ops until the main window exists (e.g. when the D-Bus call itself starts the app).
     */
    private fun registerLanguageActions() {
        val primaryAction = SimpleAction(PRIMARY_LANGUAGE_ACTION, null)
        primaryAction.onActivate { mainWindow?.let { mainViewModel.onPrimaryLanguageSelected() } }
        addAction(primaryAction)

        val secondaryAction = SimpleAction(SECONDARY_LANGUAGE_ACTION, null)
        secondaryAction.onActivate { mainWindow?.let { mainViewModel.onSecondaryLanguageSelected() } }
        addAction(secondaryAction)
    }
}
