package me.myraclez.betternotes.core.storage

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import me.myraclez.betternotes.core.model.AppSettings
import me.myraclez.betternotes.core.model.ProtoCodec
import java.io.File
import java.io.IOException

/** User settings in `<root>/settings.pb`. Missing or damaged files fall back to the defaults. */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsRepository(root: File, io: CoroutineDispatcher) {
    private val file = AtomicFile(File(root, FILE_NAME))
    private val writes = io.limitedParallelism(1)

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    suspend fun load() {
        _settings.value = withContext(writes) { readOrDefault() }
    }

    /** Applies the change in memory at once (screens update immediately) and saves it in the background lane. */
    suspend fun update(change: (AppSettings) -> AppSettings) {
        withContext(writes) {
            val next = change(_settings.value)
            if (next == _settings.value) return@withContext
            _settings.value = next
            file.writeBytes(ProtoCodec.encode(next))
        }
    }

    private fun readOrDefault(): AppSettings {
        val bytes = try {
            file.readBytes()
        } catch (_: IOException) {
            null
        } ?: return AppSettings()
        return try {
            ProtoCodec.decodeAppSettings(bytes)
        } catch (_: IllegalArgumentException) {
            AppSettings()
        }
    }

    companion object {
        const val FILE_NAME = "settings.pb"
    }
}
