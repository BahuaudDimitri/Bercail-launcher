package io.github.bahuauddimitri.bercail.core.designsystem.component

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcColors
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcType
import io.github.bahuauddimitri.bercail.core.designsystem.theme.LocalBcContentColor
import io.github.bahuauddimitri.bercail.core.designsystem.theme.withTabularFigures

/** The named text styles a screen can use. */
enum class BcTextStyle(internal val style: TextStyle) {
    AgendaTitle(BcType.agendaTitle),
    Display(BcType.display),
    Headline(BcType.headline),
    SheetTitle(BcType.sheetTitle),
    TitleLight(BcType.titleLight),
    ListTitle(BcType.listTitle),
    Title(BcType.title),
    Body(BcType.body),
    BodyStrong(BcType.bodyStrong),
    TrackTime(BcType.trackTime),
    Message(BcType.message),
    BodySmall(BcType.bodySmall),
    Caption(BcType.caption),
    Button(BcType.button),
    Label(BcType.label),
    LabelStrong(BcType.labelStrong),
    LabelSmall(BcType.labelSmall),
    ListSubtitle(BcType.listSubtitle),
    SectionLabel(BcType.sectionLabel),
    Initials(BcType.initials),
    ListInitial(BcType.listInitial),
    Badge(BcType.badge),
    Micro(BcType.micro)
}

/** The text colors a screen can use. */
enum class BcTextColor(internal val color: Color) {
    Primary(BcColors.text),
    Muted(BcColors.textMuted),
    Faint(BcColors.textFaint),
    OnPastel(BcColors.onPastel),
    OnLight(BcColors.onLight)
}

/**
 * How the digits of a text are drawn. [Proportional] in running text; [Tabular], every digit of the same width, for
 * times, durations, temperatures, percentages and counts: they fall in a column and do not jitter as they change.
 */
enum class BcFigures { Proportional, Tabular }

/**
 * Text in Outfit. Without [color], it takes the color of the surface it sits on
 * (light on glass, dark on a pastel tile). Long text ends with an ellipsis. Times and numbers take
 * [BcFigures.Tabular].
 */
@Composable
fun BcText(
    text: String,
    modifier: Modifier = Modifier,
    style: BcTextStyle = BcTextStyle.Body,
    color: BcTextColor? = null,
    maxLines: Int = Int.MAX_VALUE,
    textAlign: TextAlign? = null,
    figures: BcFigures = BcFigures.Proportional
) {
    val resolved = color?.color ?: LocalBcContentColor.current
    val shape = if (figures == BcFigures.Tabular) style.style.withTabularFigures() else style.style
    BasicText(
        text = text,
        modifier = modifier,
        style = shape.copy(color = resolved, textAlign = textAlign ?: TextAlign.Unspecified),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}
