package com.jigsawworld.app.data.progress

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CompletionStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun record(
        id: String = "classic:nature-01:1000",
        source: CompletionSource = CompletionSource.CLASSIC,
        title: String = "Sunrise",
        at: Long = 1_000L,
    ) = CompletionRecord(
        completionId = id,
        source = source,
        sourceId = "nature-01",
        title = title,
        imageRef = "classic/nature/01.jpg",
        assetImage = source != CompletionSource.CUSTOM,
        pieceCount = 36,
        elapsedMillis = 240_000L,
        stars = 3,
        completedAtEpochMillis = at,
    )

    @Test
    fun completionIsSavedOnceAndReloads() {
        val directory = folder.newFolder()
        val store = CompletionStore(directory)
        assertTrue(store.add(record()))
        assertFalse(store.add(record()))

        val reloaded = CompletionStore(directory).list()
        assertEquals(1, reloaded.size)
        assertEquals("Sunrise", reloaded.first().title)
        assertEquals(CompletionSource.CLASSIC, reloaded.first().source)
        assertTrue(reloaded.first().assetImage)
        assertEquals(3, reloaded.first().stars)
    }

    @Test
    fun galleryKeepsNewestFirstAndAllSources() {
        val store = CompletionStore(folder.newFolder())
        store.add(record(id = "a", at = 100L))
        store.add(record(id = "b", source = CompletionSource.CUSTOM, at = 300L))
        store.add(record(id = "c", source = CompletionSource.DAILY, at = 200L))

        val all = store.list()
        assertEquals(listOf("b", "c", "a"), all.map { it.completionId })
        assertEquals(3, all.size)
    }

    @Test
    fun titleWithSeparatorDoesNotBreakTheLine() {
        val store = CompletionStore(folder.newFolder())
        store.add(record(title = "A | B"))
        assertEquals("A   B", store.list().first().title)
        assertEquals(1, store.list().size)
    }

    @Test
    fun missingFileGivesEmptyList() {
        assertTrue(CompletionStore(folder.newFolder()).list().isEmpty())
    }

    @Test
    fun dailyStoreKeepsOneResultPerChallengeKey() {
        val store = DailyStore(folder.newFolder())
        val first = DailyCompletion("v1:2026-12-28", "2026-12-28", "nature-05", 60_000L, 3, 1_000L)
        store.record(first)
        val second = store.record(first.copy(elapsedMillis = 10_000L, completedAtEpochMillis = 2_000L))
        assertEquals(60_000L, second.elapsedMillis)
        assertEquals(1, store.list().size)
        assertEquals(first, store.find("v1:2026-12-28"))
        assertNull(store.find("v1:2026-12-29"))
    }
}
