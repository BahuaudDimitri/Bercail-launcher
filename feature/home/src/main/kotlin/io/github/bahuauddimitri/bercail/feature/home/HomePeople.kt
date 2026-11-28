package io.github.bahuauddimitri.bercail.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcButton
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcIcons
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcRing
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcRingMark
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcRingRow
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcRingTone
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcRowSwipe
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcSummaryLeading
import io.github.bahuauddimitri.bercail.core.designsystem.component.BcSummaryRow
import io.github.bahuauddimitri.bercail.core.designsystem.component.opensFrom
import io.github.bahuauddimitri.bercail.core.designsystem.component.rememberBcOrigin
import io.github.bahuauddimitri.bercail.core.domain.SourceBounds
import io.github.bahuauddimitri.bercail.core.domain.access.Access
import io.github.bahuauddimitri.bercail.core.domain.messages.LINK_MESSAGES
import io.github.bahuauddimitri.bercail.core.domain.messages.MESSAGES_NOT_LINKED
import io.github.bahuauddimitri.bercail.core.domain.messages.allMessagesDescription

/**
 * The summary line of the band: who wrote, or that Beeper is not linked yet, then what is on in the house. Once
 * Beeper is linked, sliding the line to the right shows the messaging app ([onOpenApp]).
 */
@Composable
internal fun SummaryLine(
    state: HomeUiState,
    onClick: () -> Unit,
    onClickLabel: String,
    onOpenApp: (SourceBounds?) -> Unit
) {
    if (!state.messagesAllowed) {
        BcSummaryRow(
            text = MESSAGES_NOT_LINKED,
            leading = BcSummaryLeading.Icon(BcIcons.Chat),
            onClick = onClick,
            aside = state.homeSummary,
            onClickLabel = onClickLabel
        )
        return
    }
    val favoriteIds = state.favorites.map { it.id }
    // Slid to the right, the messaging app grows out of the line.
    val origin = rememberBcOrigin()
    BcSummaryRow(
        text = state.messages.detail,
        strong = state.messages.headline,
        aside = state.homeSummary,
        leading = BcSummaryLeading.Dots(state.messages.senders.map { pastelOf(it.id, favoriteIds) }),
        onClick = onClick,
        modifier = Modifier.opensFrom(origin),
        onClickLabel = onClickLabel,
        swipe = BcRowSwipe(OPEN_MESSAGES_APP) { onOpenApp(origin.bounds().asSource()) }
    )
}

private const val OPEN_MESSAGES_APP = "Ouvrir Beeper"

/**
 * The people of the open drawer: the favorites and "Tous", which shows the messaging app. Until the user lets
 * Bercail read Beeper, the button that asks for it stands in their place.
 */
@Composable
internal fun PeopleRow(state: HomeUiState, actions: HomeActions, links: HomeLinks) {
    if (!state.messagesAllowed) {
        Row(Modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterVertically) {
            BcButton(LINK_MESSAGES, onClick = { links.onAskAccess(Access.Messages) }, icon = BcIcons.Chat)
        }
        return
    }
    val favoriteIds = state.favorites.map { it.id }
    BcRingRow {
        state.favorites.forEach { person ->
            BcRing(
                label = person.name,
                mark = BcRingMark.Initial(person.initials),
                onClick = { actions.onOpenConversation(person.id) },
                tone = BcRingTone.Pastel(pastelOf(person.id, favoriteIds)),
                unread = person.unread,
                description = person.description
            )
        }
        BcRing(
            label = "Tous",
            mark = BcRingMark.Icon(BcIcons.Chat),
            onClick = links::onOpenMessagesApp,
            unread = state.otherUnread,
            description = allMessagesDescription(state.otherUnread)
        )
    }
}
