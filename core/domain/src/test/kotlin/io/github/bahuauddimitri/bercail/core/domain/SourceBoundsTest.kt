package io.github.bahuauddimitri.bercail.core.domain

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import io.github.bahuauddimitri.bercail.core.domain.apps.AppShortcut
import io.github.bahuauddimitri.bercail.core.testing.FakeAppsSource
import io.github.bahuauddimitri.bercail.core.testing.FakeMediaSource
import io.github.bahuauddimitri.bercail.core.testing.FakeMessagesSource
import org.junit.Test

/** Where an app opens from: the place of what was touched, or nowhere, as before. */
class SourceBoundsTest {
    private val touched = SourceBounds(left = 100, top = 2000, right = 232, bottom = 2132)

    @Test
    fun `les bornes de ce qui est touché donnent sa largeur et sa hauteur`() {
        assertThat(touched.width).isEqualTo(132)
        assertThat(SourceBounds(left = 0, top = 40, right = 1080, bottom = 190).height).isEqualTo(150)
    }

    @Test
    fun `une app ouverte sans dire d'où s'ouvre comme avant, sans bornes`() {
        val apps = FakeAppsSource()
        val shortcut = AppShortcut("chrome", "new_tab", "Nouvel onglet", AppShortcut.Kind.Manifest)

        apps.open("spotify")
        apps.open("chrome", from = touched)
        apps.openShortcut(shortcut)
        apps.openShortcut(shortcut, from = touched)

        assertThat(apps.openedFrom).containsExactly(null, touched)
        assertThat(apps.openedShortcutsFrom).containsExactly(null, touched)
    }

    @Test
    fun `l'app qui joue et la messagerie s'ouvrent aussi sans bornes, ou depuis ce qui est touché`() {
        val media = FakeMediaSource()
        val messages = FakeMessagesSource()

        media.openApp()
        media.openApp(from = touched)
        messages.openApp()
        messages.openApp(from = touched)

        assertThat(media.appOpenedFrom).containsExactly(null, touched)
        assertThat(messages.appOpenedFrom).containsExactly(null, touched)
        Unconnected.media.openApp(from = touched)
        Unconnected.messages.openApp(from = touched)
    }
}
