package com.jigsawworld.app.feature.gameplay

/** Which puzzle the gameplay screen opens. */
sealed interface PuzzleTarget {
    val key: String

    data class Classic(val levelId: String) : PuzzleTarget {
        override val key: String get() = "classic:$levelId"
    }

    data class Custom(val customPuzzleId: String) : PuzzleTarget {
        override val key: String get() = "custom:$customPuzzleId"
    }

    /** Daily challenge for one local date in ISO form (yyyy-MM-dd). */
    data class Daily(val isoDate: String) : PuzzleTarget {
        override val key: String get() = "daily:$isoDate"
    }
}
