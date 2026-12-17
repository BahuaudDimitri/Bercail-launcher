package io.github.bahuauddimitri.bercail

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
 * listens to the PC over Bluetooth (sideways only) and shows its last word. The end of the dream stops everything.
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
                            showListening = SHOWS_COMPANION_LISTENING,
                            minutes = sources.clock.minutes,
                            onDisabled = ::finish
                        )
                    }
                }
            }
        )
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
