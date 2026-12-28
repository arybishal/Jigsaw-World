package com.jigsawworld.gameengine.session

import com.jigsawworld.gameengine.geometry.Vec2
import com.jigsawworld.gameengine.grid.Grid
import com.jigsawworld.gameengine.model.PuzzleConfig
import com.jigsawworld.gameengine.model.PuzzleSourceType

/**
 * A persisted, versioned session state. The engine owns the format so that
 * restore logic is testable without Room or Android.
 *
 * Format: one `key=value` pair per line. Values may not contain a newline.
 * The tray order and placed set are comma-separated integers. Free board
 * pieces are `free=id:x:y;id:x:y` in draw order; the line is optional so
 * snapshots saved before free placement still restore.
 */
data class SessionSnapshot(
    val puzzleId: String,
    val sourceType: PuzzleSourceType,
    val imageRef: String,
    val rows: Int,
    val columns: Int,
    val seed: Long,
    val trayOrder: List<Int>,
    val placedPieceIds: Set<Int>,
    val freePositions: Map<Int, Vec2> = emptyMap(),
    val elapsedMillis: Long,
    val hintsUsed: Int,
    val status: SessionStatus,
) {
    init {
        require(rows > 0 && columns > 0) { "grid must be positive" }
        require(trayOrder.size == rows * columns) { "tray order does not match grid" }
        require(trayOrder.toSet().size == trayOrder.size) { "tray order contains duplicates" }
        require(trayOrder.all { it in 0 until rows * columns }) { "tray order contains an unknown piece" }
        require(placedPieceIds.all { it in 0 until rows * columns }) { "placed set contains an unknown piece" }
        require(freePositions.keys.all { it in 0 until rows * columns }) { "free positions contain an unknown piece" }
        require(freePositions.keys.none { it in placedPieceIds }) { "a locked piece cannot also be free" }
        require(
            freePositions.values.all {
                it.x.isFinite() && it.y.isFinite() &&
                    it.x in 0.0..(columns - 1).toDouble() &&
                    it.y in 0.0..(rows - 1).toDouble()
            },
        ) { "free position outside the board" }
        require(elapsedMillis >= 0L) { "elapsedMillis must not be negative" }
        require(hintsUsed >= 0) { "hintsUsed must not be negative" }
        require(!puzzleId.contains('\n')) { "puzzleId must be a single line" }
        require(!imageRef.contains('\n')) { "imageRef must be a single line" }
    }

    val isComplete: Boolean get() = placedPieceIds.size == rows * columns

    fun toConfig(): PuzzleConfig = PuzzleConfig(
        puzzleId = puzzleId,
        sourceType = sourceType,
        imageRef = imageRef,
        grid = Grid(rows = rows, columns = columns),
        seed = seed,
    )

    fun toProgress(): PuzzleProgress = PuzzleProgress(
        config = toConfig(),
        trayOrder = trayOrder,
        placedPieceIds = placedPieceIds,
        freePositions = freePositions,
        elapsedMillis = elapsedMillis,
        hintsUsed = hintsUsed,
        status = status,
    )

    fun encode(): String = buildString {
        appendLine("version=$VERSION")
        appendLine("puzzleId=$puzzleId")
        appendLine("sourceType=${sourceType.name}")
        appendLine("imageRef=$imageRef")
        appendLine("rows=$rows")
        appendLine("columns=$columns")
        appendLine("seed=$seed")
        appendLine("trayOrder=${trayOrder.joinToString(",")}")
        appendLine("placed=${placedPieceIds.sorted().joinToString(",")}")
        appendLine(
            "free=" + freePositions.entries.joinToString(";") { (id, pos) -> "$id:${pos.x}:${pos.y}" },
        )
        appendLine("elapsedMillis=$elapsedMillis")
        appendLine("hintsUsed=$hintsUsed")
        append("status=${status.name}")
    }

    companion object {
        private const val VERSION = 1

        fun from(progress: PuzzleProgress): SessionSnapshot = SessionSnapshot(
            puzzleId = progress.config.puzzleId,
            sourceType = progress.config.sourceType,
            imageRef = progress.config.imageRef,
            rows = progress.config.grid.rows,
            columns = progress.config.grid.columns,
            seed = progress.config.seed,
            trayOrder = progress.trayOrder,
            placedPieceIds = progress.placedPieceIds,
            freePositions = progress.freePositions,
            elapsedMillis = progress.elapsedMillis,
            hintsUsed = progress.hintsUsed,
            status = progress.status,
        )

        fun decode(raw: String): SnapshotDecodeResult {
            if (raw.isBlank()) return SnapshotDecodeResult.Failure("empty snapshot")
            val values = mutableMapOf<String, String>()
            for (line in raw.lineSequence()) {
                if (line.isBlank()) continue
                val separator = line.indexOf('=')
                if (separator <= 0) return SnapshotDecodeResult.Failure("malformed line: $line")
                values[line.substring(0, separator)] = line.substring(separator + 1)
            }

            return try {
                fun required(key: String): String =
                    values[key] ?: throw IllegalArgumentException("missing key: $key")

                val version = required("version").toIntOrNull()
                    ?: throw IllegalArgumentException("invalid version")
                if (version != VERSION) throw IllegalArgumentException("unsupported version: $version")

                val rows = required("rows").toIntOrNull()
                    ?: throw IllegalArgumentException("invalid rows")
                val columns = required("columns").toIntOrNull()
                    ?: throw IllegalArgumentException("invalid columns")
                val seed = required("seed").toLongOrNull()
                    ?: throw IllegalArgumentException("invalid seed")
                val elapsed = required("elapsedMillis").toLongOrNull()
                    ?: throw IllegalArgumentException("invalid elapsedMillis")
                val hints = required("hintsUsed").toIntOrNull()
                    ?: throw IllegalArgumentException("invalid hintsUsed")
                val sourceType = PuzzleSourceType.entries.firstOrNull { it.name == required("sourceType") }
                    ?: throw IllegalArgumentException("invalid sourceType")
                val status = SessionStatus.entries.firstOrNull { it.name == required("status") }
                    ?: throw IllegalArgumentException("invalid status")
                val trayOrder = parseIds(required("trayOrder"))
                    ?: throw IllegalArgumentException("invalid trayOrder")
                val placed = parseIds(required("placed"))
                    ?: throw IllegalArgumentException("invalid placed set")
                if (placed.size != placed.toSet().size) {
                    throw IllegalArgumentException("placed set contains duplicates")
                }
                // Optional: snapshots saved before free placement have no free line.
                val free = values["free"]?.let { parseFree(it) }
                    ?: if (values.containsKey("free")) {
                        throw IllegalArgumentException("invalid free positions")
                    } else {
                        emptyMap()
                    }
                if (free.keys.any { it in placed }) {
                    throw IllegalArgumentException("a locked piece cannot also be free")
                }

                SnapshotDecodeResult.Success(
                    SessionSnapshot(
                        puzzleId = required("puzzleId"),
                        sourceType = sourceType,
                        imageRef = required("imageRef"),
                        rows = rows,
                        columns = columns,
                        seed = seed,
                        trayOrder = trayOrder,
                        placedPieceIds = placed.toSet(),
                        freePositions = free,
                        elapsedMillis = elapsed,
                        hintsUsed = hints,
                        status = status,
                    ),
                )
            } catch (error: IllegalArgumentException) {
                SnapshotDecodeResult.Failure(error.message ?: "invalid snapshot")
            }
        }

        private fun parseFree(value: String): Map<Int, Vec2>? {
            if (value.isEmpty()) return emptyMap()
            val result = LinkedHashMap<Int, Vec2>()
            for (entry in value.split(';')) {
                val parts = entry.split(':')
                if (parts.size != 3) return null
                val id = parts[0].toIntOrNull() ?: return null
                val x = parts[1].toDoubleOrNull() ?: return null
                val y = parts[2].toDoubleOrNull() ?: return null
                if (!x.isFinite() || !y.isFinite()) return null
                if (result.put(id, Vec2(x, y)) != null) return null
            }
            return result
        }

        private fun parseIds(value: String): List<Int>? {
            if (value.isEmpty()) return emptyList()
            return try {
                value.split(',').map { it.toInt() }
            } catch (error: NumberFormatException) {
                null
            }
        }
    }
}

sealed interface SnapshotDecodeResult {
    data class Success(val snapshot: SessionSnapshot) : SnapshotDecodeResult
    data class Failure(val reason: String) : SnapshotDecodeResult
}
