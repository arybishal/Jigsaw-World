package com.jigsawworld.app.audio

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SoundSettingsStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `defaults to music and effects on with no file`() {
        val settings = SoundSettingsStore(folder.newFolder()).load()
        assertTrue(settings.musicEnabled)
        assertTrue(settings.sfxEnabled)
    }

    @Test
    fun `saved choices persist across store instances`() {
        val dir = folder.newFolder()
        SoundSettingsStore(dir).save(SoundSettings(musicEnabled = false, sfxEnabled = true))
        val loaded = SoundSettingsStore(dir).load()
        assertFalse(loaded.musicEnabled)
        assertTrue(loaded.sfxEnabled)

        SoundSettingsStore(dir).save(SoundSettings(musicEnabled = true, sfxEnabled = false))
        val reloaded = SoundSettingsStore(dir).load()
        assertTrue(reloaded.musicEnabled)
        assertFalse(reloaded.sfxEnabled)
    }

    @Test
    fun `both off persists`() {
        val dir = folder.newFolder()
        SoundSettingsStore(dir).save(SoundSettings(musicEnabled = false, sfxEnabled = false))
        assertEquals(
            SoundSettings(musicEnabled = false, sfxEnabled = false),
            SoundSettingsStore(dir).load(),
        )
    }

    @Test
    fun `corrupt file falls back to defaults`() {
        val dir = folder.newFolder()
        File(dir, "sound_settings.txt").writeText("not a settings file!!!\n===\n")
        val settings = SoundSettingsStore(dir).load()
        assertTrue(settings.musicEnabled)
        assertTrue(settings.sfxEnabled)
    }

    @Test
    fun `one corrupt value only resets that key`() {
        val dir = folder.newFolder()
        File(dir, "sound_settings.txt").writeText("version=1\nmusic=false\nsfx=banana\n")
        val settings = SoundSettingsStore(dir).load()
        assertFalse(settings.musicEnabled)
        assertTrue(settings.sfxEnabled)
    }

    @Test
    fun `save creates the directory when missing`() {
        val dir = File(folder.newFolder(), "progress")
        SoundSettingsStore(dir).save(SoundSettings(musicEnabled = false, sfxEnabled = false))
        assertFalse(SoundSettingsStore(dir).load().musicEnabled)
    }
}
