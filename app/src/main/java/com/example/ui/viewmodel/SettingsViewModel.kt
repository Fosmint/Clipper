package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ClipperApplication
import com.example.data.AppSettings
import com.example.data.EnginesStatus
import com.example.data.RenderProfile
import com.example.logging.AppLogger
import com.example.logging.LogTag
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ClipperApplication

    val settings: StateFlow<AppSettings> = app.settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings()
    )

    val enginesStatus: StateFlow<EnginesStatus> = app.engineManager.status

    private val _groqKeyDraft = MutableStateFlow("")
    val groqKeyDraft: StateFlow<String> = _groqKeyDraft.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    init {
        viewModelScope.launch {
            _groqKeyDraft.value = app.settingsRepository.settingsFlow.first().groqApiKey
        }
    }

    fun onGroqKeyChange(value: String) {
        _groqKeyDraft.value = value
    }

    fun saveGroqApiKey() {
        viewModelScope.launch {
            val cleaned = _groqKeyDraft.value.trim()
            app.settingsRepository.saveGroqApiKey(cleaned)
            _groqKeyDraft.value = cleaned
            AppLogger.i(
                LogTag.APP,
                if (cleaned.isNotEmpty()) "Groq API Key сохранён (${cleaned.take(6)}...)" else "Groq API Key очищен"
            )
            _toastMessage.value = if (cleaned.isNotEmpty()) "Groq API Key сохранён" else "Groq API Key очищен"
        }
    }

    fun selectRenderProfile(profile: RenderProfile) {
        viewModelScope.launch {
            app.settingsRepository.saveRenderProfile(profile)
            AppLogger.i(LogTag.APP, "Выбран профиль рендера: ${profile.title}")
        }
    }

    fun updateYtDlp() {
        viewModelScope.launch {
            val message = app.engineManager.updateYtDlp()
            _toastMessage.value = message
        }
    }

    fun reinitializeEngines() {
        viewModelScope.launch {
            app.engineManager.initialize(forceReinit = true)
        }
    }

    fun clearToastMessage() {
        _toastMessage.value = null
    }
}
