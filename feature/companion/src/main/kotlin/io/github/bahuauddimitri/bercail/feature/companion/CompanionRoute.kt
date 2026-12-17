package io.github.bahuauddimitri.bercail.feature.companion

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcText
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcTextColor
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcTextStyle
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcColors
import io.github.bahuauddimitri.bercail.core.designsystem.theme.BcSpacing
import io.github.bahuauddimitri.bercail.core.domain.companion.CompanionLink
import io.github.bahuauddimitri.bercail.core.domain.companion.CompanionScreen
import io.github.bahuauddimitri.bercail.core.domain.companion.screen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

/**
 * The companion's screen saver. The phone lies on its side when the screen is in landscape: it follows the phone
 * only with auto-rotate on, and costs no sensor. The PC is listened to only then, and only while the screen saver
 * is started: leaving the composition, or the screen saver stopping, closes the listening. With the companion
 * turned off in the settings ([enabled]), nothing listens and [onDisabled] asks the screen saver to close.
 */
@Composable
fun CompanionRoute(
    link: CompanionLink,
    enabled: Flow<Boolean>,
    modifier: Modifier = Modifier,
    showListening: Boolean = false,
    onDisabled: () -> Unit = {}
) {
    val sideways = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val lying = remember { MutableStateFlow(sideways) }
    LaunchedEffect(sideways) { lying.value = sideways }
    val close by rememberUpdatedState(onDisabled)
    LaunchedEffect(enabled) { enabled.distinctUntilChanged().filter { !it }.collect { close() } }
    val shown by remember(link, enabled) { link.screen(lying, enabled) }
        .collectAsStateWithLifecycle(CompanionScreen.Dark)
    CompanionView(shown, modifier, showListening)
}

/** Tag of the dot that tells, in the debug version only, that the Bluetooth socket is open. */
const val LISTENING_TAG = "companion-listening"

/**
 * Pure black with nothing lit, or a word with a line under it, in the middle. With [showListening] (the debug
 * version), a faint dot in a corner tells that the PC may come, so that a black screen is not mute.
 */
@Composable
fun CompanionView(screen: CompanionScreen, modifier: Modifier = Modifier, showListening: Boolean = false) {
    Box(modifier.fillMaxSize().background(BcColors.screenSaver)) {
        Column(
            Modifier.fillMaxSize().padding(BcSpacing.l),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (screen) {
                is CompanionScreen.Session -> Words(screen.word, screen.name)
                is CompanionScreen.Lit -> Words(screen.title, screen.detail)
                CompanionScreen.Dark, CompanionScreen.Listening -> Unit
            }
        }
        if (showListening && screen != CompanionScreen.Dark) {
            Box(
                Modifier.align(Alignment.TopStart)
                    .padding(BcSpacing.l)
                    .size(BcSpacing.xs)
                    .background(BcColors.textFaint, CircleShape)
                    .testTag(LISTENING_TAG)
            )
        }
    }
}

@Composable
private fun Words(title: String, detail: String) {
    BcText(title, style = BcTextStyle.Display, textAlign = TextAlign.Center)
    BcText(detail, style = BcTextStyle.Body, color = BcTextColor.Muted, textAlign = TextAlign.Center)
}
