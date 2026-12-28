package com.jigsawworld.app.data.progress

import java.io.File

/**
 * Local coin balance. Completing any puzzle earns [COMPLETION_REWARD] coins;
 * using a hint costs [HINT_COST], Magnet costs [MAGNET_COST]. Balance starts at 0, never goes negative,
 * persists in one small file in app-private storage (atomic write, same
 * pattern as ProgressStore). All calls do file IO: use a background dispatcher.
 */
class CoinStore(private val directory: File) {

    private val file = File(directory, COINS_FILE)

    @Synchronized
    fun balance(): Int {
        if (!file.isFile) return 0
        val raw = runCatching { file.readText().trim() }.getOrNull() ?: return 0
        return raw.toIntOrNull()?.coerceAtLeast(0) ?: 0
    }

    /** Awards the completion reward once; returns the new balance. */
    @Synchronized
    fun awardCompletion(): Int = awardCoins(COMPLETION_REWARD)

    /** Awards [amount] coins (e.g. the 1000 monthly-daily reward). */
    @Synchronized
    fun awardCoins(amount: Int): Int {
        require(amount > 0) { "amount must be positive" }
        return write(balance() + amount)
    }

    /**
     * Spends [amount] if affordable. Returns the new balance, or null when
     * the balance is too low (nothing deducted, never negative).
     */
    @Synchronized
    fun spend(amount: Int): Int? {
        require(amount > 0) { "amount must be positive" }
        val current = balance()
        if (current < amount) return null
        return write(current - amount)
    }

    private fun write(value: Int): Int {
        val safe = value.coerceAtLeast(0)
        directory.mkdirs()
        val temp = File(directory, "$COINS_FILE.tmp")
        temp.writeText(safe.toString())
        if (!temp.renameTo(file)) {
            file.writeText(safe.toString())
            temp.delete()
        }
        return safe
    }

    companion object {
        const val COMPLETION_REWARD = 10
        const val HINT_COST = 50
        const val MAGNET_COST = 200
        private const val COINS_FILE = "coins.txt"
    }
}
