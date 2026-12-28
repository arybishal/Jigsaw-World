package com.jigsawworld.gameengine.geometry

/**
 * A platform-neutral path. The Compose layer converts these commands to
 * `android.graphics.Path`; the engine never touches Android.
 */
sealed interface PathCommand {
    data class MoveTo(val point: Vec2) : PathCommand
    data class LineTo(val point: Vec2) : PathCommand
    data class CubicTo(val control1: Vec2, val control2: Vec2, val point: Vec2) : PathCommand
    data object Close : PathCommand
}

fun PathCommand.endPoint(): Vec2 = when (this) {
    is PathCommand.MoveTo -> point
    is PathCommand.LineTo -> point
    is PathCommand.CubicTo -> point
    PathCommand.Close -> error("Close has no endpoint")
}

/**
 * Reverses a path that starts with MoveTo, ends with Close and has only
 * LineTo/CubicTo in between. Reversal makes two neighbouring piece edges
 * exactly complementary: every point of one edge appears in the other edge
 * in the opposite order.
 */
fun List<PathCommand>.reversePath(): List<PathCommand> {
    require(isNotEmpty()) { "path is empty" }
    require(first() is PathCommand.MoveTo) { "path must start with MoveTo" }
    require(last() is PathCommand.Close) { "path must end with Close" }
    return dropLast(1).reverseOpenPath() + PathCommand.Close
}

/** Reverses an open path (MoveTo followed by LineTo/CubicTo, no Close). */
fun List<PathCommand>.reverseOpenPath(): List<PathCommand> {
    require(isNotEmpty()) { "path is empty" }
    require(first() is PathCommand.MoveTo) { "path must start with MoveTo" }

    val open = this
    val segments = mutableListOf<Segment>()
    var cursor = (open.first() as PathCommand.MoveTo).point
    for (index in 1 until open.size) {
        val command = open[index]
        segments += Segment(cursor, command)
        cursor = command.endPoint()
    }

    val reversed = mutableListOf<PathCommand>()
    reversed += PathCommand.MoveTo(cursor)
    for (segment in segments.asReversed()) {
        reversed += when (val command = segment.command) {
            is PathCommand.LineTo -> PathCommand.LineTo(segment.start)
            is PathCommand.CubicTo -> PathCommand.CubicTo(command.control2, command.control1, segment.start)
            is PathCommand.MoveTo -> error("nested MoveTo is not allowed")
            PathCommand.Close -> error("nested Close is not allowed")
        }
    }
    return reversed
}

private data class Segment(val start: Vec2, val command: PathCommand)

/** Samples the path for tests and hit testing. The first and last point are included. */
fun List<PathCommand>.samplePoints(stepsPerCurve: Int = 12): List<Vec2> {
    require(stepsPerCurve > 0) { "stepsPerCurve must be positive" }
    val points = mutableListOf<Vec2>()
    var cursor: Vec2? = null
    for (command in this) {
        when (command) {
            is PathCommand.MoveTo -> {
                points += command.point
                cursor = command.point
            }
            is PathCommand.LineTo -> {
                points += command.point
                cursor = command.point
            }
            is PathCommand.CubicTo -> {
                val start = cursor ?: error("CubicTo without a start point")
                for (step in 1..stepsPerCurve) {
                    points += cubicAt(start, command.control1, command.control2, command.point, step.toDouble() / stepsPerCurve)
                }
                cursor = command.point
            }
            PathCommand.Close -> Unit
        }
    }
    return points
}

private fun cubicAt(p0: Vec2, p1: Vec2, p2: Vec2, p3: Vec2, t: Double): Vec2 {
    val u = 1.0 - t
    val a = u * u * u
    val b = 3.0 * u * u * t
    val c = 3.0 * u * t * t
    val d = t * t * t
    return Vec2(
        x = a * p0.x + b * p1.x + c * p2.x + d * p3.x,
        y = a * p0.y + b * p1.y + c * p2.y + d * p3.y,
    )
}
