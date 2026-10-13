package com.resonance.app.audio

/** A point on the pitch-history graph: cents relative to the target note's centre line. */
data class GraphPoint(val timeMs: Long, val cents: Float?, val note: Int?)

/** Offline pitch analysis of recorded audio, used by the playback pitch graph. */
object PitchAnalysis {
    fun analyze(samples: ShortArray, sampleRate: Int, tuning: Tuning): List<GraphPoint> {
        // decimate by 2 to keep the offline pass fast
        val dec = FloatArray(samples.size / 2) { (samples[it * 2] + samples[it * 2 + 1]) / 65536f }
        val sr = sampleRate / 2
        val frame = 1024
        val yin = Yin(sr, frame, minFreq = 80.0)
        val tracker = PitchTracker()
        val hop = 1024
        val buf = FloatArray(frame)
        val out = ArrayList<GraphPoint>()
        var pos = 0
        while (pos + frame <= dec.size) {
            System.arraycopy(dec, pos, buf, 0, frame)
            val t = (pos + frame / 2).toLong() * 1000 / sr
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
            pos += hop
        }
        return out
    }
}
