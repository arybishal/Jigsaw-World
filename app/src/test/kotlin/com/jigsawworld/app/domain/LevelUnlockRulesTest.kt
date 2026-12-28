package com.jigsawworld.app.domain

import com.jigsawworld.app.data.catalog.Catalog
import com.jigsawworld.app.data.catalog.ClassicLevel
import com.jigsawworld.app.data.catalog.LevelLicense
import com.jigsawworld.app.data.catalog.PuzzleCollection
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelUnlockRulesTest {

    private fun level(collectionId: String, index: Int): ClassicLevel = ClassicLevel(
        id = "$collectionId-0$index",
        number = index,
        title = "Level $index",
        imagePath = "classic/$collectionId/0$index.jpg",
        pieceCount = 12,
        rows = 3,
        columns = 4,
        license = LevelLicense("t", "c", "CC0", "https://example.org"),
        collectionId = collectionId,
        collectionTitle = collectionId,
        indexInCollection = index - 1,
    )

    private fun catalog(): Catalog {
        val collections = listOf("a", "b", "c").mapIndexed { collectionIndex, id ->
            PuzzleCollection(
                id = id,
                title = id,
                description = "",
                coverPath = "classic/$id/cover.jpg",
                sortOrder = collectionIndex,
                levels = (1..10).map { level(id, it) },
            )
        }
        return Catalog(version = 1, collections = collections)
    }

    @Test
    fun firstCollectionIsUnlocked() {
        val catalog = catalog()
        assertTrue(LevelUnlockRules.isCollectionUnlocked(catalog, catalog.collections[0], emptySet()))
    }

    @Test
    fun laterCollectionNeedsFiveCompletionsInThePreviousOne() {
        val catalog = catalog()
        val first = catalog.collections[0]
        val fourDone = first.levels.take(4).map { it.id }.toSet()
        val fiveDone = first.levels.take(5).map { it.id }.toSet()

        assertFalse(LevelUnlockRules.isCollectionUnlocked(catalog, catalog.collections[1], fourDone))
        assertTrue(LevelUnlockRules.isCollectionUnlocked(catalog, catalog.collections[1], fiveDone))
        // A locked collection keeps the next one locked too.
        assertFalse(LevelUnlockRules.isCollectionUnlocked(catalog, catalog.collections[2], fiveDone))
    }

    @Test
    fun firstLevelIsOpenAndLaterLevelsNeedThePreviousOne() {
        val catalog = catalog()
        val levels = catalog.collections[0].levels
        assertTrue(LevelUnlockRules.isLevelUnlocked(catalog, levels[0], emptySet()))
        assertFalse(LevelUnlockRules.isLevelUnlocked(catalog, levels[1], emptySet()))
        assertTrue(LevelUnlockRules.isLevelUnlocked(catalog, levels[1], setOf(levels[0].id)))
        assertFalse(LevelUnlockRules.isLevelUnlocked(catalog, levels[5], emptySet()))
    }

    @Test
    fun lockedCollectionLevelsStayLocked() {
        val catalog = catalog()
        val second = catalog.collections[1].levels
        assertFalse(LevelUnlockRules.isLevelUnlocked(catalog, second[0], emptySet()))
    }
}
