package com.resonance.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.resonance.app.R
import com.resonance.app.ui.theme.Caption
import com.resonance.app.ui.theme.ResCard
import com.resonance.app.ui.theme.ResType
import com.resonance.app.ui.theme.ScreenColumn

@Composable
fun AboutScreen() {
    val ctx = LocalContext.current
    val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "1.0.0"
    ScreenColumn(title = "About") {
        ResCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.app_name), style = ResType.title)
                Caption(stringResource(R.string.tagline), align = TextAlign.Center)
                Caption("Version $version")
            }
        }
        ResCard {
            Text("Open-source licenses", style = ResType.label)
            Caption(
                "AndroidX (Core, Activity, Lifecycle, Navigation, DataStore, Media), Jetpack Compose and Material 3, " +
                    "Kotlin and kotlinx.coroutines are licensed under the Apache License 2.0. " +
                    "The YIN pitch detector follows de Cheveigne and Kawahara (2002). " +
                    "IBM Plex Mono is copyright 2017 IBM Corp., licensed under the SIL Open Font License 1.1. " +
                    "MP3 export uses jump3r (de.sciss:jump3r 1.0.5), a Java port of the LAME encoder, licensed under the GNU LGPL 2.1; " +
                    "its source is at github.com/Sciss/jump3r. Full license texts are bundled in assets/licenses.",
            )
        }
    }
}
