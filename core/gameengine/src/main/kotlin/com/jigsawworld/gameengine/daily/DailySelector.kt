package com.jigsawworld.gameengine.daily

import java.util.Locale

/**
 * Daily challenge selection. The same local date and catalog version always
 * resolve to the same puzzle, with no network. `epochDay` is the local date as
 * days since 1970-01-01, so callers must use the user's local calendar.
 */
object DailySelector {

    fun selectPoolIndex(poolSize: Int, epochDay: Long): Int {
        require(poolSize > 0) { "pool size must be positive" }
        val wrapped = Math.floorMod(epochDay, poolSize.toLong())
        return wrapped.toInt()
    }

    /** Stable key for one challenge. A completion is written at most once per key. */
    fun challengeKey(isoLocalDate: String, catalogVersion: Int): String {
        require(isoLocalDate.isNotBlank()) { "date must not be blank" }
        require(!isoLocalDate.contains(':')) { "date must not contain ':'" }
        require(catalogVersion > 0) { "catalog version must be positive" }
        return String.format(Locale.ROOT, "v%d:%s", catalogVersion, isoLocalDate)
    }
}
