package com.jigsawworld.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.jigsawworld.app.R
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * App-scoped sound engine (one instance in AppContainer).
 *
 * - Short effects play through a [SoundPool] (max 6 streams), each with its
 *   own volume/priority and a per-effect throttle from [SoundPolicy] so
 *   rapid taps/drags cannot stack the same sound. An effect tapped before
 *   its sample finished loading is dropped, never queued late.
 * - Background music is one looping [MediaPlayer] at low volume. The
 *   desired track follows the navigation route; asking for the track that
 *   is already playing never restarts it.
 * - Music only plays while the app is in the foreground, music is enabled
 *   in Settings, and audio focus is granted. Transient focus loss pauses,
 *   "can duck" loss lowers the volume, permanent loss pauses until the app
 *   next comes to the foreground (or music is re-enabled).
 * - SFX play OVER the music: the SoundPool and the music MediaPlayer are
 *   fully independent, and nothing in-game (effects, completion sequence,
 *   pause overlay, ambience) pauses, ducks, or restarts the BGM. Only the
 *   Music toggle, backgrounding, external audio-focus loss, or a track
 *   context switch (home/daily/boss/gameplay) can stop it.
 * - Settings toggles apply immediately and persist off the main thread.
 *
 * All public methods are safe to call from any thread.
 */
