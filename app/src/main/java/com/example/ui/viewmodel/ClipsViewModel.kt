package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ClipperApplication
import com.example.data.SavedClip
import com.example.service.ClipJobCoordinator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ClipsUiState(
    val isLoading: Boolean = true,
    val clips: List<SavedClip> = emptyList(),
    val activePlayerClip: SavedClip? = null,
    val statusMessage: String? = null
)

class ClipsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ClipperApplication

    private val _uiState = MutableStateFlow(ClipsUiState())
    val uiState: StateFlow<ClipsUiState> = _uiState.asStateFlow()

    init {
        refreshClips()
        viewModelScope.launch {
            ClipJobCoordinator.clipsRefreshTick.collect { tick ->
                if (tick > 0L) {
                    refreshClips()
                }
            }
        }
    }

    fun refreshClips() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val loaded = app.clipRepository.loadSavedClips()
            _uiState.update { state ->
                val stillExists = state.activePlayerClip?.let { active ->
                    loaded.firstOrNull { it.id == active.id }
                }
                state.copy(
                    isLoading = false,
                    clips = loaded,
                    activePlayerClip = stillExists
                )
            }
        }
    }

    fun openClip(clip: SavedClip) {
        _uiState.update { it.copy(activePlayerClip = clip) }
    }

    fun openClipByUri(uri: Uri) {
        viewModelScope.launch {
            val loaded = app.clipRepository.loadSavedClips()
            val target = loaded.firstOrNull { it.contentUri == uri } ?: loaded.firstOrNull()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    clips = loaded,
                    activePlayerClip = target
                )
            }
        }
    }

    fun closePlayer() {
        _uiState.update { it.copy(activePlayerClip = null) }
    }

    fun deleteClip(clip: SavedClip) {
        viewModelScope.launch {
            val ok = app.clipRepository.deleteClip(clip.contentUri)
            if (ok) {
                val updated = app.clipRepository.loadSavedClips()
                _uiState.update {
                    it.copy(
                        clips = updated,
                        activePlayerClip = if (it.activePlayerClip?.id == clip.id) null else it.activePlayerClip,
                        statusMessage = "Клип удалён"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(statusMessage = "Не удалось удалить файл из галереи")
                }
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
