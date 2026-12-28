package com.jigsawworld.app.data.progress

import java.io.File

/**
 * Records which months already paid the all-daily-challenges-complete
 * reward (one line per month key `yyyy-MM`), so the 1000 coins can never
 * be awarded twice for the same month — not on re-entry, restart, or
 * replay. Atomic write, same pattern as the other stores.
 */
class MonthlyRewardStore(private val directory: File) {

    private val file = File(directory, REWARD_FILE)

    @Synchronized
    fun claimedMonths(): Set<String> {
        if (!file.isFile) return emptySet()
        val raw = runCatching { file.readText() }.getOrNull() ?: return emptySet()
        return raw.lineSequence()
            .map { it.substringBefore('|').trim() }
            .filter { MONTH_KEY.matches(it) }
            .toSet()
    }

    fun isClaimed(monthKey: String): Boolean = monthKey in claimedMonths()

    /**
     * Claims [monthKey] for the reward. Returns true only for the first
     * claim; every later claim for the same month returns false.
     */
    @Synchronized
    fun claim(monthKey: String, atEpochMillis: Long): Boolean {
        require(MONTH_KEY.matches(monthKey)) { "bad month key: $monthKey" }
        val current = claimedMonths()
        if (monthKey in current) return false
        directory.mkdirs()
        val text = buildString {
            appendLine("version=1")
            for (key in (current + monthKey).sorted()) {
                appendLine(if (key == monthKey) "$key|$atEpochMillis" else key)
            }
        }
        val temp = File(directory, "$REWARD_FILE.tmp")
        temp.writeText(text)
        if (!temp.renameTo(file)) {
            file.writeText(text)
            temp.delete()
        }
        return true
    }

    companion object {
        private const val REWARD_FILE = "monthly_reward.txt"
        private val MONTH_KEY = Regex("""\d{4}-\d{2}""")
    }
}
