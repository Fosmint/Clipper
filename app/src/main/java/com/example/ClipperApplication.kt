package com.example

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.example.data.MediaStoreClipRepository
import com.example.data.SettingsRepository
import com.example.engine.EngineManager
import com.example.logging.AppLogger
import com.example.logging.CrashHandler
import com.example.logging.LogTag
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ClipperApplication : Application(), ImageLoaderFactory {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var clipRepository: MediaStoreClipRepository
        private set

    lateinit var engineManager: EngineManager
        private set

    override fun onCreate() {
        super.onCreate()
        CrashHandler.install(this)

        AppLogger.i(
            LogTag.APP,
            "Запуск Клиппер (${BuildConfig.VERSION_NAME}) | ${Build.MANUFACTURER} ${Build.MODEL} | Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) | ABI: ${Build.SUPPORTED_ABIS.joinToString()}"
        )

        settingsRepository = SettingsRepository(this)
        clipRepository = MediaStoreClipRepository(this)
        engineManager = EngineManager(this)

        appScope.launch {
            engineManager.initialize()
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }
}
