package com.jigsawworld.app.data.progress

import com.jigsawworld.gameengine.session.SessionSnapshot
import com.jigsawworld.gameengine.session.SnapshotDecodeResult
import java.io.File

/** Committed result of one classic level. */
data class LevelProgress(
    val levelId: String,
    val bestElapsedMillis: Long,
    val stars: Int,
    val completedAtEpochMillis: Long,
    val attempts: Int,
)

/**
 * Local progress store for Phase 3.
 *
 * Room is the documented target (DATABASE.md), but the KSP compiler plugin has
 * no build for Kotlin 2.4.21 yet, so Room cannot be compiled in this toolchain.
 * This store keeps the same data in two small text files in app-private storage:
 *  - `active_session.txt` - one engine `SessionSnapshot` (versioned format).
 *  - `level_progress.txt` - one line per completed level.
 * Writes are atomic (temp file + rename). All calls do file IO, so callers must
 * use a background dispatcher.
 */
class ProgressStore(private val directory: File) {

    private val sessionFile = File(directory, SESSION_FILE)
    private val levelsFile = File(directory, LEVELS_FILE)

    fun saveSession(snapshot: SessionSnapshot) {
        writeAtomically(sessionFile, snapshot.encode())
    }

    /** Returns the saved session, or null when there is none or the data is invalid. */
    fun loadSession(): SessionSnapshot? {
        if (!sessionFile.isFile) return null
        val raw = runCatching { sessionFile.readText() }.getOrNull() ?: return null
        return when (val result = SessionSnapshot.decode(raw)) {
            is SnapshotDecodeResult.Success -> result.snapshot
            is SnapshotDecodeResult.Failure -> null
        }
    }

    fun clearSession() {
        if (sessionFile.exists()) sessionFile.delete()
    }

    fun loadLevelProgress(): Map<String, LevelProgress> {
        if (!levelsFile.isFile) return emptyMap()
        val raw = runCatching { levelsFile.readText() }.getOrNull() ?: return emptyMap()
        val result = LinkedHashMap<String, LevelProgress>()
        for (line in raw.lineSequence()) {
            val progress = parseLine(line) ?: continue
            result[progress.levelId] = progress
        }
        return result
    }

    /**
     * Records a completion. Best time keeps the minimum, stars keep the maximum,
     * attempts count every fresh completion. Returns the stored record.
     */
    fun recordCompletion(
        levelId: String,
        elapsedMillis: Long,
        stars: Int,
        completedAtEpochMillis: Long,
    ): LevelProgress {
        val all = loadLevelProgress().toMutableMap()
        val previous = all[levelId]
        val updated = LevelProgress(
            levelId = levelId,
            bestElapsedMillis = minOf(previous?.bestElapsedMillis ?: Long.MAX_VALUE, elapsedMillis),
            stars = maxOf(previous?.stars ?: 0, stars),
            completedAtEpochMillis = completedAtEpochMillis,
            attempts = (previous?.attempts ?: 0) + 1,
        )
        all[levelId] = updated
        val text = buildString {
            appendLine("version=1")
            for (entry in all.values.sortedBy { it.levelId }) {
                appendLine(encodeLine(entry))
            }
        }
        writeAtomically(levelsFile, text)
        return updated
    }

    private fun encodeLine(progress: LevelProgress): String = listOf(
        progress.levelId,
        progress.bestElapsedMillis.toString(),
        progress.stars.toString(),
        progress.completedAtEpochMillis.toString(),
        progress.attempts.toString(),
    ).joinToString("|")

    private fun parseLine(line: String): LevelProgress? {
        if (line.isBlank() || line.startsWith("version=")) return null
        val parts = line.split('|')
        if (parts.size != 5) return null
        val levelId = parts[0]
        if (levelId.isBlank()) return null
        return LevelProgress(
            levelId = levelId,
            bestElapsedMillis = parts[1].toLongOrNull() ?: return null,
            stars = parts[2].toIntOrNull() ?: return null,
            completedAtEpochMillis = parts[3].toLongOrNull() ?: return null,
            attempts = parts[4].toIntOrNull() ?: return null,
        )
    }

    private fun writeAtomically(target: File, text: String) {
        if (!directory.exists()) directory.mkdirs()
        val temp = File(directory, target.name + ".tmp")
        temp.writeText(text)
        if (!temp.renameTo(target)) {
            target.delete()
            if (!temp.renameTo(target)) {
                temp.delete()
                throw IllegalStateException("could not write ${target.name}")
            }
        }
    }

    companion object {
        const val SESSION_FILE = "active_session.txt"
        const val LEVELS_FILE = "level_progress.txt"
    }
}
