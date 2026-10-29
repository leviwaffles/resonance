package com.resonance.app.ui

import android.app.Application
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.resonance.app.MainActivity
import com.resonance.app.ResonanceApp
import com.resonance.app.data.SettingsRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Press and hold Beats or Note, then slide up or down, to step the time signature. One test per class (own JVM). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
abstract class ScrubTest {
    @get:Rule val compose = createEmptyComposeRule()
    protected lateinit var app: ResonanceApp

    protected fun open() {
        app = ApplicationProvider.getApplicationContext<Application>() as ResonanceApp
        runBlocking { SettingsRepository(app).update { it.copy(onboardingDone = true) } }
        ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
    }

    /** Holds the field past the long-press time, then slides [dyDp] (negative = up) and lets go. */
    protected fun holdAndSlide(field: String, dyDp: Float) {
        val px = dyDp * compose.density.density
        compose.onNodeWithContentDescription(field, substring = true).performTouchInput {
            down(center)
            advanceEventTime(800)
            moveBy(Offset(0f, 0f))
            repeat(10) { moveBy(Offset(0f, px / 10)) }
            up()
        }
        compose.waitForIdle()
    }
}

class ScrubBeatsUpTest : ScrubTest() {
    @Test fun slidingUpAddsBeats() {
        open()
        holdAndSlide("Beats:", -(44f * 3 + 16f)) // three steps up from 4 (plus the touch slop)
        assertEquals(7, app.session.metronome.value.beats)
    }
}

class ScrubNoteDownTest : ScrubTest() {
    @Test fun slidingDownPicksASmallerNoteValue() {
        open()
        holdAndSlide("Note:", 44f + 16f) // one step down from /4
        assertEquals(2, app.session.metronome.value.denominator)
    }
}

class ScrubTapOpensMenuTest : ScrubTest() {
    @Test fun aTapOpensThePickerAndATapPicksAValue() {
        open()
        compose.onNodeWithContentDescription("Beats:", substring = true).performClick() // opens the drum, 4 in the middle
        compose.waitForIdle()
        compose.onNodeWithText("6").performClick() // two rows up
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        assertEquals(6, app.session.metronome.value.beats)
    }
}

class ScrubReferencePitchTest : ScrubTest() {
    @Test fun slidingStepsReferencePitchByOneHz() {
        open()
        compose.onNodeWithContentDescription("Tune").performClick()
        compose.waitForIdle()
        holdAndSlide("Reference A4:", -(44f * 2 + 16f)) // two steps up from 440
        assertEquals(442.0, app.session.settings.value.a4, 0.0)
    }
}

class ScrubTemperamentTest : ScrubTest() {
    @Test fun slidingMovesThroughTemperaments() {
        open()
        compose.onNodeWithContentDescription("Tune").performClick()
        compose.waitForIdle()
        holdAndSlide("Temperament:", -(44f + 16f)) // Equal -> Just major
        assertEquals(com.resonance.app.audio.TemperamentType.JUST_MAJOR, app.session.settings.value.temperament)
    }
}
