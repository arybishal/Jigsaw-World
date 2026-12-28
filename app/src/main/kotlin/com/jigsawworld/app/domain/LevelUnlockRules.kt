package com.jigsawworld.app.domain

import com.jigsawworld.app.data.catalog.Catalog
import com.jigsawworld.app.data.catalog.ClassicLevel
import com.jigsawworld.app.data.catalog.PuzzleCollection

/** Star rating for a completed classic level. Pure rule, no Android dependency. */
object StarRating {
    fun starsFor(elapsedMillis: Long, pieceCount: Int): Int {
        if (elapsedMillis <= 0L || pieceCount <= 0) return 1
        val threeStarLimit = pieceCount * THREE_STAR_SECONDS_PER_PIECE * 1000L
        val twoStarLimit = pieceCount * TWO_STAR_SECONDS_PER_PIECE * 1000L
        return when {
            elapsedMillis <= threeStarLimit -> 3
            elapsedMillis <= twoStarLimit -> 2
            else -> 1
        }
    }

    const val THREE_STAR_SECONDS_PER_PIECE = 8L
    const val TWO_STAR_SECONDS_PER_PIECE = 15L
}

/**
 * Unlock rules from UI_DESIGN.md section 11.2 and 11.3:
 * - The first collection is always open.
 * - A later collection opens when the previous collection has 5 completed levels.
 * - The first level of an open collection is available.
 * - A later level opens when the level before it is completed.
 */
object LevelUnlockRules {
    const val LEVELS_TO_OPEN_NEXT_COLLECTION = 5

    fun isCollectionUnlocked(
        catalog: Catalog,
        collection: PuzzleCollection,
        completedLevelIds: Set<String>,
    ): Boolean {
        val index = catalog.collections.indexOfFirst { it.id == collection.id }
        if (index <= 0) return true
        val previous = catalog.collections[index - 1]
        val completedInPrevious = previous.levels.count { it.id in completedLevelIds }
        return completedInPrevious >= LEVELS_TO_OPEN_NEXT_COLLECTION
    }

    fun isLevelUnlocked(
        catalog: Catalog,
        level: ClassicLevel,
        completedLevelIds: Set<String>,
    ): Boolean {
        val collection = catalog.collection(level.collectionId) ?: return false
        if (!isCollectionUnlocked(catalog, collection, completedLevelIds)) return false
        if (level.indexInCollection == 0) return true
        val previous = collection.levels.getOrNull(level.indexInCollection - 1) ?: return false
        return previous.id in completedLevelIds
    }

    fun completedCount(collection: PuzzleCollection, completedLevelIds: Set<String>): Int =
        collection.levels.count { it.id in completedLevelIds }
}

/**
 * Difficulty tiers and coin rewards (LEVEL-PLAN.md, v1.1.5).
 * Starter ramp below 64 pieces, then Easy 64, Medium 100, Hard 144,
 * Ultra Hard 225, BOSS 400. Reward follows piece count in every mode
 * (Classic, Daily, My Photos); replay completion earns again.
 */
object Difficulty {
    data class Tier(val label: String, val minPieces: Int, val rewardCoins: Int)

    val TIERS = listOf(
        Tier("Starter", 0, 10),
        Tier("Easy", 64, 15),
        Tier("Medium", 100, 20),
        Tier("Hard", 144, 40),
        Tier("Ultra Hard", 225, 100),
        Tier("BOSS", 400, 500),
    )

    fun tier(pieceCount: Int): Tier =
        TIERS.lastOrNull { pieceCount >= it.minPieces } ?: TIERS.first()

    fun label(pieceCount: Int): String = tier(pieceCount).label

    fun rewardCoins(pieceCount: Int): Int = tier(pieceCount).rewardCoins
}
