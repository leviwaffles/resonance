package com.resonance.app.ui

import android.app.Application
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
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

/**
 * Starting a tool must not resize the screen it is on (the note wheel and tempo dial used to shrink when the
 * "now playing" strip appeared). One check per class: each app needs its own JVM because of the DataStore singleton.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
open class LayoutStabilityTest {
    @get:Rule val compose = createEmptyComposeRule()

    protected fun launch(): ResonanceApp {
        val app = ApplicationProvider.getApplicationContext<Application>() as ResonanceApp
        runBlocking { SettingsRepository(app).update { it.copy(onboardingDone = true) } }
        ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
        return app
    }

    /** Waits for the session (which updates on a background dispatcher) to report [summary], then for the UI. */
    protected fun settle(app: ResonanceApp? = null, summary: String? = null) {
        if (app != null && summary != null) compose.waitUntil(5_000) { app.session.activeSummary.value.contains(summary) }
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
    }

    /** Pumps frames until the Stop-all button shows (waitUntil alone does not run the paused main looper). */
    protected fun awaitStopAll() {
        repeat(50) {
            compose.mainClock.advanceTimeBy(100)
            compose.waitForIdle()
            if (compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Stop all", substring = true)).fetchSemanticsNodes().isNotEmpty()) return
            Thread.sleep(20)
        }
        throw AssertionError("Stop-all button never appeared")
    }

    @Test open fun noteWheelKeepsItsSizeWhileNotesPlay() {
        val app = launch()
        compose.onNodeWithContentDescription("Tools").performClick()
        settle()
        val before = compose.onNodeWithContentDescription("C").getBoundsInRoot()
        app.session.setHold(true)
        app.session.notePress(0)
        settle(app, "Notes")
        awaitStopAll()
        val after = compose.onNodeWithContentDescription("C, selected", substring = true).getBoundsInRoot()
        assertEquals(before, after)
        app.session.stopAll()
    }

}

class TempoDialStabilityTest : LayoutStabilityTest() {
    @Test fun tempoDialKeepsItsSizeWhileRunning() {
        val app = launch()
        val before = compose.onNodeWithContentDescription("Tempo", substring = true).getBoundsInRoot()
        app.session.setMetronomeRunning(true)
        settle(app, "Metronome")
        awaitStopAll()
        val after = compose.onNodeWithContentDescription("Tempo", substring = true).getBoundsInRoot()
        assertEquals(before, after)
        app.session.stopAll()
    }

    // Only the dial check runs in this class.
    override fun noteWheelKeepsItsSizeWhileNotesPlay() {}
}
