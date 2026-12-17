package io.github.bahuauddimitri.bercail.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.bahuauddimitri.bercail.core.designsystem.PIXEL_9
import io.github.bahuauddimitri.bercail.core.designsystem.captureComponent
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcColors
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The companion's face, still, sign shown: one capture per mood. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PIXEL_9)
class BcFaceScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun capture(name: String, mood: BcFaceMood) = compose.captureComponent(name) {
        BcFace(mood, Modifier.size(420.dp, 200.dp).background(BcColors.screenSaver), animated = false)
    }

    @Test
    fun `au travail, les yeux concentrés correspondent à leur capture`() = capture("face_busy", BcFaceMood.Busy)

    @Test
    fun `en attente, le point d'interrogation correspond à sa capture`() = capture("face_waiting", BcFaceMood.Waiting)

    @Test
    fun `fini, la coche verte correspond à sa capture`() = capture("face_done", BcFaceMood.Done)

    @Test
    fun `en échec, les deux croix corail correspondent à leur capture`() = capture("face_failed", BcFaceMood.Failed)
}
