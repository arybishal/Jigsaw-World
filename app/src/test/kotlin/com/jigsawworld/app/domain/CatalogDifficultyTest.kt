package com.jigsawworld.app.domain

import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards Bishal's standing rules over the shipped catalog/assets:
 * difficulty keeps rising through the 100 levels, and no puzzle image is
 * repeated in another puzzle (covers included).
 */
class CatalogDifficultyTest {

    private fun assetsDir(): File {
        val candidates = listOf(
            File("src/main/assets"),
            File("app/src/main/assets"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("assets dir not found from ${File(".").absolutePath}")
    }

    private fun catalogText(): String = File(assetsDir(), "catalog.json").readText()

    private fun ints(text: String, key: String): List<Int> =
        Regex("\"$key\"\\s*:\\s*(\\d+)").findAll(text).map { it.groupValues[1].toInt() }.toList()

    private fun strings(text: String, key: String): List<String> =
        Regex("\"$key\"\\s*:\\s*\"([^\"]+)\"").findAll(text).map { it.groupValues[1] }.toList()

    @Test
    fun `level plan tiers arrangement and rewards`() {
        // LEVEL-PLAN.md: Starter ramp, then Easy 64, Medium 100,
        // Hard 144, Ultra Hard 225, BOSS 400.
        val text = catalogText()
        val counts = ints(text, "pieceCount")
        val rows = ints(text, "rows")
        val columns = ints(text, "columns")
        assertEquals(100, counts.size)
        assertEquals(
            listOf(9, 12, 16, 20, 25, 30, 36, 42, 49, 56),
            counts.subList(0, 10),
        )
        assertTrue(counts.subList(10, 30).all { it == 64 })
        assertTrue(counts.subList(30, 55).all { it == 100 })
        assertTrue(counts.subList(55, 75).all { it == 144 })
        assertTrue(counts.subList(75, 90).all { it == 225 })
        assertTrue(counts.subList(90, 100).all { it == 400 })
        // Monotonic overall and inside every collection.
        assertTrue(counts.zipWithNext().all { (a, b) -> b >= a })
        for (collection in 0 until 10) {
            val slice = counts.subList(collection * 10, collection * 10 + 10)
            assertTrue(slice.zipWithNext().all { (a, b) -> b >= a })
        }
        for (i in counts.indices) assertEquals(counts[i], rows[i] * columns[i])
        // Tier grids are square from Easy up.
        for (i in 10 until 100) assertEquals(rows[i], columns[i])
        // Starter grids are square/near-square portrait (v1.1.6) so
        // the board is a tall square, never a landscape strip.
        for (i in 0 until 10) assertTrue(rows[i] >= columns[i])
        assertEquals(400, counts.last())
    }

    @Test
    fun `no puzzle image is repeated anywhere`() {
        val text = catalogText()
        val covers = strings(text, "cover")
        val images = strings(text, "image")
        assertEquals(10, covers.size)
        assertEquals(100, images.size)
        val seen = HashMap<String, String>()
        for (path in covers + images) {
            val file = File(assetsDir(), path)
            assertTrue("missing asset $path", file.isFile)
            val hash = MessageDigest.getInstance("SHA-256")
                .digest(file.readBytes())
                .joinToString("") { "%02x".format(it) }
            val previous = seen.put(hash, path)
            assertTrue("image repeated: $path duplicates $previous", previous == null)
        }
        assertEquals(110, seen.size)
    }

    @Test
    fun `difficulty tiers and rewards by piece count`() {
        assertEquals("Starter", Difficulty.label(12))
        assertEquals(10, Difficulty.rewardCoins(60))
        assertEquals("Easy", Difficulty.label(64))
        assertEquals(15, Difficulty.rewardCoins(64))
        assertEquals(15, Difficulty.rewardCoins(99))
        assertEquals("Medium", Difficulty.label(100))
        assertEquals(20, Difficulty.rewardCoins(100))
        assertEquals(20, Difficulty.rewardCoins(143))
        assertEquals("Hard", Difficulty.label(144))
        assertEquals(40, Difficulty.rewardCoins(144))
        assertEquals("Ultra Hard", Difficulty.label(225))
        assertEquals(100, Difficulty.rewardCoins(225))
        assertEquals(100, Difficulty.rewardCoins(256))
        assertEquals("BOSS", Difficulty.label(400))
        assertEquals(500, Difficulty.rewardCoins(400))
        // Rewards never decrease as pieces rise.
        val rewards = (0..450 step 10).map { Difficulty.rewardCoins(it) }
        assertTrue(rewards.zipWithNext().all { (a, b) -> b >= a })
    }
}
