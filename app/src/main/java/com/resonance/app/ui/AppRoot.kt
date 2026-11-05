package com.resonance.app.ui

import android.graphics.Color as AColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import com.resonance.app.ui.theme.PaperLight
import com.resonance.app.ui.theme.accentTint
import com.resonance.app.ui.theme.isDark
import com.resonance.app.ui.theme.onAccentFor
import com.resonance.app.ui.theme.shadeBrush
import com.resonance.app.ui.theme.shownAccent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.resonance.app.MainViewModel
import com.resonance.app.data.ColorPart
import com.resonance.app.ui.screens.AboutScreen
import com.resonance.app.ui.screens.ByronColorsScreen
import com.resonance.app.ui.theme.PartAccent
import com.resonance.app.ui.theme.partColor
import com.resonance.app.ui.screens.MetronomeScreen
import com.resonance.app.ui.screens.OnboardingScreen
import com.resonance.app.ui.screens.RecordingDetailScreen
import com.resonance.app.ui.screens.RecordingsScreen
import com.resonance.app.ui.screens.SettingsScreen
import com.resonance.app.ui.screens.SetupsScreen
import com.resonance.app.ui.screens.ToolsScreen
import com.resonance.app.ui.screens.TunerScreen
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.resonance.app.ui.theme.IconAction
import com.resonance.app.ui.theme.Ink
import com.resonance.app.ui.theme.InkHairline
import com.resonance.app.ui.theme.InkSecondary
import com.resonance.app.ui.theme.LocalAccent
import com.resonance.app.ui.theme.Paper
import com.resonance.app.ui.theme.ResType
import com.resonance.app.ui.theme.ResonanceTheme
import com.resonance.app.ui.theme.rememberReduceMotion

private data class Tab(val route: String, val label: String, val icon: ImageVector, val match: String, val part: ColorPart)

private val TABS = listOf(
    Tab("metronome", "Metronome", Icons.Rounded.Timer, "metronome", ColorPart.METRONOME),
    Tab("tune", "Tune", Icons.Rounded.Tune, "tune", ColorPart.TUNER),
    Tab("tools/0", "Tools", Icons.Rounded.Piano, "tools", ColorPart.TOOLS),
    Tab("recordings", "Recordings", Icons.Rounded.Mic, "recording", ColorPart.RECORDINGS),
    Tab("settings", "Settings", Icons.Rounded.Settings, "settings", ColorPart.APP),
)

@Composable
fun AppRoot(vm: MainViewModel) {
    val session = vm.session
    val loaded by session.loaded.collectAsStateWithLifecycle()
    val settings by session.settings.collectAsStateWithLifecycle()
    val dark = isDark(settings.themeMode)
    val activity = LocalContext.current as? ComponentActivity
    val launcher by com.resonance.app.data.LauncherAccent.current.collectAsStateWithLifecycle()

    // The bottom bar is paper-colored now, so both system bars just follow light/dark.
    DisposableEffect(dark) {
        val style = if (dark) SystemBarStyle.dark(AColor.TRANSPARENT) else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
        activity?.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        onDispose { }
    }

    ResonanceTheme(
        settings.accentIndex, settings.themeMode,
        launcherAccent = if (settings.matchLauncher) launcher else null,
        byronColors = if (settings.byron) settings.byronColors else null,
        byronLevel = settings.byronLevel,
    ) {
        Box(Modifier.fillMaxSize().background(Paper)) {
            when {
                !loaded -> {}
                !settings.onboardingDone -> OnboardingScreen(vm)
                else -> MainScaffold(vm)
            }
        }
    }
}

