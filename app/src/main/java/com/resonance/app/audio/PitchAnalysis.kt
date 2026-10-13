package com.resonance.app.audio

/** A point on the pitch-history graph: cents relative to the target note's centre line. */
data class GraphPoint(val timeMs: Long, val cents: Float?, val note: Int?)

/** Offline pitch analysis of recorded audio, used by the playback pitch graph. */
object PitchAnalysis {
    fun analyze(samples: ShortArray, sampleRate: Int, tuning: Tuning): List<GraphPoint> =
        Analyzer(sampleRate, tuning).apply { feed(samples, samples.size) }.points

    /** Incremental form of [analyze]: [feed] it the recording block by block, then read [points]. */
    class Analyzer(sampleRate: Int, private val tuning: Tuning) {
        // decimate by 2 to keep the offline pass fast
        private val sr = sampleRate / 2
        private val frame = 1024
        private val yin = Yin(sr, frame, minFreq = 80.0)
        private val tracker = PitchTracker()
        private val buf = FloatArray(frame)
        private var filled = 0
        private var pos = 0L
        private var pending = 0
        private var hasPending = false
        private val out = ArrayList<GraphPoint>()

        val points: List<GraphPoint> get() = out

        fun feed(samples: ShortArray, n: Int) {
            for (i in 0 until n) {
                // a decimation pair may straddle two blocks
                if (!hasPending) { pending = samples[i].toInt(); hasPending = true; continue }
                buf[filled++] = (pending + samples[i]) / 65536f
                hasPending = false
                if (filled == frame) { analyzeFrame(); filled = 0; pos += frame }
            }
        }

        private fun analyzeFrame() {
            val t = (pos + frame / 2) * 1000 / sr
            var f: Double? = null
            if (yin.rms(buf) > 0.004) {
                val r = yin.detect(buf)
                if (r.freq in 80.0..2000.0 && r.confidence > 0.85) f = r.freq
            }
            val s = tracker.update(f)
            if (s == null) out.add(GraphPoint(t, null, null)) else {
                val (note, cents) = tuning.nearest(s)
                out.add(GraphPoint(t, cents.toFloat(), note))
            }
        }
    }
}
