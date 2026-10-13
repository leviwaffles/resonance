package com.resonance.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class RecordingMeta(val id: String, val name: String, val createdAt: Long, val durationMs: Long, val fileName: String)

/** Recording metadata (JSON in DataStore) plus WAV files in app-private storage. */
class RecordingsRepository(private val context: Context) {
    private val key = stringPreferencesKey("recordings_json")
    val dir: File get() = File(context.filesDir, "recordings").also { it.mkdirs() }

    private fun parse(raw: String?): List<RecordingMeta> = runCatching {
        val arr = JSONArray(raw ?: "[]")
        List(arr.length()) {
            val o = arr.getJSONObject(it)
            RecordingMeta(o.getString("id"), o.getString("name"), o.getLong("at"), o.getLong("dur"), o.getString("file"))
        }
    }.getOrDefault(emptyList())

    val recordings: Flow<List<RecordingMeta>> = context.resonanceStore.data
        .map { parse(it[key]).sortedByDescending { r -> r.createdAt } }
        .catch { emit(emptyList()) }

    private suspend fun mutate(f: (List<RecordingMeta>) -> List<RecordingMeta>) {
        context.resonanceStore.edit { p ->
            val list = f(parse(p[key]))
            p[key] = JSONArray().also { a ->
                list.forEach { r ->
                    a.put(JSONObject().put("id", r.id).put("name", r.name).put("at", r.createdAt).put("dur", r.durationMs).put("file", r.fileName))
                }
            }.toString()
        }
    }

    fun newFile(): File = File(dir, "rec_${System.currentTimeMillis()}.wav")

    suspend fun add(file: File, durationMs: Long) {
        val name = "Take " + java.text.SimpleDateFormat("MMM d, HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
        mutate { it + RecordingMeta(UUID.randomUUID().toString(), name, System.currentTimeMillis(), durationMs, file.name) }
    }

    suspend fun rename(id: String, name: String) = mutate { l -> l.map { if (it.id == id) it.copy(name = name) else it } }

    suspend fun delete(r: RecordingMeta) {
        File(dir, r.fileName).delete()
        mutate { l -> l.filterNot { it.id == r.id } }
    }

    fun fileOf(r: RecordingMeta) = File(dir, r.fileName)
}