@Composable
private fun MainScaffold(vm: MainViewModel) {
    val session = vm.session
    val nav = rememberNavController()
    // With Byron's colors the area behind the screens (and the bottom bar) takes the open section's color.
    val openRoute = nav.currentBackStackEntryAsState().value?.destination?.route ?: "metronome"
    val sectionPart = when {
        openRoute.startsWith("metronome") || openRoute == "setups" -> ColorPart.METRONOME
        openRoute == "tune" -> ColorPart.TUNER
        openRoute.startsWith("tools") -> ColorPart.TOOLS
        openRoute.startsWith("recording") -> ColorPart.RECORDINGS
        else -> ColorPart.APP
    }
    val sectionColor = com.resonance.app.ui.theme.LocalPartColors.current?.get(sectionPart)
    val base = com.resonance.app.ui.theme.LocalBasePaper.current
    val sectionBg by androidx.compose.animation.animateColorAsState(
        if (sectionColor == null) base else com.resonance.app.ui.theme.sectionPaper(base, sectionColor, com.resonance.app.ui.theme.LocalByronLevel.current),
        tween(250), label = "section",
    )
    val settings by session.settings.collectAsStateWithLifecycle()
    val summary by session.activeSummary.collectAsStateWithLifecycle()
    val any by session.anyActive.collectAsStateWithLifecycle()
    val sounding by session.sounding.collectAsStateWithLifecycle()
    val recording by session.recording.collectAsStateWithLifecycle()
    val tuner by session.tunerRunning.collectAsStateWithLifecycle()
    val metroOn by session.metroRunning.collectAsStateWithLifecycle()
    val beat by session.engine.beat.collectAsStateWithLifecycle()
    val accent = partColor(ColorPart.PULSE)
    val reduce = rememberReduceMotion()
    val view = LocalView.current
    val pulse = remember { Animatable(0f) }

    DisposableEffect(settings.keepAwake, any, tuner) {
        view.keepScreenOn = settings.keepAwake && (any || tuner)
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(beat.seq) {
        if (settings.screenPulse && metroOn && !reduce && beat.seq > 0 && beat.audible) {
            pulse.snapTo(0.10f); pulse.animateTo(0f, tween(220))
        }
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = sectionBg,
            bottomBar = {
                Column {
                    val active = buildSet {
                        if (metroOn) add("metronome")
                        if (sounding) add("tools")
                        if (recording) add("recording")
                    }
                    // Short breaks (the gap between interval notes, a re-tap) don't make the dots or Stop flicker.
                    val shownActive = rememberLingering(active) { old, new -> old.containsAll(new) && new.size < old.size }
                    val shownSummary = rememberLingering(summary) { old, new -> new.isBlank() && old.isNotBlank() }
                    androidx.compose.runtime.CompositionLocalProvider(com.resonance.app.ui.theme.LocalPaper provides sectionBg) {
                        PartAccent(ColorPart.BAR, tintSurfaces = false) { BottomBar(nav, shownActive, shownSummary) { session.stopAll() } }
                    }
                }
            },
        ) { pad ->
            NavHost(
                nav, startDestination = "metronome", modifier = Modifier.padding(pad),
                enterTransition = { fadeIn(tween(200)) }, exitTransition = { fadeOut(tween(150)) },
                popEnterTransition = { fadeIn(tween(200)) }, popExitTransition = { fadeOut(tween(150)) },
            ) {
                composable("tune") { PartAccent(ColorPart.TUNER) { TunerScreen(vm) } }
                composable("metronome") { PartAccent(ColorPart.METRONOME) { MetronomeScreen(vm, nav) } }
                composable("tools/{tab}", listOf(navArgument("tab") { type = NavType.IntType })) {
                    PartAccent(ColorPart.TOOLS) { ToolsScreen(vm, it.arguments?.getInt("tab") ?: 0) }
                }
                composable("recordings") { PartAccent(ColorPart.RECORDINGS) { RecordingsScreen(vm, nav) } }
                composable("recording/{id}", listOf(navArgument("id") { type = NavType.StringType })) {
                    PartAccent(ColorPart.RECORDINGS) { RecordingDetailScreen(vm, nav, it.arguments?.getString("id") ?: "") }
                }
                composable("settings") { PartAccent(ColorPart.APP) { SettingsScreen(vm, nav) } }
                composable("setups") { PartAccent(ColorPart.METRONOME) { SetupsScreen(vm, nav) } }
                composable("about") { PartAccent(ColorPart.APP) { AboutScreen() } }
                composable("byron") { PartAccent(ColorPart.APP) { ByronColorsScreen(vm) } }
            }
        }
        // Non-interactive beat pulse overlay.
        Box(Modifier.fillMaxSize().drawBehind { drawRect(accent, alpha = pulse.value) })
    }
}

/**
 * Running tools are marked with a dot on their tab, and a Stop-all button joins the bar while anything plays.
 * This replaces a "now playing" strip above the bar: the strip changed the screen height, which made the
 * dial and note wheel shrink the moment you started them.
 */
