package io.github.bahuauddimitri.bercail.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcFace
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcFaceMood
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcFaceWork
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcListRow
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcPanel
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcRowEmphasis
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcSectionLabel
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcSegmented
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcSettingRow
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcSwitch
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcColors

/** Interactive preview of the companion's face, directly from the settings without waiting for charging. */
@Composable
fun CompanionPreviewScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    var mood by rememberSaveable { mutableStateOf(BcFaceMood.Busy) }
    var workIndex by rememberSaveable { mutableIntStateOf(0) }
    var subagents by rememberSaveable { mutableStateOf(false) }
    var severalSessions by rememberSaveable { mutableStateOf(false) }
    var nightDim by rememberSaveable { mutableStateOf(false) }
    val selectedWork = if (mood == BcFaceMood.Busy) WORK_OPTIONS[workIndex].second else null
    val sessions = if (severalSessions) listOf(mood, BcFaceMood.Busy, BcFaceMood.Waiting) else emptyList()
    val waiting = if (mood == BcFaceMood.Waiting && severalSessions) SAMPLE_WAITING else 0
    BcPanel("Aperçu du visage", onBack, backDescription = "Retour aux réglages", modifier = modifier) {
        Box(Modifier.fillMaxWidth().height(PREVIEW_HEIGHT).background(BcColors.screenSaver)) {
            BcFace(
                mood = mood,
                modifier = Modifier.fillMaxWidth().height(PREVIEW_HEIGHT),
                waiting = waiting,
                sessions = sessions,
                work = selectedWork,
                subagents = if (mood == BcFaceMood.Busy && subagents) SAMPLE_SUBAGENTS else 0,
                lead = if (severalSessions) 0 else -1,
                dimmed = nightDim
            )
        }
        BcSectionLabel("Expression")
        MOOD_OPTIONS.forEach { (label, entry) ->
            BcListRow(
                title = label,
                onClick = { mood = entry },
                emphasis = if (mood == entry) BcRowEmphasis.Accent else BcRowEmphasis.Normal
            )
        }
        BcSectionLabel("Options")
        if (mood == BcFaceMood.Busy) {
            BcSettingRow("Activité") {
                BcSegmented(
                    options = WORK_OPTIONS.map { it.first },
                    selected = workIndex,
                    onSelect = { workIndex = it }
                )
            }
            BcSettingRow(
                title = SUBAGENTS_TITLE,
                subtitle = "Points satellites pendant le travail",
                trailing = { BcSwitch(subagents, { subagents = it }, contentDescription = SUBAGENTS_TITLE) }
            )
        }
        BcSettingRow(
            title = SESSIONS_TITLE,
            subtitle = "Affiche trois témoins sous les yeux",
            trailing = { BcSwitch(severalSessions, { severalSessions = it }, contentDescription = SESSIONS_TITLE) }
        )
        BcSettingRow(
            title = NIGHT_TITLE,
            subtitle = "Atténuation douce la nuit",
            trailing = { BcSwitch(nightDim, { nightDim = it }, contentDescription = NIGHT_TITLE) }
        )
    }
}

private val PREVIEW_HEIGHT = 180.dp
private const val SAMPLE_SUBAGENTS = 2
private const val SAMPLE_WAITING = 2
private const val SUBAGENTS_TITLE = "Sous-agents"
private const val SESSIONS_TITLE = "Plusieurs sessions"
private const val NIGHT_TITLE = "Luminosité de nuit"

private val MOOD_OPTIONS = listOf(
    "Travaille" to BcFaceMood.Busy,
    "T'attend" to BcFaceMood.Waiting,
    "A fini" to BcFaceMood.Done,
    "Échec" to BcFaceMood.Failed,
    "Somnole" to BcFaceMood.Sleepy,
    "Dort" to BcFaceMood.Asleep
)

private val WORK_OPTIONS = listOf(
    "Lit" to BcFaceWork.Read,
    "Réfléchit" to BcFaceWork.Think,
    "Code" to BcFaceWork.Code
)
