package com.jigsawworld.app.data.photo

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class CustomPuzzle(
    val id: String,
    val displayName: String,
    val imageFileName: String,
    val thumbnailFileName: String,
    val rows: Int,
    val columns: Int,
    val createdAtEpochMillis: Long,
    val lastPlayedAtEpochMillis: Long?,
) {
    val pieceCount: Int get() = rows * columns
}

/**
 * Records for custom photo puzzles. The photos live in the same app-private
 * directory; this store only keeps the metadata. Text/JSON file with atomic
 * writes, for the same reason as ProgressStore (no Room compiler yet).
 */
class CustomPuzzleStore(val directory: File) {

    private val metaFile = File(directory, META_FILE)

    fun imageFile(puzzle: CustomPuzzle): File = File(directory, puzzle.imageFileName)

    fun thumbnailFile(puzzle: CustomPuzzle): File = File(directory, puzzle.thumbnailFileName)

    fun list(): List<CustomPuzzle> {
        if (!metaFile.isFile) return emptyList()
        val raw = runCatching { metaFile.readText() }.getOrNull() ?: return emptyList()
        return runCatching {
            val root = JSONObject(raw)
            if (root.optInt("version", -1) != 1) return emptyList()
            val array = root.optJSONArray("puzzles") ?: JSONArray()
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val puzzle = parse(item) ?: return@mapNotNull null
                if (!imageFile(puzzle).isFile) return@mapNotNull null
                puzzle
            }
        }.getOrDefault(emptyList())
    }

    fun record(id: String): CustomPuzzle? = list().firstOrNull { it.id == id }

    fun add(puzzle: CustomPuzzle): Boolean {
        val current = list().filterNot { it.id == puzzle.id } + puzzle
        return write(current.sortedByDescending { it.createdAtEpochMillis })
    }

    fun markPlayed(id: String, atEpochMillis: Long): Boolean {
        val current = list()
        val updated = current.map { if (it.id == id) it.copy(lastPlayedAtEpochMillis = atEpochMillis) else it }
        return write(updated)
    }

    /** Removes the record and both files. Returns true when the record existed. */
    fun delete(id: String): Boolean {
        val current = list()
        val puzzle = current.firstOrNull { it.id == id } ?: return false
        imageFile(puzzle).delete()
        thumbnailFile(puzzle).delete()
        return write(current.filterNot { it.id == id })
    }

    private fun parse(item: JSONObject): CustomPuzzle? {
        val id = item.optString("id")
        val name = item.optString("displayName")
        val image = item.optString("imageFileName")
        val thumbnail = item.optString("thumbnailFileName")
        val rows = item.optInt("rows", 0)
        val columns = item.optInt("columns", 0)
        if (id.isBlank() || name.isBlank() || image.isBlank() || thumbnail.isBlank()) return null
        if (rows <= 0 || columns <= 0) return null
        return CustomPuzzle(
            id = id,
            displayName = name,
            imageFileName = image,
            thumbnailFileName = thumbnail,
            rows = rows,
            columns = columns,
            createdAtEpochMillis = item.optLong("createdAtEpochMillis", 0L),
            lastPlayedAtEpochMillis = if (item.has("lastPlayedAtEpochMillis")) {
                item.optLong("lastPlayedAtEpochMillis")
            } else {
                null
            },
        )
    }

    private fun write(puzzles: List<CustomPuzzle>): Boolean {
        return try {
            if (!directory.exists() && !directory.mkdirs()) return false
            val array = JSONArray()
            for (puzzle in puzzles) {
                array.put(
                    JSONObject().apply {
                        put("id", puzzle.id)
                        put("displayName", puzzle.displayName)
                        put("imageFileName", puzzle.imageFileName)
                        put("thumbnailFileName", puzzle.thumbnailFileName)
                        put("rows", puzzle.rows)
                        put("columns", puzzle.columns)
                        put("createdAtEpochMillis", puzzle.createdAtEpochMillis)
                        puzzle.lastPlayedAtEpochMillis?.let { put("lastPlayedAtEpochMillis", it) }
                    },
                )
            }
            val root = JSONObject().apply {
                put("version", 1)
                put("puzzles", array)
            }
            val temp = File(directory, META_FILE + ".tmp")
            temp.writeText(root.toString())
            if (!temp.renameTo(metaFile)) {
                metaFile.delete()
                if (!temp.renameTo(metaFile)) {
                    temp.delete()
                    return false
                }
            }
            true
        } catch (error: Exception) {
            false
        }
    }

    companion object {
        const val META_FILE = "meta.json"
    }
}
