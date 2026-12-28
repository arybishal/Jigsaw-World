package com.jigsawworld.app.domain

import com.jigsawworld.app.data.progress.CompletionRecord
import com.jigsawworld.app.data.progress.CompletionSource

/** Local achievement definitions. Rules are pure; storage lives in AchievementStore. */
enum class AchievementId {
    FIRST_FINISH,
    PUZZLE_EXPLORER,
    CENTURY,
    PHOTO_CREATOR,
    DAILY_FIRST,
    DAILY_STREAK_3,
    PIECE_MASTER,
    STAR_COLLECTOR,
}

data class AchievementSpec(val id: AchievementId, val target: Long)

data class AchievementState(
    val spec: AchievementSpec,
    val progress: Long,
    val unlockedAtEpochMillis: Long?,
) {
    val isUnlocked: Boolean get() = progress >= spec.target
    val displayProgress: Long get() = progress.coerceIn(0L, spec.target)
}

data class AchievementStats(
    val totalCompletions: Long,
    val customCompletions: Long,
    val dailyCompletions: Long,
    val largestPieceCount: Int,
    val totalStars: Long,
    val dailyStreak: Int,
)

object Achievements {

    val specs: List<AchievementSpec> = listOf(
        AchievementSpec(AchievementId.FIRST_FINISH, 1),
        AchievementSpec(AchievementId.PUZZLE_EXPLORER, 10),
        AchievementSpec(AchievementId.CENTURY, 100),
        AchievementSpec(AchievementId.PHOTO_CREATOR, 1),
        AchievementSpec(AchievementId.DAILY_FIRST, 1),
        AchievementSpec(AchievementId.DAILY_STREAK_3, 3),
        AchievementSpec(AchievementId.PIECE_MASTER, 1),
        AchievementSpec(AchievementId.STAR_COLLECTOR, 50),
    )

    /** Completion of a puzzle with at least this many pieces counts for Piece Master. */
    const val PIECE_MASTER_COUNT = 144

    fun statsFor(completions: List<CompletionRecord>, dailyStreak: Int): AchievementStats =
        AchievementStats(
            totalCompletions = completions.size.toLong(),
            customCompletions = completions.count { it.source == CompletionSource.CUSTOM }.toLong(),
            dailyCompletions = completions.count { it.source == CompletionSource.DAILY }.toLong(),
            largestPieceCount = completions.maxOfOrNull { it.pieceCount } ?: 0,
            totalStars = completions.sumOf { it.stars.toLong() },
            dailyStreak = dailyStreak,
        )

    fun progressFor(id: AchievementId, stats: AchievementStats): Long = when (id) {
        AchievementId.FIRST_FINISH -> stats.totalCompletions
        AchievementId.PUZZLE_EXPLORER -> stats.totalCompletions
        AchievementId.CENTURY -> stats.totalCompletions
        AchievementId.PHOTO_CREATOR -> stats.customCompletions
        AchievementId.DAILY_FIRST -> stats.dailyCompletions
        AchievementId.DAILY_STREAK_3 -> stats.dailyStreak.toLong()
        AchievementId.PIECE_MASTER ->
            if (stats.largestPieceCount >= PIECE_MASTER_COUNT) 1L else 0L
        AchievementId.STAR_COLLECTOR -> stats.totalStars
    }

    fun evaluate(
        stats: AchievementStats,
        unlockedAt: Map<AchievementId, Long>,
    ): List<AchievementState> = specs.map { spec ->
        AchievementState(
            spec = spec,
            progress = progressFor(spec.id, stats),
            unlockedAtEpochMillis = unlockedAt[spec.id],
        )
    }

    /** Ids that meet their target but are not stored as unlocked yet. */
    fun newlyUnlocked(stats: AchievementStats, unlocked: Set<AchievementId>): List<AchievementId> =
        specs.filter { spec ->
            spec.id !in unlocked && progressFor(spec.id, stats) >= spec.target
        }.map { it.id }
}
