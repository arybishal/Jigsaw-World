package com.jigsawworld.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class StarRatingTest {

    @Test
    fun fastFinishGetsThreeStars() {
        assertEquals(3, StarRating.starsFor(elapsedMillis = 100_000L, pieceCount = 24))
    }

    @Test
    fun boundaryTimesFollowTheLimits() {
        // 24 pieces: 3 stars up to 192s, 2 stars up to 360s.
        assertEquals(3, StarRating.starsFor(elapsedMillis = 192_000L, pieceCount = 24))
        assertEquals(2, StarRating.starsFor(elapsedMillis = 192_001L, pieceCount = 24))
        assertEquals(2, StarRating.starsFor(elapsedMillis = 360_000L, pieceCount = 24))
        assertEquals(1, StarRating.starsFor(elapsedMillis = 360_001L, pieceCount = 24))
    }

    @Test
    fun largerPuzzlesAllowMoreTime() {
        assertEquals(3, StarRating.starsFor(elapsedMillis = 500_000L, pieceCount = 100))
    }

    @Test
    fun invalidInputDoesNotCrash() {
        assertEquals(1, StarRating.starsFor(elapsedMillis = 0L, pieceCount = 24))
        assertEquals(1, StarRating.starsFor(elapsedMillis = 10_000L, pieceCount = 0))
    }
}
