package io.github.bahuauddimitri.bercail.data.companion

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import java.io.FileNotFoundException
import java.util.zip.ZipInputStream
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

/** The packaged PC companion kit and its Android share flow, on Robolectric. */
@RunWith(AndroidJUnit4::class)
class CompanionKitUiTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val kitUri = companionKitUri(app.packageName)

    @Test
    fun `l'archive embarquée contient les sources du PC sans binaire ni adresse locale`() {
        val entries = ZipInputStream(app.assets.open(KIT_FILE)).use { zip ->
            generateSequence { zip.nextEntry }.map { it.name }.toList()
        }

        assertThat(entries).containsExactlyInAnyOrder(
            "envoyer.cs",
            "Json.cs",
            "Hook.cs",
            "Install.cs",
            "Tests.cs",
            "hook.mjs",
            "construire.bat",
            "installer.bat",
            "README.md"
        )
    }

    @Test
    fun `le fournisseur sert l'archive avec son nom, son type zip et son contenu`() {
        val provider = Robolectric.buildContentProvider(CompanionKitProvider::class.java).create().get()

        assertThat(provider.getType(kitUri)).isEqualTo(ZIP_MIME)
        provider.query(kitUri, null, null, null, null)?.use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            val name = cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
            val size = cursor.getLong(cursor.getColumnIndexOrThrow(OpenableColumns.SIZE))
            assertThat(name).isEqualTo(KIT_FILE)
            assertThat(size).isGreaterThan(0L)
        } ?: error("Aucun curseur retourné")

        ZipInputStream(ParcelFileDescriptor.AutoCloseInputStream(provider.openFile(kitUri, "r"))).use { zip ->
            assertThat(zip.nextEntry).isNotNull()
        }
    }

    @Test
    fun `le fournisseur refuse tout autre chemin ou l'écriture`() {
        val provider = Robolectric.buildContentProvider(CompanionKitProvider::class.java).create().get()
        val otherUri = Uri.withAppendedPath(kitUri, "autre")

        assertThat(provider.getType(otherUri)).isNull()
        assertFailure { provider.openFile(otherUri, "r") }.isInstanceOf(FileNotFoundException::class)
        assertFailure { provider.openFile(kitUri, "w") }.isInstanceOf(SecurityException::class)
        assertFailure { provider.insert(kitUri, null) }.isInstanceOf(UnsupportedOperationException::class)
        assertFailure { provider.delete(kitUri, null, null) }.isInstanceOf(UnsupportedOperationException::class)
        assertFailure { provider.update(kitUri, null, null, null) }.isInstanceOf(UnsupportedOperationException::class)
    }

    @Test
    fun `partager ouvre le sélecteur Android sur l'archive avec le droit de lecture`() {
        DeviceCompanionKit(app).share()

        val chooser = shadowOf(app).nextStartedActivity
        assertThat(chooser.action).isEqualTo(Intent.ACTION_CHOOSER)
        val send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        assertThat(send?.action).isEqualTo(Intent.ACTION_SEND)
        assertThat(send?.type).isEqualTo(ZIP_MIME)
        assertThat(send?.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)).isEqualTo(kitUri)
        val flags = send?.flags ?: 0
        assertThat(flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isEqualTo(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
