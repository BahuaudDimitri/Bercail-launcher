package io.github.bahuauddimitri.bercail.data.apps

import android.content.pm.LauncherApps
import android.graphics.Rect
import android.os.Bundle
import android.os.UserHandle
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowLauncherApps

/** Android's launcher service, which here only notes the shortcuts it is asked to start, and from where. */
@Implements(LauncherApps::class)
class StartedShortcuts : ShadowLauncherApps() {
    @Implementation
    override fun startShortcut(
        packageName: String,
        shortcutId: String,
        sourceBounds: Rect?,
        startActivityOptions: Bundle?,
        user: UserHandle
    ) {
        started += "$packageName/$shortcutId"
        bounds += sourceBounds
        options += startActivityOptions
    }

    companion object {
        val started = mutableListOf<String>()

        /** The place on the screen each start came from, in order; nothing when none was given. */
        val bounds = mutableListOf<Rect?>()

        /** The options Android was given with each start, in order. */
        val options = mutableListOf<Bundle?>()

        fun clear() {
            started.clear()
            bounds.clear()
            options.clear()
        }
    }
}
