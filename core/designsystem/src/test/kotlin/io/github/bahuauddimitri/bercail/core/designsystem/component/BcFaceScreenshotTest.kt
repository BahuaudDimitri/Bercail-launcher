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

/** The companion's face, still, sign shown: one capture per mood, and one with several sessions. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PIXEL_9)
class BcFaceScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun capture(name: String, mood: BcFaceMood, waiting: Int = 0, sessions: List<BcFaceMood> = emptyList()) =
        compose.captureComponent(name) {
            BcFace(
                mood,
                Modifier.size(420.dp, 200.dp).background(BcColors.screenSaver),
                animated = false,
                waiting = waiting,
                sessions = sessions
            )
        }

    @Test
    fun `au travail, les yeux concentrés correspondent à leur capture`() = capture("face_busy", BcFaceMood.Busy)

    @Test
    fun `en attente, le point d'interrogation correspond à sa capture`() = capture("face_waiting", BcFaceMood.Waiting)

    @Test
    fun `fini, la coche verte correspond à sa capture`() = capture("face_done", BcFaceMood.Done)

    @Test
    fun `en échec, les deux croix corail correspondent à leur capture`() = capture("face_failed", BcFaceMood.Failed)

    @Test
    fun `somnolent, les yeux mi-clos correspondent à leur capture`() = capture("face_sleepy", BcFaceMood.Sleepy)

    @Test
    fun `endormi, les yeux fermés correspondent à leur capture`() = capture("face_asleep", BcFaceMood.Asleep)

    @Test
    fun `trois sessions dont deux attendent, le nombre et les témoins correspondent à leur capture`() = capture(
        "face_sessions",
        BcFaceMood.Waiting,
        waiting = 2,
        sessions = listOf(BcFaceMood.Waiting, BcFaceMood.Busy, BcFaceMood.Waiting)
    )
}
