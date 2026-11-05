package com.resonance.app.data

import com.resonance.app.audio.ClickSound
import com.resonance.app.audio.TemperamentType
import com.resonance.app.audio.Tuning

enum class TunerView { METER, HISTORY }
enum class FocusBehavior { DUCK, PAUSE }
enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

/** All persisted user settings, including the shared tuning parameters. */
data class Settings(
    val accentIndex: Int = 0,
    val a4: Double = 440.0,
    /** Semitones the written note sits above concert pitch (Bb trumpet = 2). */
    val transpose: Int = 0,
    val temperament: TemperamentType = TemperamentType.EQUAL,
    val key: Int = 0,
    val custom: List<Double> = List(12) { 0.0 },
    val inTuneWindow: Int = 5,
    val tunerView: TunerView = TunerView.METER,
    val clickSound: ClickSound = ClickSound.WOOD,
    val haptics: Boolean = false,
    val screenPulse: Boolean = false,
    val headphoneHintDismissed: Boolean = false,
    val focusBehavior: FocusBehavior = FocusBehavior.DUCK,
    val gateSensitivity: Float = 0.5f,
    val feedbackGuard: Boolean = true,
    val keepAwake: Boolean = true,
    val onboardingDone: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Use Themed Launcher's accent color when it is installed, instead of [accentIndex]. */
    val matchLauncher: Boolean = true,
    /** Byron's colors: a bright color per part of the app, replacing the accent when on. */
    val byron: Boolean = false,
    val byronColors: Map<ColorPart, Int> = ByronColors.defaults,
    /** How much of each color washes into backgrounds and cards: 0 some, 1 more, 2 most. */
    val byronLevel: Int = 1,
) {
    val tuning: Tuning = Tuning(a4, temperament, key, custom)
}
