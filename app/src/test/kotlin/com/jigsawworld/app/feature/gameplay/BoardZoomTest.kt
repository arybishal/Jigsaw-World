package com.jigsawworld.app.feature.gameplay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardZoomTest {

    private val container = Size(360f, 420f)
    private val base = Size(352f, 352f)

    @Test
    fun `scale clamps and pan keeps board covering container`() {
        val zoomed = BoardZoom(scale = 99f, pan = Offset(9999f, -9999f))
            .clamped(container, base)
        assertEquals(BoardZoom.MAX_SCALE, zoomed.scale, 0.001f)
        assertTrue(kotlin.math.abs(zoomed.pan.x) <= (352f * 3f - 360f) / 2f + 0.01f)
        assertTrue(kotlin.math.abs(zoomed.pan.y) <= (352f * 3f - 420f) / 2f + 0.01f)
        val reset = BoardZoom(scale = 0.2f, pan = Offset(50f, 50f)).clamped(container, base)
        assertEquals(1f, reset.scale, 0.001f)
        assertEquals(0f, reset.pan.x, 0.001f)
    }

    @Test
    fun `zoom keeps centroid point under fingers`() {
        val centroid = Offset(270f, 300f)
        val zoomed = BoardZoom().transformed(
            centroid = centroid,
            panChange = Offset.Zero,
            zoomChange = 2f,
            container = container,
            baseBoard = base,
        )
        assertEquals(2f, zoomed.scale, 0.001f)
        // Board fraction under the centroid is the same before and after.
        fun fraction(zoom: BoardZoom): Offset {
            val topLeft = Offset(
                container.width / 2f - base.width * zoom.scale / 2f + zoom.pan.x,
                container.height / 2f - base.height * zoom.scale / 2f + zoom.pan.y,
            )
            return Offset(
                (centroid.x - topLeft.x) / (base.width * zoom.scale),
                (centroid.y - topLeft.y) / (base.height * zoom.scale),
            )
        }
        val before = fraction(BoardZoom())
        val after = fraction(zoomed)
        assertEquals(before.x, after.x, 0.001f)
        assertEquals(before.y, after.y, 0.001f)
    }

    @Test
    fun `double tap toggles zoom and reset`() {
        val zoomed = BoardZoom().doubleTapToggle(Offset(180f, 210f), container, base)
        assertTrue(zoomed.isZoomed)
        assertEquals(BoardZoom.DOUBLE_TAP_SCALE, zoomed.scale, 0.001f)
        val reset = zoomed.doubleTapToggle(Offset(180f, 210f), container, base)
        assertEquals(BoardZoom(), reset)
    }

    @Test
    fun `center crop matches grid aspect without distortion`() {
        // 4:3 photo into a square tier board: centre 675x675.
        val square = centerCrop(900, 675, 1f)
        assertEquals(675, square.srcSize.width)
        assertEquals(675, square.srcSize.height)
        assertEquals(112, square.srcOffset.x)
        assertEquals(0, square.srcOffset.y)
        // Same aspect: no crop.
        val same = centerCrop(900, 675, 4f / 3f)
        assertEquals(900, same.srcSize.width)
        assertEquals(675, same.srcSize.height)
        // Portrait grid from landscape photo crops width.
        val portrait = centerCrop(900, 675, 0.75f)
        assertEquals(506, portrait.srcSize.width)
        assertEquals(675, portrait.srcSize.height)
    }
}
