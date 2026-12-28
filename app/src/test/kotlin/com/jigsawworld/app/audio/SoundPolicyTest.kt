package com.jigsawworld.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundPolicyTest {

    @Test
    fun `gameplay routes use gameplay music`() {
        assertEquals(MusicTrack.GAMEPLAY, SoundPolicy.trackForRoute("gameplay/{levelId}"))
        assertEquals(MusicTrack.GAMEPLAY, SoundPolicy.trackForRoute("custom_play/{customPuzzleId}"))
        assertEquals(MusicTrack.DAILY, SoundPolicy.trackForRoute("daily_play"))
        assertEquals(MusicTrack.DAILY, SoundPolicy.trackForRoute("daily_play/{levelId}"))
        assertEquals(MusicTrack.DAILY, SoundPolicy.trackForRoute("daily"))
    }

    @Test
    fun `menu routes use home music including daily menu and settings`() {
        for (route in listOf(
            "home", "collections", "collection/{collectionId}",
            "my_photos", "gallery", "achievements", "settings",
        )) {
            assertEquals(route, MusicTrack.HOME, SoundPolicy.trackForRoute(route))
        }
        assertEquals(MusicTrack.HOME, SoundPolicy.trackForRoute(null))
        assertEquals(MusicTrack.HOME, SoundPolicy.trackForRoute("something_unknown"))
    }

    @Test
    fun `ambience maps collections and streak milestones`() {
        assertEquals(AmbienceTrack.NATURE, SoundPolicy.ambienceForCollection("nature"))
        assertEquals(AmbienceTrack.OCEAN, SoundPolicy.ambienceForCollection("ocean"))
        assertEquals(AmbienceTrack.CITY, SoundPolicy.ambienceForCollection("cities"))
        assertEquals(AmbienceTrack.MOUNTAIN, SoundPolicy.ambienceForCollection("mountains"))
        assertEquals(AmbienceTrack.GARDEN, SoundPolicy.ambienceForCollection("flowers"))
        assertEquals(AmbienceTrack.ANIMALS, SoundPolicy.ambienceForCollection("animals"))
        assertEquals(AmbienceTrack.NONE, SoundPolicy.ambienceForCollection("cozy"))
        assertEquals(AmbienceTrack.NONE, SoundPolicy.ambienceForCollection(null))
        for (day in listOf(7, 14, 30)) assertTrue(SoundPolicy.isStreakMilestone(day))
        for (day in listOf(0, 1, 6, 8, 31)) assertFalse(SoundPolicy.isStreakMilestone(day))
    }

    @Test
    fun `throttle blocks repeats inside the gap and allows after`() {
        // First play always allowed.
        assertTrue(SoundPolicy.shouldPlay(SoundEffect.WRONG, null, 1_000L))
        // Wrong: 250ms gap.
        assertFalse(SoundPolicy.shouldPlay(SoundEffect.WRONG, 1_000L, 1_100L))
        assertFalse(SoundPolicy.shouldPlay(SoundEffect.WRONG, 1_000L, 1_249L))
        assertTrue(SoundPolicy.shouldPlay(SoundEffect.WRONG, 1_000L, 1_250L))
        // Snap stays responsive for fast consecutive placements.
        assertTrue(SoundPolicy.shouldPlay(SoundEffect.SNAP, 1_000L, 1_050L))
        assertFalse(SoundPolicy.shouldPlay(SoundEffect.SNAP, 1_000L, 1_049L))
    }

    @Test
    fun `every effect has a positive throttle`() {
        for (effect in SoundEffect.entries) {
            assertTrue(effect.name, SoundPolicy.throttleMillis(effect) > 0L)
        }
    }

    @Test
    fun `completion sequence is win coin then one star per earned star`() {
        val sequence = SoundPolicy.completionSequence(stars = 3, newlyUnlocked = false)
        assertEquals(
            listOf(
                SoundEffect.WIN, SoundEffect.COIN,
                SoundEffect.STAR, SoundEffect.STAR, SoundEffect.STAR,
            ),
            sequence.map { it.effect },
        )
        assertEquals(150L, sequence[0].delayMillis)
        assertEquals(900L, sequence[1].delayMillis)
        // Stars staggered 250ms apart.
        assertEquals(listOf(1_150L, 1_400L, 1_650L), sequence.drop(2).map { it.delayMillis })
    }

    @Test
    fun `completion sequence respects fewer stars and clamps`() {
        val one = SoundPolicy.completionSequence(stars = 1, newlyUnlocked = false)
        assertEquals(1, one.count { it.effect == SoundEffect.STAR })
        val clamped = SoundPolicy.completionSequence(stars = 9, newlyUnlocked = false)
        assertEquals(3, clamped.count { it.effect == SoundEffect.STAR })
        val none = SoundPolicy.completionSequence(stars = 0, newlyUnlocked = false)
        assertEquals(0, none.count { it.effect == SoundEffect.STAR })
    }

    @Test
    fun `unlock plays last and only when something newly opened`() {
        val withUnlock = SoundPolicy.completionSequence(stars = 2, newlyUnlocked = true)
        assertEquals(SoundEffect.UNLOCK, withUnlock.last().effect)
        assertTrue(withUnlock.last().delayMillis > withUnlock[withUnlock.size - 2].delayMillis)
        val without = SoundPolicy.completionSequence(stars = 2, newlyUnlocked = false)
        assertFalse(without.any { it.effect == SoundEffect.UNLOCK })
    }
}
