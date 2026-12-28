package com.jigsawworld.app.data.progress

import java.io.File

/** Result of one daily challenge. One record per challenge key. */
data class DailyCompletion(
    val challengeKey: String,
    val isoDate: String,
    val poolLevelId: String,
    val elapsedMillis: Long,
    val stars: Int,
    val completedAtEpochMillis: Long,
)

/**
 * Daily challenge results. The challenge key is the primary key, so the same
 * date can be completed only once; a second write returns the stored record.
 */
class DailyStore(private val directory: File) {

    private val file = File(directory, DAILY_FILE)

    fun list(): List<DailyCompletion> {
        if (!file.isFile) return emptyList()
        val raw = runCatching { file.readText() }.getOrNull() ?: return emptyList()
        val result = ArrayList<DailyCompletion>()
        for (line in raw.lineSequence()) {
            val record = parseLine(line) ?: continue
            result += record
        }
        return result.sortedBy { it.isoDate }
    }

    fun find(challengeKey: String): DailyCompletion? = list().firstOrNull { it.challengeKey == challengeKey }

    fun record(completion: DailyCompletion): DailyCompletion {
        val current = list()
        current.firstOrNull { it.challengeKey == completion.challengeKey }?.let { return it }
        val updated = current + completion
        write(updated)
        return completion
    }

    private fun write(records: List<DailyCompletion>) {
        val text = buildString {
            appendLine("version=1")
            for (record in records.sortedBy { it.isoDate }) {
                appendLine(
                    listOf(
                        record.challengeKey,
                        record.isoDate,
                        record.poolLevelId,
                        record.elapsedMillis.toString(),
                        record.stars.toString(),
                        record.completedAtEpochMillis.toString(),
                    ).joinToString("|"),
                )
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

    private fun parseLine(line: String): DailyCompletion? {
        if (line.isBlank() || line.startsWith("version=")) return null
        val parts = line.split('|')
        if (parts.size != 6) return null
        if (parts[0].isBlank() || parts[1].isBlank() || parts[2].isBlank()) return null
        return DailyCompletion(
            challengeKey = parts[0],
            isoDate = parts[1],
            poolLevelId = parts[2],
            elapsedMillis = parts[3].toLongOrNull() ?: return null,
            stars = parts[4].toIntOrNull() ?: return null,
            completedAtEpochMillis = parts[5].toLongOrNull() ?: return null,
        )
    }

    companion object {
        const val DAILY_FILE = "daily.txt"
    }
}
