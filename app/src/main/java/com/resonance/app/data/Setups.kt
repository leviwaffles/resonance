package com.resonance.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.resonance.app.audio.AccentState
import com.resonance.app.audio.MetronomeConfig
import com.resonance.app.audio.Subdivision
import com.resonance.app.audio.TemperamentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class DroneQuality(val label: String, val semitones: List<Int>) {
    ROOT("Root", listOf(0)),
    FIFTH("Root + 5th", listOf(0, 7)),
    FIFTH_OCT("Root + 5th + 8ve", listOf(0, 7, 12)),
    MAJOR("Major triad", listOf(0, 4, 7)),
    MINOR("Minor triad", listOf(0, 3, 7)),
    CUSTOM("Custom", listOf(0, 7));
}

data class DroneVoice(val semitones: Int = 0, val octave: Int = 0, val volume: Float = 0.8f, val muted: Boolean = false)

data class DroneState(
    val rootPc: Int = 0,
    val rootOctave: Int = 3,
    val quality: DroneQuality = DroneQuality.ROOT,
    val voices: List<DroneVoice> = DroneQuality.ROOT.semitones.map { DroneVoice(it) },
)

/** A named snapshot of the whole practice session. */
data class Setup(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val metronome: MetronomeConfig,
    val drone: DroneState,
    val a4: Double,
    val transpose: Int,
    val temperament: TemperamentType,
    val key: Int,
)

object SetupJson {
    fun toJson(s: Setup): JSONObject = JSONObject().apply {
        put("id", s.id); put("name", s.name)
        put("bpm", s.metronome.bpm); put("beats", s.metronome.beats); put("den", s.metronome.denominator)
        put("sub", s.metronome.subdivision.name)
        put("accents", s.metronome.accents.joinToString(",") { it.name })
        put("mask", s.metronome.customMask.joinToString(",") { if (it) "1" else "0" })
        put("sound", s.metronome.sound.name)
        put("countIn", s.metronome.countInBars)
        put("rootPc", s.drone.rootPc); put("rootOct", s.drone.rootOctave); put("quality", s.drone.quality.name)
        put("voices", JSONArray().also { arr ->
            s.drone.voices.forEach { v ->
                arr.put(JSONObject().put("s", v.semitones).put("o", v.octave).put("v", v.volume.toDouble()).put("m", v.muted))
            }
        })
        put("a4", s.a4); put("transpose", s.transpose); put("temperament", s.temperament.name); put("key", s.key)
    }

    fun fromJson(o: JSONObject): Setup {
        val accents = o.optString("accents").split(",").mapNotNull { n -> AccentState.values().firstOrNull { it.name == n } }
        val mask = o.optString("mask").split(",").map { it == "1" }
        val voices = o.optJSONArray("voices")?.let { a ->
            List(a.length()) { i ->
                val v = a.getJSONObject(i)
                DroneVoice(v.optInt("s"), v.optInt("o"), v.optDouble("v", 0.8).toFloat(), v.optBoolean("m"))
            }
        } ?: DroneState().voices
        val beats = o.optInt("beats", 4)
        val metro = MetronomeConfig(
            bpm = o.optInt("bpm", 100), beats = beats, denominator = o.optInt("den", 4),
            subdivision = Subdivision.values().firstOrNull { it.name == o.optString("sub") } ?: Subdivision.QUARTER,
            customMask = if (mask.size == 4) mask else listOf(true, false, true, false),
            accents = if (accents.size == beats) accents else MetronomeConfig.defaultAccents(beats),
            sound = com.resonance.app.audio.ClickSound.values().firstOrNull { it.name == o.optString("sound") }
                ?: com.resonance.app.audio.ClickSound.WOOD,
            countInBars = o.optInt("countIn", 0),
        )
        val drone = DroneState(
            rootPc = o.optInt("rootPc"), rootOctave = o.optInt("rootOct", 3),
            quality = DroneQuality.values().firstOrNull { it.name == o.optString("quality") } ?: DroneQuality.FIFTH,
            voices = voices,
        )
        return Setup(
            id = o.optString("id"), name = o.optString("name", "Setup"), metronome = metro, drone = drone,
            a4 = o.optDouble("a4", 440.0), transpose = o.optInt("transpose"),
            temperament = TemperamentType.values().firstOrNull { it.name == o.optString("temperament") } ?: TemperamentType.EQUAL,
            key = o.optInt("key"),
        )
    }
}

class SetupsRepository(private val context: Context) {
    private val key = stringPreferencesKey("setups_json")

    val setups: Flow<List<Setup>> = context.resonanceStore.data.map { p ->
        runCatching {
            val arr = JSONArray(p[key] ?: "[]")
            List(arr.length()) { SetupJson.fromJson(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }.catch { emit(emptyList()) }

    private suspend fun write(list: List<Setup>) {
        context.resonanceStore.edit { p -> p[key] = JSONArray().also { a -> list.forEach { a.put(SetupJson.toJson(it)) } }.toString() }
    }

    private suspend fun current(): List<Setup> {
        return runCatching {
            val arr = JSONArray(context.resonanceStore.data.first()[key] ?: "[]")
            List(arr.length()) { SetupJson.fromJson(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }

    suspend fun save(s: Setup) { write(current().filterNot { it.id == s.id } + s) }
    suspend fun rename(id: String, name: String) { write(current().map { if (it.id == id) it.copy(name = name) else it }) }
    suspend fun delete(id: String) { write(current().filterNot { it.id == id }) }
}
