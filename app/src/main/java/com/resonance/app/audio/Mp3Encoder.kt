package com.resonance.app.audio

import de.sciss.jump3r.mp3.BRHist
import de.sciss.jump3r.mp3.BitStream
import de.sciss.jump3r.mp3.GainAnalysis
import de.sciss.jump3r.mp3.GetAudio
import de.sciss.jump3r.mp3.ID3Tag
import de.sciss.jump3r.mp3.Lame
import de.sciss.jump3r.mp3.LameGlobalFlags
import de.sciss.jump3r.mp3.MPEGMode
import de.sciss.jump3r.mp3.Parse
import de.sciss.jump3r.mp3.Presets
import de.sciss.jump3r.mp3.Quantize
import de.sciss.jump3r.mp3.QuantizePVT
import de.sciss.jump3r.mp3.Reservoir
import de.sciss.jump3r.mp3.Takehiro
import de.sciss.jump3r.mp3.VBRTag
import de.sciss.jump3r.mp3.VbrMode
import de.sciss.jump3r.mp3.Version
import de.sciss.jump3r.mpg.Common
import de.sciss.jump3r.mpg.Interface
import de.sciss.jump3r.mpg.MPGLib

/**
 * Mono 16-bit PCM to MP3 (constant bitrate) with jump3r, a pure-Java port of LAME (LGPL 2.1), since Android has
 * no MP3 encoder of its own. The library's convenience wrapper needs javax.sound, which Android lacks, so this
 * wires up its encoder modules the same way the wrapper does.
 */
class Mp3Encoder(sampleRate: Int, bitrateKbps: Int = 160, quality: Int = 5) {
    private val lame = Lame()
    private val gfp: LameGlobalFlags

    init {
        val gaud = GetAudio(); val ga = GainAnalysis(); val bs = BitStream(); val presets = Presets()
        val qupvt = QuantizePVT(); val qu = Quantize(); val vbr = VBRTag(); val ver = Version(); val id3 = ID3Tag()
        val rv = Reservoir(); val tak = Takehiro(); val parse = Parse(); BRHist()
        val mpg = MPGLib(); val intf = Interface(); val common = Common()
        lame.setModules(ga, bs, presets, qupvt, qu, vbr, ver, id3, mpg)
        bs.setModules(ga, mpg, ver, vbr)
        id3.setModules(bs, ver)
        presets.setModules(lame)
        qu.setModules(bs, rv, qupvt, tak)
        qupvt.setModules(tak, rv, lame.enc.psy)
        rv.setModules(bs)
        tak.setModules(qupvt)
        vbr.setModules(lame, bs, ver)
        gaud.setModules(parse, mpg)
        parse.setModules(ver, id3, presets)
        mpg.setModules(intf, common)
        intf.setModules(vbr, common)

        gfp = lame.lame_init()
        gfp.num_channels = 1
        gfp.in_samplerate = sampleRate
        gfp.out_samplerate = sampleRate
        gfp.mode = MPEGMode.MONO
        gfp.VBR = VbrMode.vbr_off
        gfp.brate = bitrateKbps
        gfp.quality = quality
        id3.id3tag_init(gfp)
        gfp.write_id3tag_automatic = false
        gfp.findReplayGain = false
        check(lame.lame_init_params(gfp) >= 0) { "MP3 encoder rejected its settings" }
    }

    private var pcm = IntArray(0)

    /** Worst-case MP3 bytes for [samples] input samples (LAME's own rule of thumb). */
    fun bufferFor(samples: Int) = samples * 5 / 4 + 7200

    /** Encodes [n] samples; returns the number of MP3 bytes written to [out]. */
    fun encode(samples: ShortArray, n: Int, out: ByteArray): Int {
        if (pcm.size < n) pcm = IntArray(n)
        for (i in 0 until n) pcm[i] = samples[i].toInt() shl 16 // full-scale 32-bit, as LAME expects
        val written = lame.lame_encode_buffer_int(gfp, pcm, pcm, n, out, 0, out.size)
        check(written >= 0) { "MP3 encoding failed ($written)" }
        return written
    }

    /** Writes the last frames; call once at the end. */
    fun finish(out: ByteArray): Int {
        val written = lame.lame_encode_flush(gfp, out, 0, out.size)
        lame.lame_close(gfp)
        return written.coerceAtLeast(0)
    }
}
