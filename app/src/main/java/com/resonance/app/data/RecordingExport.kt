package com.resonance.app.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.resonance.app.audio.Mp3Encoder
import com.resonance.app.audio.ResonanceEngine
import com.resonance.app.audio.WavReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext

/** Formats a recording can be saved or shared in. */
enum class ExportFormat(val label: String, val detail: String, val ext: String, val mime: String) {
    WAV("WAV", "Uncompressed, exact", "wav", "audio/wav"),
    MP3("MP3", "Plays everywhere, ~1 MB/min", "mp3", "audio/mpeg"),
    M4A("M4A", "AAC, small, good quality", "m4a", "audio/mp4"),
}

/**
 * Turns a recording (the app's mono 16-bit WAV) into a shareable file and saves it to Downloads/Resonance.
 * Encoding streams from disk, so long takes don't need extra memory.
 */
object RecordingExport {
    private const val SR = ResonanceEngine.SR

    /** A file name from the take's name, with characters other apps or file systems dislike replaced. */
    fun fileName(name: String, format: ExportFormat): String =
        name.replace(Regex("[\\\\/:*?\"<>|]"), "-").trim().ifBlank { "Recording" } + "." + format.ext

    /** Encodes [source] into [format] in the app's cache (exports/), reporting 0..1 [progress]. */
    suspend fun encode(context: Context, source: File, name: String, format: ExportFormat, progress: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "exports").also { it.mkdirs() }
            dir.listFiles()?.forEach { it.delete() } // only the latest export is kept around
            val out = File(dir, fileName(name, format))
            val total = WavReader.sampleCount(source).coerceAtLeast(1)
            when (format) {
                ExportFormat.WAV -> writeWav(source, out, total, progress)
                ExportFormat.MP3 -> writeMp3(source, out, total, progress)
                ExportFormat.M4A -> writeM4a(source, out, total, progress)
            }
            progress(1f)
            out
        }

    /** Copies the take with a correct header (an interrupted recording can have a blank one). */
    private suspend fun writeWav(source: File, out: File, total: Int, progress: (Float) -> Unit) {
        out.outputStream().buffered().use { os ->
            os.write(wavHeader(WavReader.sampleCount(source)))
            val bytes = ByteArray(16384)
            var done = 0
            WavReader.forEachBlock(source) { block, n ->
                val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until n) bb.putShort(block[i])
                os.write(bytes, 0, n * 2)
                done += n; progress(done.toFloat() / total)
            }
        }
        coroutineContext.ensureActive()
    }

    fun wavHeader(samples: Int): ByteArray {
        val data = samples * 2
        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + data); put("WAVE".toByteArray())
            put("fmt ".toByteArray()); putInt(16); putShort(1); putShort(1)
            putInt(SR); putInt(SR * 2); putShort(2); putShort(16)
            put("data".toByteArray()); putInt(data)
        }.array()
    }

    private suspend fun writeMp3(source: File, out: File, total: Int, progress: (Float) -> Unit) {
        val ctx = coroutineContext
        val enc = Mp3Encoder(SR)
        val buf = ByteArray(enc.bufferFor(8192))
        out.outputStream().buffered().use { os ->
            var done = 0
            WavReader.forEachBlock(source) { block, n ->
                ctx.ensureActive() // leaving the dialog cancels a long encode
                os.write(buf, 0, enc.encode(block, n, buf))
                done += n; progress(done.toFloat() / total)
            }
            os.write(buf, 0, enc.finish(buf))
        }
    }

    /** AAC-LC in an MP4 container, with Android's built-in encoder. */
    private suspend fun writeM4a(source: File, out: File, total: Int, progress: (Float) -> Unit) {
        val ctx = coroutineContext
        val mime = MediaFormat.MIMETYPE_AUDIO_AAC
        val format = MediaFormat.createAudioFormat(mime, SR, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }
        val codec = MediaCodec.createEncoderByType(mime)
        val muxer = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            val info = MediaCodec.BufferInfo()
            var track = -1
            var fed = 0L
            var inputDone = false
            var outputDone = false
            val input = source.inputStream().buffered()
            input.skip(44)
            val chunk = ByteArray(8192)
            while (!outputDone) {
                ctx.ensureActive()
                if (!inputDone) {
                    val i = codec.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val dst = codec.getInputBuffer(i)!!
                        val n = input.read(chunk, 0, minOf(chunk.size, dst.remaining()) and 1.inv())
                        val timeUs = fed * 1_000_000L / SR
                        if (n <= 0) {
                            codec.queueInputBuffer(i, 0, 0, timeUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            dst.clear(); dst.put(chunk, 0, n)
                            codec.queueInputBuffer(i, 0, n, timeUs, 0)
                            fed += n / 2
                            progress(fed.toFloat() / total * 0.98f)
                        }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> { track = muxer.addTrack(codec.outputFormat); muxer.start() }
                    o >= 0 -> {
                        val buf = codec.getOutputBuffer(o)!!
                        if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && info.size > 0 && track >= 0) {
                            buf.position(info.offset); buf.limit(info.offset + info.size)
                            muxer.writeSampleData(track, buf, info)
                        }
                        codec.releaseOutputBuffer(o, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    }
                }
            }
            input.close()
        } finally {
            runCatching { codec.stop() }; codec.release()
            runCatching { muxer.stop() }; runCatching { muxer.release() }
        }
    }

    /**
     * Copies an exported [file] into Downloads/Resonance and returns where it went. On Android 10+ this needs no
     * permission (MediaStore); older versions return null and the caller asks the user where to save instead.
     */
    fun saveToDownloads(context: Context, file: File, format: ExportFormat): Uri? {
        if (Build.VERSION.SDK_INT < 29) return null
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, format.mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Resonance")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        try {
            resolver.openOutputStream(uri)!!.use { os -> file.inputStream().use { it.copyTo(os) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        return uri
    }

    /** Writes an exported [file] to a place the user picked (Android 8-9). */
    fun copyTo(context: Context, file: File, uri: Uri) {
        context.contentResolver.openOutputStream(uri)!!.use { os: OutputStream -> file.inputStream().use { it.copyTo(os) } }
    }
}
