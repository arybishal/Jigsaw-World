package com.jigsawworld.gameengine.geometry

import com.jigsawworld.gameengine.grid.Grid
import com.jigsawworld.gameengine.model.PuzzleConfig
import com.jigsawworld.gameengine.model.PuzzleSourceType
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.BasicStroke
import java.awt.Color
import java.awt.RenderingHints
import java.awt.geom.Path2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.min

/**
 * Visual check for gaps and overlaps. Renders the generated board to a PNG in
 * the build folder. This is evidence, not a pixel-perfect UI test.
 */
class GeometryRenderTest {

    @Test
    fun `renders a board with visible piece boundaries`() {
        val config = PuzzleConfig(
            puzzleId = "render-check",
            sourceType = PuzzleSourceType.CUSTOM,
            imageRef = "render.webp",
            grid = Grid(rows = 4, columns = 4),
            seed = 20261227L,
        )
        val geometry = JigsawGeometryFactory.create(config)

        val cellPixels = 160
        val margin = 40
        val width = config.grid.columns * cellPixels + margin * 2
        val height = config.grid.rows * cellPixels + margin * 2

        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val graphics = image.createGraphics()
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        graphics.color = Color(0xF7, 0xF8, 0xFC)
        graphics.fillRect(0, 0, width, height)

        val palette = listOf(
            Color(0x62, 0x57, 0xE8),
            Color(0x20, 0xBF, 0xA9),
            Color(0xFF, 0xB8, 0x4D),
            Color(0x25, 0xA8, 0x75),
            Color(0xE3, 0x5D, 0x6A),
            Color(0x73, 0x7B, 0x91),
        )

        graphics.stroke = BasicStroke(2f)
        for ((index, piece) in geometry.pieces.withIndex()) {
            val path = Path2D.Double()
            var cursor = Vec2.Zero
            var started = false
            for (command in piece.outline) {
                when (command) {
                    is PathCommand.MoveTo -> {
                        path.moveTo(px(command.point.x, margin, cellPixels), px(command.point.y, margin, cellPixels))
                        cursor = command.point
                        started = true
                    }
                    is PathCommand.LineTo -> {
                        path.lineTo(px(command.point.x, margin, cellPixels), px(command.point.y, margin, cellPixels))
                        cursor = command.point
                    }
                    is PathCommand.CubicTo -> {
                        path.curveTo(
                            px(command.control1.x, margin, cellPixels),
                            px(command.control1.y, margin, cellPixels),
                            px(command.control2.x, margin, cellPixels),
                            px(command.control2.y, margin, cellPixels),
                            px(command.point.x, margin, cellPixels),
                            px(command.point.y, margin, cellPixels),
                        )
                        cursor = command.point
                    }
                    PathCommand.Close -> {
                        path.closePath()
                        if (started) {
                            cursor = cursor
                        }
                    }
                }
            }
            val base = palette[index % palette.size]
            graphics.color = Color(base.red, base.green, base.blue, 70)
            graphics.fill(path)
            graphics.color = Color(0x20, 0x24, 0x3A, 200)
            graphics.draw(path)
        }

        graphics.dispose()

        val output = File("build/reports/geometry-board.png")
        output.parentFile.mkdirs()
        ImageIO.write(image, "png", output)
        assertTrue("render was not written", output.exists() && output.length() > 10_000)
    }

    private fun px(value: Double, margin: Int, cellPixels: Int): Double = margin + value * cellPixels

    @Suppress("unused")
    private fun clamp(value: Int, max: Int): Int = min(value, max)
}
