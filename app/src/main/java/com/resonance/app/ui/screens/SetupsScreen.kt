package com.resonance.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.resonance.app.MainViewModel
import com.resonance.app.data.Setup
import com.resonance.app.ui.theme.AccentButton
import com.resonance.app.ui.theme.Caption
import com.resonance.app.ui.theme.IconAction
import com.resonance.app.ui.theme.ResCard
import com.resonance.app.ui.theme.ResType
import com.resonance.app.ui.theme.ScreenColumn

@Composable
fun SetupsScreen(vm: MainViewModel, nav: NavController) {
    val setups by vm.setups.collectAsStateWithLifecycle()
    var saving by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Setup?>(null) }

    ScreenColumn(title = "Setups") {
        Caption("A setup stores tempo, time signature, subdivision, drone, temperament, key, transposition and reference pitch.")
        AccentButton("Save current as setup", { saving = true }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)
        if (setups.isEmpty()) Caption("Nothing saved yet. Try \u201CB\u266D Concert Scale Warmup\u201D.")
        setups.forEach { s ->
            ResCard {
                Text(s.name, style = ResType.label)
                Caption("${s.metronome.bpm} BPM \u00B7 ${s.metronome.beats}/${s.metronome.denominator} \u00B7 ${s.temperament.label} \u00B7 A4 ${"%.0f".format(s.a4)}")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AccentButton("Load", { vm.session.applySetup(s); nav.popBackStack() }, Modifier.weight(1f))
                    IconAction(Icons.Rounded.Save, "Overwrite ${s.name} with current state", { vm.overwriteSetup(s) })
                    IconAction(Icons.Rounded.Edit, "Rename ${s.name}", { renaming = s })
                    IconAction(Icons.Rounded.Delete, "Delete ${s.name}", { vm.deleteSetup(s.id) })
                }
            }
        }
    }
    if (saving) NameDialog("Name this setup", "", "Save", { saving = false }) { vm.saveSetup(it); saving = false }
    renaming?.let { s -> NameDialog("Rename setup", s.name, "Save", { renaming = null }) { vm.renameSetup(s.id, it); renaming = null } }
}
