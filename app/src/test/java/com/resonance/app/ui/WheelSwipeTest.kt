package com.resonance.app.ui

import android.app.Application
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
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
import kotlin.math.cos
import kotlin.math.sin

/**
 * Swiping a finger round the Notes wheel plays every note it crosses, and passing C changes octave.
 * One test per class: each app needs its own JVM because of the DataStore singleton.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
abstract class WheelSwipeTest {
    @get:Rule val compose = createEmptyComposeRule()
    protected lateinit var app: ResonanceApp

    protected fun openNotes(hold: Boolean) {
        app = ApplicationProvider.getApplicationContext<Application>() as ResonanceApp
        runBlocking { SettingsRepository(app).update { it.copy(onboardingDone = true) } }
        ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Tools").performClick()
        compose.waitForIdle()
        if (hold) { compose.onNodeWithContentDescription("Hold").performClick(); compose.waitForIdle() }
    }

    /** Centre (px) of the wheel note [name], measured from the screen. */
    private fun at(name: String): Offset {
        val b = compose.onNodeWithContentDescription(name).getBoundsInRoot()
        val d = compose.density.density
        return Offset((b.left.value + b.right.value) / 2 * d, (b.top.value + b.bottom.value) / 2 * d)
    }

    /** Drags one finger round the ring from slot [from] through [steps] slots (negative = anticlockwise). */
    protected fun swipe(from: Int, steps: Int, lift: Boolean = true) {
        val top = at("C")
        val bottom = at("F♯")
        val centre = Offset((top.x + bottom.x) / 2, (top.y + bottom.y) / 2)
        val r = (bottom.y - top.y) / 2
        fun point(slot: Float): Offset {
            val a = Math.toRadians(-90.0 + slot * 30.0)
            return Offset(centre.x + r * cos(a).toFloat(), centre.y + r * sin(a).toFloat())
        }
        compose.onRoot().performTouchInput {
            down(point(from.toFloat()))
            val n = kotlin.math.abs(steps) * 6
            for (i in 1..n) moveTo(point(from + steps * i / n.toFloat()))
            if (lift) up()
        }
        compose.waitForIdle()
    }

}

class SwipeLatchTest : WheelSwipeTest() {
    @Test fun swipeLatchesEveryNoteCrossed() {
        openNotes(hold = true)
        swipe(from = 0, steps = 4) // C to E
        assertEquals(setOf(0, 1, 2, 3, 4), app.session.notes.value.latched)
    }

}

class SwipeOctaveUpTest : WheelSwipeTest() {
    @Test fun swipingPastCGoesUpAnOctave() {
        openNotes(hold = true)
        swipe(from = 9, steps = 4) // A, A#, B, then C and C# an octave up
        assertEquals(setOf(9, 10, 11, 12, 13), app.session.notes.value.latched)
    }

}

class SwipeOctaveDownTest : WheelSwipeTest() {
    @Test fun swipingBackPastCGoesDownAnOctave() {
        openNotes(hold = true)
        swipe(from = 1, steps = -3) // C#, C, then B and A# an octave down
        assertEquals(setOf(1, 0, -1, -2), app.session.notes.value.latched)
    }

}

class SwipeWithoutHoldTest : WheelSwipeTest() {
    @Test fun withoutHoldOnlyTheNoteUnderTheFingerSounds() {
        openNotes(hold = false)
        swipe(from = 0, steps = 2, lift = false)
        assertEquals(setOf(2), app.session.notes.value.pressed)
        compose.onRoot().performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(emptySet<Int>(), app.session.notes.value.pressed)
    }
}
