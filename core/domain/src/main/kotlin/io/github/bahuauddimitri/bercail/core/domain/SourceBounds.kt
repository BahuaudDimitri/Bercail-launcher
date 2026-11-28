package io.github.bahuauddimitri.bercail.core.domain

/**
 * Where on the screen the thing touched to open an app is (a dock icon, a row of the search), in pixels of the
 * screen: the app grows out of it until it fills the screen. Without it, an app opens as Android opens it.
 */
data class SourceBounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}
