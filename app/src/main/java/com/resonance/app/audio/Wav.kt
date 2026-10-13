package com.resonance.app.audio

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Streaming 16-bit mono PCM WAV writer. */
class WavWriter(val file: File, private val sampleRate: Int) {
    private val raf = RandomAccessFile(file, "rw")
    private var dataBytes = 0L

    init {
        raf.setLength(0)
        raf.write(ByteArray(44))
    }

    fun write(samples: ShortArray, n: Int) {
        val bb = ByteBuffer.allocate(n * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until n) bb.putShort(samples[i])
        raf.write(bb.array())
        dataBytes += n * 2L
    }

    fun finish() {
        val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()); h.putInt((36 + dataBytes).toInt())
        h.put("WAVE".toByteArray()); h.put("fmt ".toByteArray())
        h.putInt(16); h.putShort(1); h.putShort(1)
        h.putInt(sampleRate); h.putInt(sampleRate * 2); h.putShort(2); h.putShort(16)
        h.put("data".toByteArray()); h.putInt(dataBytes.toInt())
        raf.seek(0); raf.write(h.array()); raf.close()
    }

    val durationMs: Long get() = dataBytes / 2 * 1000 / sampleRate
}

/**
 * Reads a mono 16-bit WAV written by [WavWriter] without loading it into memory, so the length of a
 * recording is not limited by the heap.
 */
object WavReader {
    private const val HEADER = 44

    fun sampleCount(file: File): Int = ((file.length() - HEADER) / 2).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

    /** Streams the file in order. [onBlock] gets a reused buffer and the number of valid samples in it. */
    fun forEachBlock(file: File, blockSize: Int = 8192, onBlock: (ShortArray, Int) -> Unit) {
        val bytes = ByteArray(blockSize * 2)
        val samples = ShortArray(blockSize)
        file.inputStream().use { input ->
            var skip = HEADER.toLong()
            while (skip > 0) {
                val s = input.skip(skip)
                if (s <= 0) return
                skip -= s
            }
            var have = 0
            while (true) {
                val r = input.read(bytes, have, bytes.size - have)
                if (r > 0) have += r
                if (have == bytes.size || r < 0) {
                    val n = have / 2
                    ByteBuffer.wrap(bytes, 0, n * 2).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples, 0, n)
                    if (n > 0) onBlock(samples, n)
                    have = 0
                }
                if (r < 0) return
            }
        }
    }
}

/** Random access to the samples of a WAV written by [WavWriter], read from disk on demand. */
class WavFile(file: File) : java.io.Closeable {
    private val raf = RandomAccessFile(file, "r")
    private var bytes = ByteArray(0)
    val size: Int = WavReader.sampleCount(file)

    /** Fills [dst] with [n] samples starting at sample [from]. Positions outside the file read as silence. */
    @Synchronized
    fun read(from: Int, dst: ShortArray, n: Int) {
        java.util.Arrays.fill(dst, 0, n, 0)
        val first = from.coerceIn(0, size)
        val count = ((from.toLong() + n).coerceIn(0L, size.toLong()) - first).toInt()
        if (count <= 0) return
        if (bytes.size < count * 2) bytes = ByteArray(count * 2)
        raf.seek(44L + first * 2L)
        raf.readFully(bytes, 0, count * 2)
        ByteBuffer.wrap(bytes, 0, count * 2).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(dst, first - from, count)
    }

    @Synchronized
    override fun close() { raf.close() }
}
