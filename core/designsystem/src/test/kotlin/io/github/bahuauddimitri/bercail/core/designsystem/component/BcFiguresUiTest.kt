package io.github.bahuauddimitri.bercail.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isLessThan
import assertk.assertions.isNull
import io.github.bahuauddimitri.bercail.core.designsystem.brume.BcWeather
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcPastel
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/**
 * Times and numbers in figures of equal width (Outfit's `tnum`), so that they line up and do not jitter as they
 * change. Running text keeps its usual figures.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BcFiguresUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `en chiffres de même largeur, « 11 h 11 » et « 00 h 00 » sont aussi larges, sur Écoute comme sur le fil`() {
        val widths = widths(listOf(BcTextStyle.TrackTime, BcTextStyle.Micro), BcFigures.Tabular)

        widths.forEach { (ones, zeros) -> assertThat(ones).isEqualTo(zeros) }
    }

    @Test
    fun `le texte courant garde ses chiffres normaux, « 11 h 11 » y est plus étroit que « 00 h 00 »`() {
        val (ones, zeros) = widths(listOf(BcTextStyle.Body), BcFigures.Proportional).single()

        assertThat(ones).isLessThan(zeros)
        assertThat(features(ONES)).isNull()
    }

    @Test
    fun `les heures du fil et l'heure du réveil sont en chiffres de même largeur`() {
        show {
            BcTimeline(
                now = 0.1f,
                marks = listOf(BcTimelineMark(position = 0.15f, label = "09:30", next = true, title = "Café")),
                modifier = Modifier.height(400.dp).width(78.dp),
                end = BcTimelineEnd("07:15", "réveil · 9°", "Réveil demain à 07:15")
            )
        }

        assertThat(features("09:30")).isEqualTo(TNUM)
        assertThat(features("07:15")).isEqualTo(TNUM)
        assertThat(features("réveil · 9°")).isEqualTo(TNUM)
    }

    @Test
    fun `la bulle qui nomme le rendez-vous sous le doigt écrit son heure en chiffres de même largeur`() {
        show {
            Box(Modifier.padding(top = 120.dp).width(400.dp), contentAlignment = Alignment.TopEnd) {
                BcTimeline(
                    now = 0.1f,
                    marks = listOf(BcTimelineMark(position = 0.47f, label = "15:00", title = "Point design")),
                    modifier = Modifier.height(400.dp).width(78.dp).testTag(LINE),
                    onOpenDay = {},
                    onOpenMark = {}
                )
            }
        }

        compose.onNodeWithTag(LINE).performTouchInput { down(Offset(centerX, height * 0.47f)) }

        assertThat(features("15:00 · Point design")).isEqualTo(TNUM)
    }

    @Test
    fun `les heures de la journée et de la recherche tombent en colonne`() {
        show {
            Column {
                BcDayList(listOf(BcDayEntry("cafe", "09:30", "Café avec Tom", BcDayMark.Next)), onOpen = {})
                BcListRow("Stand-up", onClick = {}, leading = BcLeading.Time("08:00"))
            }
        }

        assertThat(features("09:30")).isEqualTo(TNUM)
        assertThat(features("08:00")).isEqualTo(TNUM)
    }

    @Test
    fun `sous l'arc d'Écoute, le temps écoulé et la durée sont en chiffres de même largeur`() {
        show { BcArcProgress(progress = 0.3f, elapsed = "1:12", duration = "3:40", onSeek = {}) }

        assertThat(features("1:12")).isEqualTo(TNUM)
        assertThat(features("3:40")).isEqualTo(TNUM)
    }

    @Test
    fun `la température de la météo est en chiffres de même largeur`() {
        show { BcWeatherLine("11° · Ciel dégagé ce matin", BcWeather.Clear) }

        assertThat(features("11° · Ciel dégagé ce matin")).isEqualTo(TNUM)
    }

    @Test
    fun `les messages non lus et l'état des commandes de la maison sont en chiffres de même largeur`() {
        show {
            Column {
                BcRing("Tous", BcRingMark.Icon(BcIcons.Chat), {}, unread = 12)
                BcRing("Salon", "60 %", BcRingMark.Icon(BcIcons.Lamp), BcPastel.Apricot, on = true, onToggle = {})
                BcSummaryRow("Léa, Tom", BcSummaryLeading.Dots(emptyList()), onClick = {}, strong = "2 non lus")
                BcSummaryRow("Volets", BcSummaryLeading.Icon(BcIcons.House), onClick = {}, aside = "Salon 60 %")
            }
        }

        assertThat(features("12")).isEqualTo(TNUM)
        assertThat(features("Salon · 60 %")).isEqualTo(TNUM)
        assertThat(features("2 non lus · Léa, Tom")).isEqualTo(TNUM)
        assertThat(features("Salon 60 %")).isEqualTo(TNUM)
    }

    private fun show(content: @Composable () -> Unit) = compose.setContent { BcTheme { content() } }

    /** The OpenType features the text [text] is drawn with: "tnum" for figures of equal width. */
    private fun features(text: String): String? {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single().layoutInput.style.fontFeatureSettings
    }

    /** The widths of « 11:11 » and « 00:00 », written in each of [styles]. */
    private fun widths(styles: List<BcTextStyle>, figures: BcFigures): List<Pair<Dp, Dp>> {
        show {
            Column {
                styles.forEach { style ->
                    BcText(ONES, Modifier.testTag(ONES + style), style = style, figures = figures)
                    BcText(ZEROS, Modifier.testTag(ZEROS + style), style = style, figures = figures)
                }
            }
        }
        return styles.map { style ->
            compose.onNodeWithTag(ONES + style).getUnclippedBoundsInRoot().width to
                compose.onNodeWithTag(ZEROS + style).getUnclippedBoundsInRoot().width
        }
    }

    private companion object {
        const val ONES = "11:11"
        const val ZEROS = "00:00"
        const val TNUM = "tnum"
        const val LINE = "line"
    }
}
