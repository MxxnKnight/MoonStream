package com.moon.moonstream.ui.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import com.moon.moonstream.util.AppLog
import com.moon.moonstream.util.SubtitleTiming
import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * `localsub://` — a subtitle file picked from the phone, with the delay
 * already applied. The original file/content URI is carried in the query;
 * this source reads it, shifts SRT/VTT cue times on-device, and hands
 * Media3 the shifted bytes. That makes Delay and subtitle sync work for
 * phone-loaded files the same way they work for channel subtitles.
 */
@UnstableApi
object LocalSubUri {
    const val SCHEME = "localsub"
    const val MAX_BYTES = 8L * 1024 * 1024

    fun build(originalUri: Uri, fileName: String, delayMs: Long): Uri = Uri.Builder()
        .scheme(SCHEME)
        .authority("sub")
        .appendPath(fileName)
        .appendQueryParameter("uri", originalUri.toString())
        .appendQueryParameter("delay", delayMs.toString())
        .build()

    class Spec(
        val originalUri: Uri,
        val fileName: String,
        val delayMs: Long,
    )

    fun parse(uri: Uri): Spec? {
        if (uri.scheme != SCHEME) return null
        val original = uri.getQueryParameter("uri")?.let { Uri.parse(it) } ?: return null
        val fileName = uri.pathSegments.firstOrNull() ?: return null
        val delay = uri.getQueryParameter("delay")?.toLongOrNull() ?: 0L
        return Spec(original, fileName, delay)
    }
}

@UnstableApi
class LocalSubDataSource(private val context: Context) : BaseDataSource(true) {

    private var bytes: ByteArray = EMPTY
    private var position = 0
    private var uri: Uri? = null

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        uri = dataSpec.uri
        val spec = LocalSubUri.parse(dataSpec.uri)
            ?: throw IOException("Bad local subtitle URI: ${dataSpec.uri}")
        bytes = readOriginal(spec)
        position = dataSpec.position.coerceIn(0L, bytes.size.toLong()).toInt()
        val remaining = (bytes.size - position).toLong()
        transferStarted(dataSpec)
        return remaining
    }

    private fun readOriginal(spec: LocalSubUri.Spec): ByteArray {
        val source = DefaultDataSource.Factory(context).createDataSource()
        try {
            source.open(DataSpec(spec.originalUri))
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val read = source.read(buffer, 0, buffer.size)
                if (read == C.RESULT_END_OF_INPUT) break
                if (read > 0) {
                    out.write(buffer, 0, read)
                    if (out.size() > LocalSubUri.MAX_BYTES) {
                        throw IOException("Subtitle file is too large")
                    }
                }
            }
            val shifted = SubtitleTiming.shift(
                out.toByteArray(),
                spec.fileName,
                spec.delayMs,
            )
            AppLog.i(
                "PLAYER",
                "Phone subtitle loaded (${shifted.size / 1024} KB, delay=${spec.delayMs}ms)",
            )
            return shifted
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw IOException("Phone subtitle read failed: ${e.message}", e)
        } finally {
            try {
                source.close()
            } catch (ignored: Exception) {
                // Nothing useful to do while closing a failed subtitle read.
            }
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (position >= bytes.size) return C.RESULT_END_OF_INPUT
        val count = minOf(length, bytes.size - position)
        System.arraycopy(bytes, position, buffer, offset, count)
        position += count
        bytesTransferred(count)
        return count
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        bytes = EMPTY
        position = 0
        uri = null
        transferEnded()
    }

    private companion object {
        val EMPTY = ByteArray(0)
    }
}
