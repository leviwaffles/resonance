package com.resonance.app.audio

/** Single-producer / single-consumer float ring used to hand the output mix to the recorder. */
class SampleRing(private val size: Int = 1 shl 16) {
    private val buf = FloatArray(size)
    @Volatile private var w = 0L
    @Volatile private var r = 0L

    fun write(src: FloatArray, n: Int) {
        val start = w
        for (i in 0 until n) buf[((start + i) % size).toInt()] = src[i]
        w = start + n
    }

    fun clear() { r = w }

    /** Reads [n] samples (zero padded). Keeps latency bounded by discarding stale audio. */
    fun read(dst: FloatArray, n: Int) {
        var avail = (w - r).toInt()
        if (avail > n * 4) { r = w - n * 2L; avail = n * 2 }
        val start = r
        for (i in 0 until n) dst[i] = if (i < avail) buf[((start + i) % size).toInt()] else 0f
        r = start + minOf(n, avail)
    }
}
