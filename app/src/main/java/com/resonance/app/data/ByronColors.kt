package com.resonance.app.data

/**
 * Byron's colors: a set of bright colors, one per part of the app, each picked separately. When turned on
 * they replace the single accent (and the launcher match).
 */
enum class ColorPart(val label: String, val detail: String, val default: Int) {
    APP("Settings and the rest", "Settings tab, dialogs and anything not listed below", 0xFF2F6BFF.toInt()),
    METRONOME("Metronome", "Dial, beats and tempo", 0xFFFF7A1A.toInt()),
    TUNER("Tuner", "Meter, note and pickers", 0xFF1DB954.toInt()),
    TOOLS("Drones and ear training", "Note wheel, intervals and tuning", 0xFF8E3BFF.toInt()),
    RECORDINGS("Recordings", "Takes, waveform and export", 0xFFFF3B3B.toInt()),
    BAR("Stop button", "The Stop-all button in the bottom bar", 0xFFFF2DB4.toInt()),
    PULSE("Beat flash", "The screen pulse on each beat", 0xFFFFB300.toInt()),
}

object ByronColors {
    /** The bright palette offered first in the picker, in rainbow order. */
    val palette: List<Int> = listOf(
        0xFFFF3B3B, 0xFFFF6F59, 0xFFFF7A1A, 0xFFFFB300,
        0xFFF5D90A, 0xFF8BD11A, 0xFF1DB954, 0xFF00C9A7,
        0xFF00A8B5, 0xFF1EA7FF, 0xFF2F6BFF, 0xFF5B3FFF,
        0xFF8E3BFF, 0xFFC02BE0, 0xFFFF2DB4, 0xFFFF5C8A,
    ).map { it.toInt() }

    val defaults: Map<ColorPart, Int> = ColorPart.entries.associateWith { it.default }

    /** "PART:argb,PART:argb"; unknown parts are skipped and missing ones get their default. */
    fun encode(map: Map<ColorPart, Int>): String = map.entries.joinToString(",") { (p, c) -> "${p.name}:$c" }

    fun decode(text: String?): Map<ColorPart, Int> {
        if (text.isNullOrBlank()) return defaults
        val saved = text.split(",").mapNotNull { pair ->
            val (name, value) = pair.split(":").takeIf { it.size == 2 } ?: return@mapNotNull null
            val part = ColorPart.entries.firstOrNull { it.name == name } ?: return@mapNotNull null
            value.toIntOrNull()?.let { part to it }
        }.toMap()
        return defaults + saved
    }

    /** Every part gets a different palette color, in random order. */
    fun shuffled(random: kotlin.random.Random = kotlin.random.Random): Map<ColorPart, Int> =
        ColorPart.entries.zip(palette.shuffled(random)).toMap()
}
