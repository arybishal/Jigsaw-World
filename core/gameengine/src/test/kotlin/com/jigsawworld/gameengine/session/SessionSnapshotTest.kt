package com.jigsawworld.gameengine.session

import com.jigsawworld.gameengine.geometry.Vec2
import com.jigsawworld.gameengine.grid.Grid
import com.jigsawworld.gameengine.model.PuzzleConfig
import com.jigsawworld.gameengine.model.PuzzleSourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionSnapshotTest {

    private fun sampleProgress(): PuzzleProgress {
        val config = PuzzleConfig(
            puzzleId = "classic-007",
            sourceType = PuzzleSourceType.CLASSIC,
            imageRef = "assets/levels/nature_07.webp",
            grid = Grid(rows = 3, columns = 4),
            seed = -918273645L,
        )
        var progress = PuzzleProgress.start(config)
        progress = (progress.tryPlace(0, Vec2(0.0, 0.0)) as PlacementOutcome.Accepted).progress
        progress = (progress.tryPlace(5, Vec2(1.0, 1.0)) as PlacementOutcome.Accepted).progress
        return progress.withElapsed(65_432L).withHintUsed().withStatus(SessionStatus.PAUSED)
    }

    @Test
    fun `snapshot round trips`() {
        val original = SessionSnapshot.from(sampleProgress())
        val decoded = SessionSnapshot.decode(original.encode())
        assertTrue("decode failed: $decoded", decoded is SnapshotDecodeResult.Success)
        val snapshot = (decoded as SnapshotDecodeResult.Success).snapshot
        assertEquals(original, snapshot)
        assertEquals(sampleProgress(), snapshot.toProgress())
    }

    @Test
    fun `free positions round trip in draw order`() {
        var progress = sampleProgress().withStatus(SessionStatus.ACTIVE) // pieces 0 and 5 locked, 3x4 grid
        progress = (progress.tryPlace(1, Vec2(2.25, 0.5)) as PlacementOutcome.FreePlaced).progress
        progress = (progress.tryPlace(2, Vec2(0.0, 2.0)) as PlacementOutcome.FreePlaced).progress
        progress = (progress.tryPlace(1, Vec2(3.0, 1.75)) as PlacementOutcome.FreePlaced).progress
        val original = SessionSnapshot.from(progress)
        val decoded = SessionSnapshot.decode(original.encode())
        assertTrue("decode failed: $decoded", decoded is SnapshotDecodeResult.Success)
        val snapshot = (decoded as SnapshotDecodeResult.Success).snapshot
        assertEquals(original, snapshot)
        assertEquals(listOf(2, 1), snapshot.freePositions.keys.toList())
        assertEquals(Vec2(3.0, 1.75), snapshot.freePositions[1])
        assertEquals(progress, snapshot.toProgress())
    }

    @Test
    fun `snapshot saved before free placement still restores`() {
        val encoded = SessionSnapshot.from(sampleProgress()).encode()
        val oldFormat = encoded.lines().filterNot { it.startsWith("free=") }.joinToString("\n")
        val decoded = SessionSnapshot.decode(oldFormat)
        assertTrue("decode failed: $decoded", decoded is SnapshotDecodeResult.Success)
        val snapshot = (decoded as SnapshotDecodeResult.Success).snapshot
        assertTrue(snapshot.freePositions.isEmpty())
        assertEquals(setOf(0, 5), snapshot.placedPieceIds)
    }

    @Test
    fun `encoded snapshot is single-document text with no carriage returns`() {
        val encoded = SessionSnapshot.from(sampleProgress()).encode()
        assertTrue(!encoded.contains('\r'))
        assertTrue(encoded.contains("version=1"))
        assertTrue(encoded.contains("placed=0,5"))
    }

    @Test
    fun `malformed snapshots are rejected, not crashed on`() {
        val encoded = SessionSnapshot.from(sampleProgress()).encode()

        assertTrue(SessionSnapshot.decode("") is SnapshotDecodeResult.Failure)
        assertTrue(SessionSnapshot.decode("garbage") is SnapshotDecodeResult.Failure)
        assertTrue(
            SessionSnapshot.decode(encoded.replace("version=1", "version=99")) is SnapshotDecodeResult.Failure,
        )
        assertTrue(
            SessionSnapshot.decode(encoded.replace("rows=3", "rows=abc")) is SnapshotDecodeResult.Failure,
        )
        assertTrue(
            SessionSnapshot.decode(encoded.replace("status=PAUSED", "status=WHATEVER")) is SnapshotDecodeResult.Failure,
        )
        assertTrue(
            SessionSnapshot.decode(encoded.lines().filterNot { it.startsWith("seed=") }.joinToString("\n"))
                is SnapshotDecodeResult.Failure,
        )
        assertTrue(
            SessionSnapshot.decode(encoded.replace("trayOrder=", "wrongOrder="))
                is SnapshotDecodeResult.Failure,
        )
        assertTrue(
            SessionSnapshot.decode(encoded.replace("placed=0,5", "placed=0,0"))
                is SnapshotDecodeResult.Failure,
        )
        assertTrue(
            SessionSnapshot.decode(encoded.replace("placed=0,5", "placed=99"))
                is SnapshotDecodeResult.Failure,
        )
    }

    @Test
    fun `constructor rejects a placed piece outside the grid`() {
        val original = SessionSnapshot.from(sampleProgress())
        var threw = false
        try {
            original.copy(placedPieceIds = setOf(99))
        } catch (error: IllegalArgumentException) {
            threw = true
        }
        assertTrue("expected IllegalArgumentException", threw)
    }
}
