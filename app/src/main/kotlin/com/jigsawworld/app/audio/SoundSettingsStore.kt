package com.jigsawworld.app.audio

import java.io.File

/** User sound preferences. Both default to on for a fresh install. */
data class SoundSettings(
    val musicEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
)

/**
 * Persists [SoundSettings] in one small file in app-private storage
 * (atomic write, same pattern as CoinStore/ProgressStore). A missing or
 * corrupt value falls back to the default (on) for that key only, so a
 * damaged file can never silence the game or crash a load.
 */
class SoundSettingsStore(private val directory: File) {

    private val file = File(directory, SETTINGS_FILE)

    @Synchronized
    fun load(): SoundSettings {
        if (!file.isFile) return SoundSettings()
        val raw = runCatching { file.readText() }.getOrNull() ?: return SoundSettings()
        var music = true
        var sfx = true
        for (line in raw.lineSequence()) {
            val parts = line.trim().split('=', limit = 2)
            if (parts.size != 2) continue
            val value = when (parts[1].trim().lowercase()) {
                "true", "1" -> true
                "false", "0" -> false
                else -> continue
            }
            when (parts[0].trim()) {
                KEY_MUSIC -> music = value
                KEY_SFX -> sfx = value
            }
        }
        return SoundSettings(musicEnabled = music, sfxEnabled = sfx)
    }

    @Synchronized
    fun save(settings: SoundSettings) {
        directory.mkdirs()
        val text = buildString {
            appendLine("version=1")
            appendLine("$KEY_MUSIC=${settings.musicEnabled}")
            appendLine("$KEY_SFX=${settings.sfxEnabled}")
        }
        val temp = File(directory, "$SETTINGS_FILE.tmp")
        temp.writeText(text)
        if (!temp.renameTo(file)) {
            file.writeText(text)
            temp.delete()
        }
    }

    companion object {
        private const val SETTINGS_FILE = "sound_settings.txt"
        private const val KEY_MUSIC = "music"
        private const val KEY_SFX = "sfx"
    }
}
