package io.github.emilshain.ettle.domain

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import io.github.emilshain.ettle.data.remote.TrpcClient
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * Saves a receipt photo into the phone's own Downloads folder.
 *
 * The photo stays on the instance: this reads the same URL the viewer draws and writes the
 * bytes into the public folder, so it is there after the app is gone. From Android 10 the
 * file is inserted through [MediaStore], which needs no permission and asks the gallery to
 * pick it up. Older versions write the file directly, which does need storage permission.
 */
object ReceiptDownloads {

    /** What was written, for the message that confirms it. */
    data class Saved(val name: String)

    /**
     * Fetches [url] and writes it as "Receipt-<date>-<time>.<extension>".
     *
     * Runs on the IO dispatcher: the file is a photograph and writing it on the frame thread
     * would freeze the viewer for as long as the network takes.
     */
    suspend fun save(context: Context, url: String): Saved = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).get().build()
        val (bytes, mimeType) = fetch(request)

        val name = fileName(mimeType)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            writeThroughMediaStore(context, name, mimeType, bytes)
        } else {
            writeToDownloads(context, name, mimeType, bytes)
        }
        Saved(name)
    }

    /**
     * Reads the photo, trying once more if the connection fails.
     *
     * A dropped socket is common on a phone moving between networks, and a second attempt
     * costs a few milliseconds on a file this size. An answer that came back wrong is not
     * retried: the server has spoken.
     */
    private fun fetch(request: Request): Pair<ByteArray, String> {
        var last: IOException? = null
        repeat(2) { attempt ->
            try {
                return TrpcClient.defaultCallFactory.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("The server answered ${response.code}.")
                    }
                    val body = response.body ?: error("No photo came back.")
                    body.bytes() to (body.contentType()?.toString() ?: "image/jpeg")
                }
            } catch (error: IOException) {
                last = error
                if (attempt == 0) Thread.sleep(400)
            }
        }
        throw last ?: IOException("The photo could not be read.")
    }

    /** The permission older Android versions need before the public folder accepts a file. */
    const val LEGACY_PERMISSION: String = android.Manifest.permission.WRITE_EXTERNAL_STORAGE

    /** Whether this phone needs [LEGACY_PERMISSION] for a download to land. */
    fun needsPermission(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q

    private val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

    /**
     * A name with the moment in it, so two receipts saved a minute apart never overwrite each
     * other, and one saved twice keeps both copies.
     */
    private fun fileName(mimeType: String): String {
        val extension = when {
            mimeType.contains("png", ignoreCase = true) -> "png"
            mimeType.contains("webp", ignoreCase = true) -> "webp"
            mimeType.contains("gif", ignoreCase = true) -> "gif"
            else -> "jpg"
        }
        return "Receipt-${LocalDateTime.now().format(stamp)}.$extension"
    }

    /** Android 10 and later: the Downloads collection takes the file and the gallery sees it. */
    private fun writeThroughMediaStore(
        context: Context,
        name: String,
        mimeType: String,
        bytes: ByteArray,
    ) {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            // While the bytes are still being written the file is hidden from other apps.
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("The Downloads folder did not accept the photo.")
        try {
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: error("The photo could not be written.")
            val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        } catch (error: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw error
        }
    }

    /** Android 8 and 9: the public Downloads folder, then a scan so the gallery lists it. */
    private fun writeToDownloads(
        context: Context,
        name: String,
        mimeType: String,
        bytes: ByteArray,
    ) {
        val folder = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (!folder.exists() && !folder.mkdirs()) {
            error("The Downloads folder is not available.")
        }
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val extension = if (dot > 0) name.substring(dot) else ""
        var file = File(folder, name)
        var copy = 1
        while (file.exists()) {
            file = File(folder, "$base ($copy)$extension")
            copy += 1
        }
        file.writeBytes(bytes)
        MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mimeType), null)
    }
}
