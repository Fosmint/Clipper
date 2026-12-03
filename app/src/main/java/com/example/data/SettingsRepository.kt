package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.clipperDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "clipper_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val GROQ_API_KEY = stringPreferencesKey("groq_api_key")
        val RENDER_PROFILE = stringPreferencesKey("render_profile")
        val DEFAULT_FRAME_MODE = stringPreferencesKey("default_frame_mode")
        val DEFAULT_WEBCAM_CORNER = stringPreferencesKey("default_webcam_corner")
    }

    val settingsFlow: Flow<AppSettings> = context.clipperDataStore.data.map { prefs ->
        val profile = prefs[Keys.RENDER_PROFILE]
            ?.let { name -> RenderProfile.entries.firstOrNull { it.name == name } }
            ?: RenderProfile.FULL_HD_30_FAST
        val frameMode = prefs[Keys.DEFAULT_FRAME_MODE]
            ?.let { name -> FrameLayoutMode.entries.firstOrNull { it.name == name } }
            ?: FrameLayoutMode.CENTER_9_16
        val corner = prefs[Keys.DEFAULT_WEBCAM_CORNER]
            ?.let { name -> WebcamCorner.entries.firstOrNull { it.name == name } }
            ?: WebcamCorner.BOTTOM_RIGHT

        AppSettings(
            groqApiKey = prefs[Keys.GROQ_API_KEY].orEmpty(),
            renderProfile = profile,
            defaultFrameMode = frameMode,
            defaultWebcamCorner = corner
        )
    }

    suspend fun saveGroqApiKey(apiKey: String) {
        context.clipperDataStore.edit { prefs ->
            prefs[Keys.GROQ_API_KEY] = apiKey.trim()
        }
    }

    suspend fun saveRenderProfile(profile: RenderProfile) {
        context.clipperDataStore.edit { prefs ->
            prefs[Keys.RENDER_PROFILE] = profile.name
        }
    }

    suspend fun saveDefaultFrameSettings(mode: FrameLayoutMode, corner: WebcamCorner) {
        context.clipperDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_FRAME_MODE] = mode.name
            prefs[Keys.DEFAULT_WEBCAM_CORNER] = corner.name
        }
    }
}
