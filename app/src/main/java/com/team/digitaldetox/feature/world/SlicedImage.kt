package com.team.digitaldetox.feature.world

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * How to stretch a frame picture (a panel, a plate, a speech bubble) to any size without
 * squashing its corners: the picture is cut into bands across and down. A fixed band keeps its
 * shape and is drawn [scale] wide per image pixel; the stretching bands share what is left
 * equally.
 *
 * @property xs Cut points across, in image pixels, from 0 to the image width.
 * @property stretchX For each band across, whether it stretches. One fewer than [xs].
 * @property ys Cut points down, from 0 to the image height.
 * @property stretchY For each band down, whether it stretches. One fewer than [ys].
 * @property scale Drawn size of one image pixel in a fixed band.
 */
internal class Slices(
    val xs: List<Int>,
    val stretchX: List<Boolean>,
    val ys: List<Int>,
    val stretchY: List<Boolean>,
    val scale: Dp
) {
    companion object {
        /** Corners of [inset] pixels kept, the rest stretched: the usual nine parts. */
        fun nine(width: Int, height: Int, inset: Int, scale: Dp) = Slices(
            listOf(0, inset, width - inset, width), listOf(false, true, false),
            listOf(0, inset, height - inset, height), listOf(false, true, false),
            scale
        )

        /** End caps of [cap] pixels kept, the middle stretched; the height always fills. */
        fun three(width: Int, height: Int, cap: Int, scale: Dp) = Slices(
            listOf(0, cap, width - cap, width), listOf(false, true, false),
            listOf(0, height), listOf(true),
            scale
        )
    }
}

/** Draws [image], cut by [slices], behind the content over the whole area. */
internal fun Modifier.slicedBackground(image: ImageBitmap, slices: Slices): Modifier = drawBehind {
    val scale = slices.scale.toPx()
    val dx = bandEdges(slices.xs, slices.stretchX, size.width, scale)
    val dy = bandEdges(slices.ys, slices.stretchY, size.height, scale)
    for (row in slices.stretchY.indices) for (col in slices.stretchX.indices) {
        drawPart(
            image,
            IntOffset(slices.xs[col], slices.ys[row]),
            IntSize(slices.xs[col + 1] - slices.xs[col], slices.ys[row + 1] - slices.ys[row]),
            dx[col], dy[row], dx[col + 1], dy[row + 1]
        )
    }
}

/**
 * Where each band starts and ends on screen, from 0 to [total]: fixed bands take their size
 * times [scale], stretching bands share the rest equally (none below 0).
 */
internal fun bandEdges(cuts: List<Int>, stretch: List<Boolean>, total: Float, scale: Float): List<Float> {
    val fixed = stretch.indices.filter { !stretch[it] }.sumOf { (cuts[it + 1] - cuts[it]).toDouble() }.toFloat() * scale
    val stretching = stretch.count { it }
    val share = if (stretching == 0) 0f else maxOf(0f, total - fixed) / stretching
    val edges = mutableListOf(0f)
    stretch.forEachIndexed { i, s -> edges += edges.last() + if (s) share else (cuts[i + 1] - cuts[i]) * scale }
    return edges
}

/** Draws the image part at [src] of [srcSize] into the area from (x0, y0) to (x1, y1). */
private fun DrawScope.drawPart(
    image: ImageBitmap,
    src: IntOffset,
    srcSize: IntSize,
    x0: Float, y0: Float, x1: Float, y1: Float
) {
    // Whole pixels, rounded the same way on both sides, so the parts meet without gaps.
    val left = Math.round(x0)
    val top = Math.round(y0)
    val w = Math.round(x1) - left
    val h = Math.round(y1) - top
    if (w <= 0 || h <= 0 || srcSize.width <= 0 || srcSize.height <= 0) return
    drawImage(image, src, srcSize, IntOffset(left, top), IntSize(w, h))
}
