package com.resonance.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.resonance.app.data.RecordingMeta
import com.resonance.app.data.Setup
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Thin ViewModel: exposes the shared [PracticeSession] plus persisted lists and their actions. */
class MainViewModel(app: Application) : AndroidViewModel(app) {
    val session: PracticeSession = (app as ResonanceApp).session
    val setups: StateFlow<List<Setup>> = session.setupsRepo.setups.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val recordings: StateFlow<List<RecordingMeta>> =
        session.recordingsRepo.recordings.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun saveSetup(name: String) = viewModelScope.launch { session.setupsRepo.save(session.captureSetup(name)) }
    fun overwriteSetup(s: Setup) = viewModelScope.launch {
        session.setupsRepo.save(session.captureSetup(s.name).copy(id = s.id))
    }
    fun renameSetup(id: String, name: String) = viewModelScope.launch { session.setupsRepo.rename(id, name) }
    fun deleteSetup(id: String) = viewModelScope.launch { session.setupsRepo.delete(id) }
    fun renameRecording(id: String, name: String) = viewModelScope.launch { session.recordingsRepo.rename(id, name) }
    fun deleteRecording(r: RecordingMeta) = viewModelScope.launch { session.recordingsRepo.delete(r) }
}
