package com.jigsawworld.app.data.catalog

import com.jigsawworld.gameengine.model.PuzzleConfig
import com.jigsawworld.gameengine.model.PuzzleSourceType

/** License record for one classic level image. Required by RULES.md asset rules. */
data class LevelLicense(
    val title: String,
    val creator: String,
    val license: String,
    val source: String,
)

data class ClassicLevel(
    val id: String,
    val number: Int,
    val title: String,
    val imagePath: String,
    val pieceCount: Int,
    val rows: Int,
    val columns: Int,
    val license: LevelLicense,
    val collectionId: String,
    val collectionTitle: String,
    val indexInCollection: Int,
) {
    /** Stable puzzle identity and seed. Same level always gives the same puzzle. */
    fun toConfig(): PuzzleConfig = PuzzleConfig(
        puzzleId = id,
        sourceType = PuzzleSourceType.CLASSIC,
        imageRef = imagePath,
        grid = com.jigsawworld.gameengine.grid.Grid(rows = rows, columns = columns),
        seed = seedFor(id),
    )

    companion object {
        /** FNV-1a 64-bit hash. Stable across devices, app versions and JVM versions. */
        fun seedFor(levelId: String): Long {
            var hash = -0x340d631b7bdddcdbL // 0xcbf29ce484222325
            for (byte in levelId.encodeToByteArray()) {
                hash = hash xor (byte.toLong() and 0xff)
                hash *= 0x100000001b3L
            }
            return hash
        }
    }
}

data class PuzzleCollection(
    val id: String,
    val title: String,
    val description: String,
    val coverPath: String,
    val sortOrder: Int,
    val levels: List<ClassicLevel>,
)

data class Catalog(
    val version: Int,
    val collections: List<PuzzleCollection>,
) {
    val levels: List<ClassicLevel> by lazy { collections.flatMap { it.levels } }

    private val levelsById: Map<String, ClassicLevel> by lazy { levels.associateBy { it.id } }

    fun level(levelId: String): ClassicLevel? = levelsById[levelId]

    fun collection(collectionId: String): PuzzleCollection? = collections.firstOrNull { it.id == collectionId }

    /** Next level in catalog order, or null when this is the last level. */
    fun nextLevel(levelId: String): ClassicLevel? {
        val index = levels.indexOfFirst { it.id == levelId }
        if (index < 0) return null
        return levels.getOrNull(index + 1)
    }
}
