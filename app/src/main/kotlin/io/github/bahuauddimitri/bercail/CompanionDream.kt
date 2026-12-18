package io.github.bahuauddimitri.bercail

import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.ActivityInfo
import android.service.dreams.DreamService
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import io.github.bahuauddimitri.bercail.feature.companion.CompanionRoute
import kotlinx.coroutines.flow.map

/**
 * The companion of the desk: Android's screen saver, which Android alone starts, while the phone charges. The
 * exception to "everything stops when the home screen is hidden": between the start and the end of the dream, it
 * reads the accelerometer, listens to the PC over Bluetooth (sideways only) and shows its last word. The end of the
 * dream stops everything. It stays upright, like the home screen and the lock screen: Android then never turns the
 * screen when it starts or ends, which froze the Pixel for two seconds.
 */
class CompanionDream :
    DreamService(),
    LifecycleOwner,
    SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedState.performRestore(null)
        registry.currentState = Lifecycle.State.CREATED
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // A touch wakes the phone up, as with any screen saver; the screen stays in full screen, pure black.
        isInteractive = false
        isFullscreen = true
        window.setBackgroundDrawableResource(android.R.color.black)
        stayUpright()
        window.decorView.setViewTreeLifecycleOwner(this)
        window.decorView.setViewTreeSavedStateRegistryOwner(this)
        val sources = (application as BercailApplication).sources
        val enabled = sources.settings.settings.map { it.companionEnabled }
        // Turned off in the settings, the companion gives the screen back to Android at once.
        setContentView(
            ComposeView(this).apply {
                setContent {
                    BcTheme {
                        CompanionRoute(
                            sources.companion,
                            enabled,
                            sources.desk.side,
                            showListening = SHOWS_COMPANION_LISTENING,
                            minutes = sources.clock.minutes,
                            onDisabled = ::finish
                        )
                    }
                }
            }
        )
    }

    /**
     * Since Android 12 the screen saver lives in an activity of the system, whose window this is: asked there, and on
     * the window itself for older ways of hosting it.
     */
    @SuppressLint("SourceLockedOrientationActivity") // Like the home screen: upright on purpose, see above.
    private fun stayUpright() {
        (window.context as? Activity)?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        window.attributes = window.attributes.apply { screenOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        registry.currentState = Lifecycle.State.RESUMED
    }

    override fun onDreamingStopped() {
        registry.currentState = Lifecycle.State.CREATED
        super.onDreamingStopped()
    }

    override fun onDestroy() {
        registry.currentState = Lifecycle.State.DESTROYED
        super.onDestroy()
    }
}
