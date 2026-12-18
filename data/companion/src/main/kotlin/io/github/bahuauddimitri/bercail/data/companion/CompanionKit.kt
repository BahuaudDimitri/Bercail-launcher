package io.github.bahuauddimitri.bercail.data.companion

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import io.github.bahuauddimitri.bercail.core.domain.companion.CompanionKit
import java.io.File
import java.io.FileNotFoundException

/** Opens Android's share sheet with the packaged PC companion sources archive (`bercail-compagnon.zip`). */
class DeviceCompanionKit(context: Context) : CompanionKit {
    private val context = context.applicationContext

    override fun share() {
        val uri = companionKitUri(context.packageName)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = ZIP_MIME
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, KIT_FILE)
            clipData = ClipData.newRawUri(KIT_FILE, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, SHARE_TITLE).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            // No share handler on this device: nothing to open.
        }
    }
}

/** Read-only content provider serving the packaged `bercail-compagnon.zip` asset to share targets. */
class CompanionKitProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String? = if (isKitUri(uri)) ZIP_MIME else null

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        val appContext = context?.applicationContext
        if (appContext == null || !isKitUri(uri)) return null
        val size = extractKit(appContext).length()
        val columns = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val values = Array<Any?>(columns.size) { index ->
            when (columns[index]) {
                OpenableColumns.DISPLAY_NAME -> KIT_FILE
                OpenableColumns.SIZE -> size
                else -> null
            }
        }
        return MatrixCursor(columns, 1).apply { addRow(values) }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val appContext = context?.applicationContext
        if (appContext == null || !isKitUri(uri)) throw FileNotFoundException(uri.toString())
        if ('w' in mode) throw SecurityException(READ_ONLY)
        return ParcelFileDescriptor.open(extractKit(appContext), ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException(READ_ONLY)

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException(READ_ONLY)

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException(READ_ONLY)

    private fun isKitUri(uri: Uri): Boolean =
        uri.pathSegments.size == 1 && uri.lastPathSegment == KIT_FILE

    @Synchronized
    private fun extractKit(appContext: Context): File {
        val target = File(appContext.cacheDir, KIT_FILE)
        appContext.assets.open(KIT_FILE).use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
        return target
    }
}

internal fun companionKitUri(packageName: String): Uri = Uri.Builder()
    .scheme(ContentResolver.SCHEME_CONTENT)
    .authority(packageName + KIT_AUTHORITY_SUFFIX)
    .appendPath(KIT_FILE)
    .build()

internal const val KIT_FILE = "bercail-compagnon.zip"
internal const val ZIP_MIME = "application/zip"
private const val KIT_AUTHORITY_SUFFIX = ".companion.kit"
private const val SHARE_TITLE = "Installer le compagnon sur le PC"
private const val READ_ONLY = "Read-only"
