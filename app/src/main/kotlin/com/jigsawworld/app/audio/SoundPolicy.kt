package com.jigsawworld.app.audio

/**
 * Background music is a single loop (res/raw/bgm_music.ogg, Bishal's
 * Bgm_Music) on every screen — home, collections, gameplay, boss, daily,
 * custom photos, settings. There is no per-route track and the music
 * never switches or restarts when moving between screens.
 */

/** Soft collection ambience loops under the music during gameplay. */
enum class AmbienceTrack { NONE, NATURE, OCEAN, CITY, MOUNTAIN, GARDEN, ANIMALS }

/** Every short sound effect shipped in res/raw (sfx_*). */
enum class SoundEffect {
    BUTTON,
    PICKUP,
    SNAP,
    JOIN,
    SHUFFLE,
    WRONG,
    HINT,
    COIN,
    STAR,
    UNLOCK,
    WIN,
    STREAK,
    MAGNET,
    DAILY_UNLOCK,
    MONTH_COMPLETE,
    COLLECTION_COMPLETE,
    LEVEL_UP,
    PREVIEW,
    PAUSE,
    ZOOM,
    DROP,
}

/** One effect in a timed sequence; [delayMillis] is from the sequence start. */
data class TimedSound(val effect: SoundEffect, val delayMillis: Long)

/**
 * Pure sound decisions (no Android dependency, unit-tested): whether a
 * navigation route is a gameplay screen (ambience scope), how often an
 * effect may repeat, and the order / timing of the puzzle-completion
 * celebration. Music itself is one track everywhere; see above.
 */
object SoundPolicy {

    /**
     * True only on actual puzzle screens (classic gameplay and custom
     * photos), where collection ambience may play under the music.
     * Everywhere else — home, collections, daily menu AND daily play,
     * my photos, gallery, achievements, settings, unknown/null during
     * start-up — ambience stops. (Daily play has no collection ambience,
     * matching the previous behaviour.)
     */
    fun isGameplayRoute(route: String?): Boolean = route != null &&
        (route.startsWith("gameplay/") || route == "gameplay/{levelId}" ||
            route.startsWith("custom_play/") || route == "custom_play/{customPuzzleId}")

    /**
     * Minimum gap between two plays of the same effect. Fast repeatable
     * actions (pickup/snap while dragging quickly) stay responsive; louder
     * or negative sounds (wrong) cannot machine-gun.
     */
    fun throttleMillis(effect: SoundEffect): Long = when (effect) {
        SoundEffect.BUTTON -> 60L
        SoundEffect.PICKUP -> 80L
        SoundEffect.SNAP -> 50L
        SoundEffect.JOIN -> 80L
        SoundEffect.SHUFFLE -> 300L
        SoundEffect.WRONG -> 250L
        SoundEffect.HINT -> 150L
        SoundEffect.COIN -> 150L
        SoundEffect.STAR -> 120L
        SoundEffect.UNLOCK -> 300L
        SoundEffect.WIN -> 500L
        SoundEffect.STREAK -> 500L
        SoundEffect.MAGNET -> 500L
        SoundEffect.DAILY_UNLOCK -> 500L
        SoundEffect.MONTH_COMPLETE -> 800L
        SoundEffect.COLLECTION_COMPLETE -> 800L
        SoundEffect.LEVEL_UP -> 500L
        SoundEffect.PREVIEW -> 120L
        SoundEffect.PAUSE -> 120L
        SoundEffect.ZOOM -> 250L
        SoundEffect.DROP -> 70L
    }

    /** Ambience for a classic collection; other modes/collections none. */
    fun ambienceForCollection(collectionId: String?): AmbienceTrack = when (collectionId) {
        "nature" -> AmbienceTrack.NATURE
        "ocean" -> AmbienceTrack.OCEAN
        "cities" -> AmbienceTrack.CITY
        "mountains" -> AmbienceTrack.MOUNTAIN
        "flowers" -> AmbienceTrack.GARDEN
        "animals" -> AmbienceTrack.ANIMALS
        else -> AmbienceTrack.NONE
    }

    /** Daily streak milestone days that get the streak celebration. */
    fun isStreakMilestone(streakDays: Int): Boolean = streakDays in setOf(7, 14, 30)

    /** True when [effect] may play at [nowMillis] given its last play time. */
    fun shouldPlay(effect: SoundEffect, lastPlayedMillis: Long?, nowMillis: Long): Boolean {
        if (lastPlayedMillis == null) return true
        return nowMillis - lastPlayedMillis >= throttleMillis(effect)
    }

    /**
     * Completion celebration, timed from the final snap (which the caller
     * plays immediately): win jingle, then coins, then one star chime per
     * earned star (staggered, matching the star pop-in animation), then an
     * unlock fanfare only when something new actually opened.
     */
    fun completionSequence(stars: Int, newlyUnlocked: Boolean): List<TimedSound> {
        val earned = stars.coerceIn(0, 3)
        val sequence = mutableListOf(
            TimedSound(SoundEffect.WIN, 150L),
            TimedSound(SoundEffect.COIN, 900L),
        )
        repeat(earned) { index ->
            sequence += TimedSound(SoundEffect.STAR, 1_150L + index * 250L)
        }
        if (newlyUnlocked) {
            val afterStars = if (earned == 0) 1_400L else 1_150L + (earned - 1) * 250L + 450L
            sequence += TimedSound(SoundEffect.UNLOCK, afterStars)
        }
        return sequence
    }
}
