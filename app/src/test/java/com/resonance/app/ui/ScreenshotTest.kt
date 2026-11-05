package com.resonance.app.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.resonance.app.MainActivity
import com.resonance.app.audio.TemperamentType
import com.resonance.app.data.SettingsRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders every tool screen to PNGs to check that each fits without scrolling. Only runs with -Pscreenshots:
 * `gradle testDebugUnitTest -Pscreenshots --tests "*ScreenshotTest*"`; images land in app/build/screenshots.
 * Default size is a Galaxy S20 (411 x 891 dp); the `small_` shots use a compact 360 x 640 dp phone.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val out = File(System.getProperty("screenshotDir") ?: "build/screenshots")

    private fun launch(temperament: TemperamentType = TemperamentType.EQUAL, dark: Boolean = false, byron: Boolean = false) {
        assumeTrue(System.getProperty("screenshots") == "true")
        val app = ApplicationProvider.getApplicationContext<Application>()
        runBlocking { SettingsRepository(app).update { it.copy(onboardingDone = true, byron = byron, temperament = temperament, themeMode = if (dark) com.resonance.app.data.ThemeMode.DARK else com.resonance.app.data.ThemeMode.LIGHT) } }
        ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
    }

    private fun tab(name: String) { compose.onNodeWithContentDescription(name).performClick(); compose.waitForIdle() }

    /** Draws every window (the activity plus any open menu or dialog) into one image the size of the screen. */
    private fun shot(name: String) {
        compose.mainClock.advanceTimeBy(1000)
        compose.waitForIdle()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        out.mkdirs()
        @Suppress("UNCHECKED_CAST")
        val views = org.robolectric.util.ReflectionHelpers.getField<java.util.ArrayList<android.view.View>>(
            Class.forName("android.view.WindowManagerGlobal").getMethod("getInstance").invoke(null), "mViews",
        )
        val root = views.first()
        val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        views.forEachIndexed { i, v ->
            val lp = v.layoutParams as? android.view.WindowManager.LayoutParams
            canvas.save()
            if (i > 0 && lp != null) {
                if (lp.dimAmount > 0f && (lp.flags and android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND) != 0) canvas.drawColor(android.graphics.Color.argb((lp.dimAmount * 255).toInt(), 0, 0, 0))
                val loc = IntArray(2).also { v.getLocationOnScreen(it) }
                canvas.translate(maxOf(lp.x, loc[0]).toFloat(), maxOf(lp.y, loc[1]).toFloat())
            }
            v.draw(canvas)
            canvas.restore()
        }
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun allTools(prefix: String, dark: Boolean = false, byron: Boolean = false) {
        launch(dark = dark, byron = byron)
        shot("${prefix}metronome")
        tab("Tune"); shot("${prefix}tune")
        tab("Tools"); shot("${prefix}tools_notes")
        tab("Intervals"); shot("${prefix}tools_intervals")
        tab("Tuning"); shot("${prefix}tools_temperament")
        tab("Recordings"); shot("${prefix}recordings")
    }

    @Test fun phone() = allTools("")

    @Test fun byronPhone() = allTools("byron_", byron = true)

    @Test fun byronDark() = allTools("byron_dark_", dark = true, byron = true)

    @Test fun byronScreen() {
        launch(byron = true)
        tab("Settings"); shot("byron_settings")
        compose.onNodeWithContentDescription("Byron’s colors").performClick(); compose.waitForIdle()
        shot("byron_screen")
        compose.onNodeWithContentDescription("Metronome, color", substring = true).performClick()
        shot("byron_picker")
    }

    @Test fun darkPhone() = allTools("dark_", dark = true)

    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    @Test fun smallPhone() = allTools("small_")

    @Test fun temperamentMenuOpen() {
        launch(TemperamentType.JUST_MAJOR)
        tab("Tune")
        compose.onNodeWithContentDescription("Temperament: Just major").performClick()
        shot("tune_temperament_menu")
    }

    @Test fun notesPlaying() {
        launch()
        tab("Tools")
        // Same taps a player would make: Hold on, then C, E and G latch.
        tab("Hold")
        listOf("C", "E", "G").forEach { tab(it) }
        shot("tools_notes_playing")
        (ApplicationProvider.getApplicationContext<Application>() as com.resonance.app.ResonanceApp).session.stopAll()
    }

    @Test fun justTuning() {
        launch(TemperamentType.JUST_MAJOR)
        tab("Tools"); tab("Tuning")
        shot("tools_temperament_just")
    }

    @Test fun scrubDrum() {
        launch()
        val px = compose.density.density
        compose.onNodeWithContentDescription("Beats:", substring = true).performTouchInput {
            down(center)
            advanceEventTime(800)
            moveBy(androidx.compose.ui.geometry.Offset(0f, 0f))
            repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(0f, -70f * px / 10)) } // finger still down
        }
        shot("metronome_scrub_drum")
        compose.onNodeWithContentDescription("Beats:", substring = true).performTouchInput { up() }
    }

    @Test fun scrubDrumWide() {
        launch(TemperamentType.PYTHAGOREAN)
        tab("Tune")
        val px = compose.density.density
        compose.onNodeWithContentDescription("Temperament:", substring = true).performTouchInput {
            down(center)
            advanceEventTime(800)
            moveBy(androidx.compose.ui.geometry.Offset(0f, 0f))
            repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(0f, -50f * px / 10)) }
        }
        shot("tune_scrub_temperament")
        compose.onNodeWithContentDescription("Temperament:", substring = true).performTouchInput { up() }
    }

    @Test fun pickerOpenByTap() {
        launch()
        tab("Tune")
        compose.onNodeWithContentDescription("Reference A4:", substring = true).performClick()
        shot("tune_picker_reference")
    }

    @Test fun customTemperament() {
        launch(TemperamentType.CUSTOM)
        tab("Tools"); tab("Tuning")
        shot("tools_temperament_custom")
    }
}