class GameSoundManager(
    context: Context,
    private val settingsStore: SoundSettingsStore,
) {
    private val appContext: Context = context.applicationContext
    private val audioManager: AudioManager? =
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _settings = MutableStateFlow(settingsStore.load())
    val settings: StateFlow<SoundSettings> = _settings.asStateFlow()

    private val persistExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "sound-settings").apply { isDaemon = true }
    }

    // --- Sound effects -----------------------------------------------------
    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(MAX_STREAMS)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val sampleIds = HashMap<SoundEffect, Int>()
    private val loadedSamples = HashSet<Int>()
    private val lastPlayedAt = HashMap<SoundEffect, Long>()

    // --- Background music --------------------------------------------------
    private var musicPlayer: MediaPlayer? = null
    private var currentTrack: MusicTrack? = null
    private var desiredTrack: MusicTrack = MusicTrack.HOME
    private var ambiencePlayer: MediaPlayer? = null
    private var currentAmbience: AmbienceTrack = AmbienceTrack.NONE
    private var desiredAmbience: AmbienceTrack = AmbienceTrack.NONE
    private var foreground: Boolean = false
    private var focusDucked: Boolean = false
    private var focusState: FocusState = FocusState.NONE
    private var released: Boolean = false

    private enum class FocusState { NONE, GRANTED, TRANSIENT_LOSS, PERMANENT_LOSS }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        synchronized(this) {
            if (released) return@OnAudioFocusChangeListener
            when (change) {
                AudioManager.AUDIOFOCUS_GAIN -> {
                    focusState = FocusState.GRANTED
                    focusDucked = false
                    updateMusicLocked(allowFocusRequest = false)
                }
                AudioManager.AUDIOFOCUS_LOSS -> {
                    focusState = FocusState.PERMANENT_LOSS
                    focusDucked = false
                    updateMusicLocked(allowFocusRequest = false)
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    focusState = FocusState.TRANSIENT_LOSS
                    updateMusicLocked(allowFocusRequest = false)
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    focusDucked = true
                    applyMusicVolumeLocked()
                }
            }
        }
    }

    private var focusRequest: AudioFocusRequest? = null

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                synchronized(this) { loadedSamples += sampleId }
            }
        }
        for ((effect, resId) in EFFECT_RESOURCES) {
            val sampleId = soundPool.load(appContext, resId, 1)
            if (sampleId != 0) sampleIds[effect] = sampleId
        }
    }

    /** Plays one effect if SFX are on, the sample is loaded, and not throttled. */
    @Synchronized
    fun play(effect: SoundEffect) {
        if (released || !foreground || !_settings.value.sfxEnabled) return
        val sampleId = sampleIds[effect] ?: return
        if (sampleId !in loadedSamples) return
        val now = SystemClock.elapsedRealtime()
        if (!SoundPolicy.shouldPlay(effect, lastPlayedAt[effect], now)) return
        val volume = EFFECT_VOLUMES[effect] ?: 0.9f
        val streamId = soundPool.play(
            sampleId,
            volume,
            volume,
            EFFECT_PRIORITIES[effect] ?: 1,
            0,
            1f,
        )
        if (streamId != 0) lastPlayedAt[effect] = now
    }

    fun playButton() = play(SoundEffect.BUTTON)

    fun playWrong() = play(SoundEffect.WRONG)

    /** Route changed: switch the desired music track (no restart if same). */
    @Synchronized
    fun setMusicTrack(track: MusicTrack) {
        if (released) return
        desiredTrack = track
        updateMusicLocked(allowFocusRequest = false)
    }

    /** Collection ambience under gameplay music (NONE stops it). */
    @Synchronized
    fun setAmbience(track: AmbienceTrack) {
        if (released) return
        desiredAmbience = track
        updateMusicLocked(allowFocusRequest = false)
    }

    @Synchronized
    fun onForeground() {
        if (released) return
        foreground = true
        runCatching { soundPool.autoResume() }
        updateMusicLocked(allowFocusRequest = true)
    }

    @Synchronized
    fun onBackground() {
        if (released) return
        foreground = false
        runCatching { soundPool.autoPause() }
        updateMusicLocked(allowFocusRequest = false)
        abandonFocusLocked()
    }

    @Synchronized
    fun setMusicEnabled(enabled: Boolean) {
        if (released || _settings.value.musicEnabled == enabled) return
        updateSettingsLocked(_settings.value.copy(musicEnabled = enabled))
        if (enabled) {
            updateMusicLocked(allowFocusRequest = true)
        } else {
            updateMusicLocked(allowFocusRequest = false)
            abandonFocusLocked()
        }
    }

    @Synchronized
    fun setSfxEnabled(enabled: Boolean) {
        if (released || _settings.value.sfxEnabled == enabled) return
        updateSettingsLocked(_settings.value.copy(sfxEnabled = enabled))
        if (enabled) {
            // Audible confirmation that effects are back on (throttle bypassed
            // so it always sounds); turning off is silent by definition.
            lastPlayedAt.remove(SoundEffect.BUTTON)
            play(SoundEffect.BUTTON)
        }
    }

    /** Releases pool/player/focus. App-scoped: normally never called. */
    @Synchronized
    fun release() {
        if (released) return
        released = true
        abandonFocusLocked()
        musicPlayer?.let { player ->
            runCatching { player.stop() }
            player.release()
        }
        musicPlayer = null
        currentTrack = null
        ambiencePlayer?.let { player ->
            runCatching { player.stop() }
            player.release()
        }
        ambiencePlayer = null
        currentAmbience = AmbienceTrack.NONE
        soundPool.release()
        persistExecutor.shutdown()
    }

    private fun updateSettingsLocked(settings: SoundSettings) {
        _settings.value = settings
        persistExecutor.execute { runCatching { settingsStore.save(settings) } }
    }

    /**
     * Single place that decides whether music should be audible right now:
     * foreground + enabled + focus granted. Creates/swaps the player only
     * when the desired track actually changed.
     */
    private fun updateMusicLocked(allowFocusRequest: Boolean) {
        if (released) return
        val wantMusic = foreground && _settings.value.musicEnabled
        if (wantMusic && focusState != FocusState.GRANTED && allowFocusRequest) {
            requestFocusLocked()
        }
        val shouldPlay = wantMusic && focusState == FocusState.GRANTED
        if (!shouldPlay) {
            musicPlayer?.let { player ->
                if (runCatching { player.isPlaying }.getOrDefault(false)) {
                    runCatching { player.pause() }
                }
            }
            ambiencePlayer?.let { player ->
                if (runCatching { player.isPlaying }.getOrDefault(false)) {
                    runCatching { player.pause() }
                }
            }
            return
        }
        if (musicPlayer == null || currentTrack != desiredTrack) {
            musicPlayer?.let { player ->
                runCatching { player.stop() }
                player.release()
            }
            musicPlayer = null
            currentTrack = null
            val resId = when (desiredTrack) {
                MusicTrack.HOME -> R.raw.bgm_home
                MusicTrack.GAMEPLAY -> R.raw.bgm_gameplay
                MusicTrack.BOSS -> R.raw.bgm_boss
                MusicTrack.DAILY -> R.raw.bgm_daily
            }
            val player = MediaPlayer.create(
                appContext,
                resId,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
                0,
            ) ?: return
            player.isLooping = true
            player.setOnErrorListener { failed, _, _ ->
                synchronized(this) {
                    if (musicPlayer === failed) {
                        musicPlayer = null
                        currentTrack = null
                    }
                }
                runCatching { failed.release() }
                true
            }
            musicPlayer = player
            currentTrack = desiredTrack
        }
        // Ambience: second looping player, only in gameplay collections.
        if (desiredAmbience == AmbienceTrack.NONE) {
            ambiencePlayer?.let { player ->
                runCatching { player.stop() }
                player.release()
            }
            ambiencePlayer = null
            currentAmbience = AmbienceTrack.NONE
        } else if (ambiencePlayer == null || currentAmbience != desiredAmbience) {
            ambiencePlayer?.let { player ->
                runCatching { player.stop() }
                player.release()
            }
            ambiencePlayer = null
            currentAmbience = AmbienceTrack.NONE
            val ambResId = when (desiredAmbience) {
                AmbienceTrack.NONE -> 0
                AmbienceTrack.NATURE -> R.raw.amb_nature
                AmbienceTrack.OCEAN -> R.raw.amb_ocean
                AmbienceTrack.CITY -> R.raw.amb_city
                AmbienceTrack.MOUNTAIN -> R.raw.amb_mountain
                AmbienceTrack.GARDEN -> R.raw.amb_garden
                AmbienceTrack.ANIMALS -> R.raw.amb_animals
            }
            val player = MediaPlayer.create(
                appContext,
                ambResId,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
                0,
            )
            if (player != null) {
                player.isLooping = true
                player.setOnErrorListener { failed, _, _ ->
                    synchronized(this) {
                        if (ambiencePlayer === failed) {
                            ambiencePlayer = null
                            currentAmbience = AmbienceTrack.NONE
                        }
                    }
                    runCatching { failed.release() }
                    true
                }
                ambiencePlayer = player
                currentAmbience = desiredAmbience
            }
        }
        applyMusicVolumeLocked()
        musicPlayer?.let { player ->
            if (!runCatching { player.isPlaying }.getOrDefault(false)) {
                runCatching { player.start() }
            }
        }
        ambiencePlayer?.let { player ->
            if (!runCatching { player.isPlaying }.getOrDefault(false)) {
                runCatching { player.start() }
            }
        }
    }

    private fun applyMusicVolumeLocked() {
        // BGM volume never changes for SFX, the pause overlay, or
        // ambience — only an external audio-focus "can duck" loss lowers it.
        val volume = if (focusDucked) DUCK_VOLUME else MUSIC_VOLUME
        musicPlayer?.let { runCatching { it.setVolume(volume, volume) } }
        val ambVolume = if (focusDucked) 0.03f else AMBIENCE_VOLUME
        ambiencePlayer?.let { runCatching { it.setVolume(ambVolume, ambVolume) } }
    }

    private fun requestFocusLocked() {
        val manager = audioManager ?: run {
            // No audio service (should not happen on a real device): do not
            // block music forever waiting for a focus grant that cannot come.
            focusState = FocusState.GRANTED
            return
        }
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setOnAudioFocusChangeListener(focusListener, Handler(Looper.getMainLooper()))
                .build()
                .also { focusRequest = it }
            manager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            manager.requestAudioFocus(
                focusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN,
            )
        }
        focusState = if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            FocusState.GRANTED
        } else {
            FocusState.PERMANENT_LOSS
        }
    }

    private fun abandonFocusLocked() {
        val manager = audioManager
        if (manager != null && focusState != FocusState.NONE) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { manager.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                manager.abandonAudioFocus(focusListener)
            }
        }
        focusState = FocusState.NONE
        focusDucked = false
    }

    private companion object {
        const val MAX_STREAMS = 6
        const val MUSIC_VOLUME = 0.32f
        const val AMBIENCE_VOLUME = 0.12f
        const val DUCK_VOLUME = 0.10f

        val EFFECT_RESOURCES: Map<SoundEffect, Int> = mapOf(
            SoundEffect.BUTTON to R.raw.sfx_button,
            SoundEffect.PICKUP to R.raw.sfx_pickup,
            SoundEffect.SNAP to R.raw.sfx_snap,
            SoundEffect.JOIN to R.raw.sfx_join,
            SoundEffect.SHUFFLE to R.raw.sfx_shuffle,
            SoundEffect.WRONG to R.raw.sfx_wrong,
            SoundEffect.HINT to R.raw.sfx_hint,
            SoundEffect.COIN to R.raw.sfx_coin,
            SoundEffect.STAR to R.raw.sfx_star,
            SoundEffect.UNLOCK to R.raw.sfx_unlock,
            SoundEffect.WIN to R.raw.sfx_win,
            SoundEffect.STREAK to R.raw.sfx_streak,
            SoundEffect.MAGNET to R.raw.sfx_magnet,
            SoundEffect.DAILY_UNLOCK to R.raw.sfx_daily_unlock,
            SoundEffect.MONTH_COMPLETE to R.raw.sfx_month_complete,
            SoundEffect.COLLECTION_COMPLETE to R.raw.sfx_collection_complete,
            SoundEffect.LEVEL_UP to R.raw.sfx_level_up,
            SoundEffect.PREVIEW to R.raw.sfx_preview,
            SoundEffect.PAUSE to R.raw.sfx_pause,
            SoundEffect.ZOOM to R.raw.sfx_zoom,
            SoundEffect.DROP to R.raw.sfx_drop,
        )

        val EFFECT_VOLUMES: Map<SoundEffect, Float> = mapOf(
            SoundEffect.BUTTON to 0.7f,
            SoundEffect.PICKUP to 0.8f,
            SoundEffect.SNAP to 0.95f,
            SoundEffect.JOIN to 0.85f,
            SoundEffect.SHUFFLE to 0.9f,
            SoundEffect.WRONG to 0.8f,
            SoundEffect.HINT to 0.9f,
            SoundEffect.COIN to 0.95f,
            SoundEffect.STAR to 0.9f,
            SoundEffect.UNLOCK to 1.0f,
            SoundEffect.WIN to 1.0f,
            SoundEffect.STREAK to 0.95f,
            SoundEffect.MAGNET to 0.9f,
            SoundEffect.DAILY_UNLOCK to 0.9f,
            SoundEffect.MONTH_COMPLETE to 1.0f,
            SoundEffect.COLLECTION_COMPLETE to 1.0f,
            SoundEffect.LEVEL_UP to 0.95f,
            SoundEffect.PREVIEW to 0.7f,
            SoundEffect.PAUSE to 0.7f,
            SoundEffect.ZOOM to 0.65f,
            SoundEffect.DROP to 0.75f,
        )

        // Higher priority survives when all 6 streams are busy: celebration
        // and snap sounds outrank routine button/pickup taps.
        val EFFECT_PRIORITIES: Map<SoundEffect, Int> = mapOf(
            SoundEffect.BUTTON to 1,
            SoundEffect.PICKUP to 2,
            SoundEffect.SNAP to 4,
            SoundEffect.JOIN to 3,
            SoundEffect.SHUFFLE to 3,
            SoundEffect.WRONG to 3,
            SoundEffect.HINT to 4,
            SoundEffect.COIN to 5,
            SoundEffect.STAR to 5,
            SoundEffect.UNLOCK to 6,
            SoundEffect.WIN to 6,
            SoundEffect.STREAK to 6,
            SoundEffect.MAGNET to 5,
            SoundEffect.DAILY_UNLOCK to 5,
            SoundEffect.MONTH_COMPLETE to 6,
            SoundEffect.COLLECTION_COMPLETE to 6,
            SoundEffect.LEVEL_UP to 6,
            SoundEffect.PREVIEW to 2,
            SoundEffect.PAUSE to 2,
            SoundEffect.ZOOM to 2,
            SoundEffect.DROP to 3,
        )
    }
}
