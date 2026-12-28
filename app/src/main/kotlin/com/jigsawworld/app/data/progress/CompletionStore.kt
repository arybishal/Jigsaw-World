package com.jigsawworld.app.data.progress

import java.io.File

enum class CompletionSource { CLASSIC, CUSTOM, DAILY }

/** One finished puzzle, as shown in the completed gallery. */
data class CompletionRecord(
    val completionId: String,
    val source: CompletionSource,
    val sourceId: String,
    val title: String,
    val imageRef: String,
    /** True for a bundled asset image, false for a file in the custom photo directory. */
    val assetImage: Boolean,
    val pieceCount: Int,
    val elapsedMillis: Long,
    val stars: Int,
    val completedAtEpochMillis: Long,
)

/**
 * Completed gallery records. Text file with atomic writes, for the same reason
 * as ProgressStore (no Room compiler for Kotlin 2.4.21).
 *
 * `add` is idempotent on `completionId`, so a repeated completion write can
 * never create a second gallery item.
 */
class CompletionStore(private val directory: File) {

    private val file = File(directory, COMPLETIONS_FILE)

    fun list(): List<CompletionRecord> {
        if (!file.isFile) return emptyList()
        val raw = runCatching { file.readText() }.getOrNull() ?: return emptyList()
        val result = ArrayList<CompletionRecord>()
        for (line in raw.lineSequence()) {
            val record = parseLine(line) ?: continue
            result += record
        }
        return result.sortedByDescending { it.completedAtEpochMillis }
    }

    fun add(record: CompletionRecord): Boolean {
        val current = list()
        if (current.any { it.completionId == record.completionId }) return false
        val updated = current + record
        write(updated.sortedBy { it.completedAtEpochMillis })
        return true
    }

    private fun write(records: List<CompletionRecord>) {
        val text = buildString {
            appendLine("version=1")
            for (record in records) {
                appendLine(
                    listOf(
                        record.completionId,
                        record.source.name,
                        record.sourceId,
                        record.title,
                        record.imageRef,
                        if (record.assetImage) "asset" else "file",
                        record.pieceCount.toString(),
                        record.elapsedMillis.toString(),
                        record.stars.toString(),
                        record.completedAtEpochMillis.toString(),
                    ).joinToString("|") { sanitize(it) },
                )
            }
        }
        writeAtomically(file, text)
    }

    private fun parseLine(line: String): CompletionRecord? {
        if (line.isBlank() || line.startsWith("version=")) return null
        val parts = line.split('|')
        if (parts.size != 10) return null
        val source = CompletionSource.entries.firstOrNull { it.name == parts[1] } ?: return null
        if (parts[0].isBlank() || parts[3].isBlank() || parts[4].isBlank()) return null
        return CompletionRecord(
            completionId = parts[0],
            source = source,
            sourceId = parts[2],
            title = parts[3],
            imageRef = parts[4],
            assetImage = parts[5] == "asset",
            pieceCount = parts[6].toIntOrNull() ?: return null,
            elapsedMillis = parts[7].toLongOrNull() ?: return null,
            stars = parts[8].toIntOrNull() ?: return null,
            completedAtEpochMillis = parts[9].toLongOrNull() ?: return null,
        )
    }

    private fun sanitize(value: String): String =
        value.replace('|', ' ').replace('\n', ' ').replace('\r', ' ')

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
        const val COMPLETIONS_FILE = "completions.txt"
    }
}
