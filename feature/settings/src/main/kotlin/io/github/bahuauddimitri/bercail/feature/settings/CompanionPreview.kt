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
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcFaceScene
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcFaceVariant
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
    var variantIndex by rememberSaveable { mutableIntStateOf(0) }
    var workIndex by rememberSaveable { mutableIntStateOf(0) }
    var subagents by rememberSaveable { mutableStateOf(false) }
    var severalSessions by rememberSaveable { mutableStateOf(false) }
    var nightDim by rememberSaveable { mutableStateOf(false) }
    var activeScene by rememberSaveable { mutableStateOf<BcFaceScene?>(null) }
    var sceneNonce by rememberSaveable { mutableIntStateOf(0) }
    val state = PreviewState(
        mood = mood,
        variantIndex = variantIndex,
        workIndex = workIndex,
        flags = PreviewFlags(subagents, severalSessions, nightDim),
        scene = activeScene?.let { PreviewScene(it, sceneNonce) }
    )
    val actions = PreviewActions(
        onVariant = { variantIndex = it },
        onWork = { workIndex = it },
        onSubagents = { subagents = it },
        onSessions = { severalSessions = it },
        onNight = { nightDim = it }
    )
    BcPanel("Aperçu du visage", onBack, backDescription = "Retour aux réglages", modifier = modifier) {
        PreviewFace(state)
        BcSectionLabel("Expression")
        MOOD_OPTIONS.forEach { (label, entry) ->
            BcListRow(
                title = label,
                onClick = {
                    mood = entry
                    variantIndex = 0
                    activeScene = null
                },
                emphasis = if (mood == entry) BcRowEmphasis.Accent else BcRowEmphasis.Normal
            )
        }
        PreviewOptions(state, actions)
        PreviewScenes(activeScene) { scene ->
            activeScene = scene
            sceneNonce++
        }
    }
}

private data class PreviewFlags(val subagents: Boolean, val severalSessions: Boolean, val nightDim: Boolean)

private data class PreviewScene(val scene: BcFaceScene, val nonce: Int)

private data class PreviewState(
    val mood: BcFaceMood,
    val variantIndex: Int,
    val workIndex: Int,
    val flags: PreviewFlags,
    val scene: PreviewScene?
)

private class PreviewActions(
    val onVariant: (Int) -> Unit,
    val onWork: (Int) -> Unit,
    val onSubagents: (Boolean) -> Unit,
    val onSessions: (Boolean) -> Unit,
    val onNight: (Boolean) -> Unit
)

@Composable
private fun PreviewFace(state: PreviewState) {
    val selectedWork = if (state.mood == BcFaceMood.Busy) WORK_OPTIONS[state.workIndex].second else null
    val sessions = if (state.flags.severalSessions) {
        listOf(state.mood, BcFaceMood.Busy, BcFaceMood.Waiting)
    } else {
        emptyList()
    }
    val waiting = if (state.mood == BcFaceMood.Waiting && state.flags.severalSessions) SAMPLE_WAITING else 0
    Box(Modifier.fillMaxWidth().height(PREVIEW_HEIGHT).background(BcColors.screenSaver)) {
        BcFace(
            mood = state.mood,
            modifier = Modifier.fillMaxWidth().height(PREVIEW_HEIGHT),
            waiting = waiting,
            sessions = sessions,
            work = selectedWork,
            subagents = if (state.mood == BcFaceMood.Busy && state.flags.subagents) SAMPLE_SUBAGENTS else 0,
            lead = if (state.flags.severalSessions) 0 else -1,
            dimmed = state.flags.nightDim,
            variant = BcFaceVariant.entries[state.variantIndex],
            scene = state.scene?.scene,
            sceneNonce = state.scene?.nonce ?: 0
        )
    }
}

@Composable
private fun PreviewOptions(state: PreviewState, actions: PreviewActions) {
    BcSectionLabel("Options")
    BcSettingRow("Variante") {
        BcSegmented(
            options = variantLabels(state.mood),
            selected = state.variantIndex,
            onSelect = actions.onVariant
        )
    }
    if (state.mood == BcFaceMood.Busy) {
        BcSettingRow("Activité") {
            BcSegmented(
                options = WORK_OPTIONS.map { it.first },
                selected = state.workIndex,
                onSelect = actions.onWork
            )
        }
        BcSettingRow(
            title = SUBAGENTS_TITLE,
            subtitle = "Points satellites pendant le travail",
            trailing = { BcSwitch(state.flags.subagents, actions.onSubagents, contentDescription = SUBAGENTS_TITLE) }
        )
    }
    BcSettingRow(
        title = SESSIONS_TITLE,
        subtitle = "Affiche trois témoins sous les yeux",
        trailing = { BcSwitch(state.flags.severalSessions, actions.onSessions, contentDescription = SESSIONS_TITLE) }
    )
    BcSettingRow(
        title = NIGHT_TITLE,
        subtitle = "Atténuation douce la nuit",
        trailing = { BcSwitch(state.flags.nightDim, actions.onNight, contentDescription = NIGHT_TITLE) }
    )
}

@Composable
private fun PreviewScenes(active: BcFaceScene?, onPlay: (BcFaceScene) -> Unit) {
    BcSectionLabel("Micro-scènes")
    SCENE_OPTIONS.forEach { (label, scene) ->
        BcListRow(
            title = label,
            onClick = { onPlay(scene) },
            emphasis = if (active == scene) BcRowEmphasis.Accent else BcRowEmphasis.Normal
        )
    }
}

private fun variantLabels(mood: BcFaceMood): List<String> = when (mood) {
    BcFaceMood.Busy -> listOf("Focus", "Eurêka", "Groove")
    BcFaceMood.Waiting -> listOf("Curieux", "Coucou", "Boudeur")
    BcFaceMood.Done -> listOf("Rapide", "Sprint", "Ouf")
    BcFaceMood.Failed -> listOf("Secousse", "Étourdi", "Oups")
    BcFaceMood.Sleepy -> listOf("Bâille", "Pique", "Louche")
    BcFaceMood.Asleep -> listOf("Dodo", "Rêve", "Aurore")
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

private val SCENE_OPTIONS = listOf(
    "Bâillement" to BcFaceScene.Yawn,
    "Réveil étiré" to BcFaceScene.WakeUp,
    "Impatience" to BcFaceScene.Impatient,
    "Luciole curieuse" to BcFaceScene.Firefly,
    "Clin d'œil" to BcFaceScene.Wink
)
