package com.lebaillyapp.atlaskitpoc.renderer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.lebaillyapp.atlaskitpoc.loader.LoadedAtlas
import com.lebaillyapp.atlaskitpoc.model.AtlasFrame

/**
 * ## Renders a single [AtlasFrame] from a [LoadedAtlas] into the current [DrawScope].
 *
 * Uses integer pixel coordinates for [srcOffset] and [srcSize] to preserve exact
 * atlas bounds, and maps them to the target destination rectangle.
 *
 * @param atlas Source atlas containing the backing image and validated manifest.
 * @param frame Target sprite frame descriptor to sample.
 * @param dstOffset Top-left destination position in canvas pixels.
 * @param dstSize Target destination size in canvas pixels.
 * @param alpha Opacity multiplier in `[0f, 1f]`.
 * @param filterQuality Texture sampling quality used when scaling the sprite.
 * @param drawDebugBounds Draws a hairline rectangle around the rendered destination bounds.
 */
fun DrawScope.drawAtlasFrame(
    atlas: LoadedAtlas,
    frame: AtlasFrame,
    dstOffset: IntOffset = IntOffset.Zero,
    dstSize: IntSize = frame.srcSize,
    alpha: Float = 1f,
    filterQuality: FilterQuality = FilterQuality.None,
    drawDebugBounds: Boolean = false
) {
    require(alpha in 0f..1f) { "Atlas draw alpha must be within [0f, 1f], got $alpha." }
    require(dstSize.width > 0 && dstSize.height > 0) {
        "Destination size must be positive, got ${dstSize.width}x${dstSize.height}."
    }

    drawImage(
        image = atlas.image,
        srcOffset = frame.srcOffset,
        srcSize = frame.srcSize,
        dstOffset = dstOffset,
        dstSize = dstSize,
        alpha = alpha,
        filterQuality = filterQuality
    )

    if (drawDebugBounds) {
        drawRect(
            color = Color(0xFFFF3D00),
            topLeft = Offset(dstOffset.x.toFloat(), dstOffset.y.toFloat()),
            size = Size(dstSize.width.toFloat(), dstSize.height.toFloat()),
            style = Stroke(width = 1.5f)
        )
    }
}

/**
 * ## Renders a named sprite frame from [atlas] if present in its manifest.
 *
 * @param atlas Source atlas containing the backing image and validated manifest.
 * @param frameName Sprite key registered in [atlas.manifest].
 * @param dstOffset Top-left destination position in canvas pixels.
 * @param dstSize Target destination size in canvas pixels.
 * @param alpha Opacity multiplier in `[0f, 1f]`.
 * @param filterQuality Texture sampling quality used when scaling the sprite.
 * @param drawDebugBounds Draws a hairline rectangle around the rendered destination bounds.
 * @return `true` if the frame existed and was drawn, `false` otherwise.
 */
fun DrawScope.drawAtlasFrameByName(
    atlas: LoadedAtlas,
    frameName: String,
    dstOffset: IntOffset = IntOffset.Zero,
    dstSize: IntSize? = null,
    alpha: Float = 1f,
    filterQuality: FilterQuality = FilterQuality.None,
    drawDebugBounds: Boolean = false
): Boolean {
    val frame = atlas.manifest.frameOrNull(frameName) ?: return false
    drawAtlasFrame(
        atlas = atlas,
        frame = frame,
        dstOffset = dstOffset,
        dstSize = dstSize ?: frame.srcSize,
        alpha = alpha,
        filterQuality = filterQuality,
        drawDebugBounds = drawDebugBounds
    )
    return true
}