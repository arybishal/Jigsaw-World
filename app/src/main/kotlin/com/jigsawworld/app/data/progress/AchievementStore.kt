package com.jigsawworld.app.data.progress

import com.jigsawworld.app.domain.AchievementId
import java.io.File

/**
 * Stored achievement unlocks. Each id is written once, with the time it was
 * first seen unlocked, so a restart never unlocks it again.
 */
class AchievementStore(private val directory: File) {

    private val file = File(directory, ACHIEVEMENTS_FILE)

    fun unlockedAt(): Map<AchievementId, Long> {
        if (!file.isFile) return emptyMap()
        val raw = runCatching { file.readText() }.getOrNull() ?: return emptyMap()
        val result = LinkedHashMap<AchievementId, Long>()
        for (line in raw.lineSequence()) {
            val parts = line.split('|')
            if (parts.size != 2) continue
            val id = AchievementId.entries.firstOrNull { it.name == parts[0] } ?: continue
            val at = parts[1].toLongOrNull() ?: continue
            result[id] = result[id]?.coerceAtMost(at) ?: at
        }
        return result
    }

    /** Adds the ids that are not stored yet. Returns the stored map after the write. */
    fun recordUnlocked(ids: List<AchievementId>, atEpochMillis: Long): Map<AchievementId, Long> {
        val current = unlockedAt().toMutableMap()
        var changed = false
        for (id in ids) {
            if (id !in current) {
                current[id] = atEpochMillis
                changed = true
            }
        }
        if (changed) write(current)
        return current
    }

    private fun write(unlocks: Map<AchievementId, Long>) {
        val text = buildString {
            appendLine("version=1")
            for ((id, at) in unlocks.entries.sortedBy { it.key.name }) {
                appendLine("${id.name}|$at")
            }
        }
        if (!directory.exists()) directory.mkdirs()
        val temp = File(directory, file.name + ".tmp")
        temp.writeText(text)
        if (!temp.renameTo(file)) {
            file.delete()
            if (!temp.renameTo(file)) {
                temp.delete()
                throw IllegalStateException("could not write ${file.name}")
            }
        }
    }

    companion object {
        const val ACHIEVEMENTS_FILE = "achievements.txt"
    }
}
