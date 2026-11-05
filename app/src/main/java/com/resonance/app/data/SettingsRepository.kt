package com.resonance.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.resonance.app.audio.ClickSound
import com.resonance.app.audio.TemperamentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

val Context.resonanceStore: DataStore<Preferences> by preferencesDataStore(name = "resonance")

/** DataStore-backed settings. Setups and recordings metadata live in the same store as JSON. */
class SettingsRepository(private val context: Context) {
    private val store get() = context.resonanceStore

    private object K {
        val accent = intPreferencesKey("accent")
        val a4 = doublePreferencesKey("a4")
        val transpose = intPreferencesKey("transpose")
        val temperament = stringPreferencesKey("temperament")
        val key = intPreferencesKey("key")
        val custom = stringPreferencesKey("custom")
        val window = intPreferencesKey("window")
        val view = stringPreferencesKey("view")
        val click = stringPreferencesKey("click")
        val haptics = booleanPreferencesKey("haptics")
        val pulse = booleanPreferencesKey("pulse")
        val hint = booleanPreferencesKey("hint")
        val focus = stringPreferencesKey("focus")
        val gate = floatPreferencesKey("gate")
        val guard = booleanPreferencesKey("guard")
        val awake = booleanPreferencesKey("awake")
        val onboarded = booleanPreferencesKey("onboarded")
        val theme = stringPreferencesKey("theme")
        val launcher = booleanPreferencesKey("match_launcher")
        val byron = booleanPreferencesKey("byron")
        val byronColors = stringPreferencesKey("byron_colors")
        val byronLevel = intPreferencesKey("byron_level")
    }

    private inline fun <reified T : Enum<T>> String?.toEnum(default: T): T =
        enumValues<T>().firstOrNull { it.name == this } ?: default

    private fun Preferences.toSettings(): Settings {
        val d = Settings()
        return Settings(
            accentIndex = this[K.accent] ?: d.accentIndex,
            a4 = this[K.a4] ?: d.a4,
            transpose = this[K.transpose] ?: d.transpose,
            temperament = this[K.temperament].toEnum(d.temperament),
            key = this[K.key] ?: d.key,
            custom = this[K.custom]?.split(",")?.mapNotNull { it.toDoubleOrNull() }?.takeIf { it.size == 12 } ?: d.custom,
            inTuneWindow = this[K.window] ?: d.inTuneWindow,
            tunerView = this[K.view].toEnum(d.tunerView),
            clickSound = this[K.click].toEnum(ClickSound.WOOD),
            haptics = this[K.haptics] ?: d.haptics,
            screenPulse = this[K.pulse] ?: d.screenPulse,
            headphoneHintDismissed = this[K.hint] ?: d.headphoneHintDismissed,
            focusBehavior = this[K.focus].toEnum(d.focusBehavior),
            gateSensitivity = this[K.gate] ?: d.gateSensitivity,
            feedbackGuard = this[K.guard] ?: d.feedbackGuard,
            keepAwake = this[K.awake] ?: d.keepAwake,
            onboardingDone = this[K.onboarded] ?: d.onboardingDone,
            themeMode = this[K.theme].toEnum(d.themeMode),
            matchLauncher = this[K.launcher] ?: d.matchLauncher,
            byron = this[K.byron] ?: d.byron,
            byronColors = ByronColors.decode(this[K.byronColors]),
            byronLevel = (this[K.byronLevel] ?: d.byronLevel).coerceIn(0, 2),
        )
    }

    private fun androidx.datastore.preferences.core.MutablePreferences.write(s: Settings) {
        this[K.accent] = s.accentIndex
        this[K.a4] = s.a4
        this[K.transpose] = s.transpose
        this[K.temperament] = s.temperament.name
        this[K.key] = s.key
        this[K.custom] = s.custom.joinToString(",")
        this[K.window] = s.inTuneWindow
        this[K.view] = s.tunerView.name
        this[K.click] = s.clickSound.name
        this[K.haptics] = s.haptics
        this[K.pulse] = s.screenPulse
        this[K.hint] = s.headphoneHintDismissed
        this[K.focus] = s.focusBehavior.name
        this[K.gate] = s.gateSensitivity
        this[K.guard] = s.feedbackGuard
        this[K.awake] = s.keepAwake
        this[K.onboarded] = s.onboardingDone
        this[K.theme] = s.themeMode.name
        this[K.launcher] = s.matchLauncher
        this[K.byron] = s.byron
        this[K.byronColors] = ByronColors.encode(s.byronColors)
        this[K.byronLevel] = s.byronLevel
    }

    val settings: Flow<Settings> = store.data.map { it.toSettings() }.catch { emit(Settings()) }

    suspend fun update(transform: (Settings) -> Settings) {
        store.edit { prefs -> prefs.write(transform(prefs.toSettings())) }
    }

    /** Restores defaults but keeps onboarding state. */
    suspend fun reset() {
        store.edit { prefs -> prefs.write(Settings(onboardingDone = prefs.toSettings().onboardingDone)) }
    }
}
