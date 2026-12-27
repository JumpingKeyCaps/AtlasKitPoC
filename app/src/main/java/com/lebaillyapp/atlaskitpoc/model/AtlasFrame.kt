package com.lebaillyapp.atlaskitpoc.model

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * ### Describes a single sprite rectangle inside a packed texture atlas.
 *
 * All coordinates are expressed in pixels relative to the top-left corner of the atlas image.
 *
 * @property index Zero-based deterministic frame index used for ordered lookup and debugging.
 * @property x Horizontal pixel offset of the trimmed frame in the atlas.
 * @property y Vertical pixel offset of the trimmed frame in the atlas.
 * @property width Width of the frame rectangle in pixels; must be strictly positive.
 * @property height Height of the frame rectangle in pixels; must be strictly positive.
 */
data class AtlasFrame(
    val index: Int,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int
) {
    init {
        require(index >= 0) { "AtlasFrame index must be non-negative, got $index." }
        require(x >= 0) { "AtlasFrame x must be non-negative, got $x." }
        require(y >= 0) { "AtlasFrame y must be non-negative, got $y." }
        require(width > 0) { "AtlasFrame width must be positive, got $width." }
        require(height > 0) { "AtlasFrame height must be positive, got $height." }
    }

    /** Top-left source offset ready for [androidx.compose.ui.graphics.drawscope.DrawScope.drawImage]. */
    val srcOffset: IntOffset
        get() = IntOffset(x = x, y = y)

    /** Source dimensions ready for [androidx.compose.ui.graphics.drawscope.DrawScope.drawImage]. */
    val srcSize: IntSize
        get() = IntSize(width = width, height = height)
}