@Composable
private fun BottomBar(nav: NavHostController, activeTabs: Set<String>, summary: String, onStopAll: () -> Unit) {
    val accent = LocalAccent.current
    val onAccent = com.resonance.app.ui.theme.LocalOnAccent.current
    val hair = InkHairline
    val parts = com.resonance.app.ui.theme.LocalPartColors.current
    val route = nav.currentBackStackEntryAsState().value?.destination?.route ?: "metronome"
    // Paper-colored bar with a hairline on top: the accent is kept for the selected tab and Stop.
    Row(
        Modifier.fillMaxWidth().background(Paper)
            .drawBehind { drawLine(hair, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), strokeWidth = 1.dp.toPx()) }
            .navigationBarsPadding().height(48.dp),
    ) {
        TABS.forEach { t ->
            val selected = route.startsWith(t.match) || (t.match == "metronome" && route == "setups") ||
                (t.match == "settings" && (route == "about" || route == "byron"))
            val running = t.match in activeTabs
            val tint = if (selected) accent else InkSecondary
            Column(
                Modifier.weight(1f).fillMaxHeight()
                    .clickable(role = androidx.compose.ui.semantics.Role.Tab) {
                        nav.navigate(t.route) {
                            popUpTo("metronome") { saveState = true }
                            launchSingleTop = true
                            restoreState = t.match != "tools"
                        }
                    }
                    .semantics {
                        contentDescription = t.label + (if (running) ", playing" else "") + (if (selected) ", selected" else "")
                    },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                val own = parts?.get(t.part)
                if (own != null) {
                    // Byron's colors: every tab always shows its section's color, and the open one sits in a
                    // filled pill of it, so the colors double as a map of the app.
                    val fill by androidx.compose.animation.core.animateFloatAsState(if (selected) 1f else 0f, tween(200), label = "tab")
                    Box(
                        Modifier.size(width = 52.dp, height = 32.dp)
                            .background(own.copy(alpha = 0.16f + 0.84f * fill), androidx.compose.foundation.shape.RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.material3.Icon(
                            t.icon, contentDescription = null, modifier = Modifier.size(22.dp),
                            tint = androidx.compose.ui.graphics.lerp(own, onAccentFor(own), fill),
                        )
                        if (running) Box(
                            Modifier.align(Alignment.TopEnd).offset(x = (-6).dp, y = 3.dp).size(7.dp)
                                .background(if (selected) onAccentFor(own) else own, androidx.compose.foundation.shape.CircleShape),
                        )
                    }
                    return@Column
                }
                Box(
                    Modifier.width(20.dp).height(2.dp)
                        .background(if (selected) accent else Color.Transparent, androidx.compose.foundation.shape.RoundedCornerShape(1.dp)),
                )
                androidx.compose.foundation.layout.Spacer(Modifier.height(4.dp))
                Box {
                    androidx.compose.material3.Icon(t.icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = tint)
                    if (running) Box(
                        Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-2).dp).size(7.dp)
                            .background(accent, androidx.compose.foundation.shape.CircleShape),
                    )
                }
            }
        }
        // Stop slides and fades in when something starts, and out again when everything has stopped.
        var lastSummary by remember { mutableStateOf(summary) }
        if (summary.isNotBlank()) lastSummary = summary
        androidx.compose.animation.AnimatedVisibility(
            visible = summary.isNotBlank(),
            enter = androidx.compose.animation.expandHorizontally(tween(220)) + androidx.compose.animation.fadeIn(tween(220)) + androidx.compose.animation.scaleIn(tween(220), initialScale = 0.6f),
            exit = androidx.compose.animation.shrinkHorizontally(tween(260)) + androidx.compose.animation.fadeOut(tween(200)) + androidx.compose.animation.scaleOut(tween(220), targetScale = 0.6f),
        ) {
            Box(
                Modifier.width(72.dp).fillMaxHeight().clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onStopAll)
                    .semantics { contentDescription = "Stop all: $lastSummary" },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(32.dp).background(accent, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(20.dp), tint = onAccent)
                }
            }
        }
    }
}

/**
 * [value], except that a change [shouldLinger] approves (something stopping) only shows after [lingerMs];
 * if the value changes back in the meantime, nothing visible changes at all.
 */
@Composable
private fun <T> rememberLingering(value: T, lingerMs: Long = 700, shouldLinger: (old: T, new: T) -> Boolean): T {
    var shown by remember { mutableStateOf(value) }
    LaunchedEffect(value) {
        if (shouldLinger(shown, value)) kotlinx.coroutines.delay(lingerMs)
        shown = value
    }
    return shown
}
