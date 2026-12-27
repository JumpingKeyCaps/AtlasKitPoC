package com.lebaillyapp.atlaskitpoc.ui.stage

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.lebaillyapp.atlaskitpoc.loader.LoadedAtlas
import com.lebaillyapp.atlaskitpoc.model.AtlasFrame
import com.lebaillyapp.atlaskitpoc.renderer.drawAtlasFrame
import kotlin.math.min

/**
 * ### Renders a single [AtlasFrame] scaled to fit inside the available viewport.
 *
 * Keeps rendering stateless and deterministic so parent screens can control
 * atlas loading, selection, and debug overlays.
 *
 * @param atlas Loaded texture atlas providing the backing bitmap and manifest.
 * @param frame Target sprite descriptor to render.
 * @param modifier Modifier applied to the backing canvas.
 * @param fitToViewport Scales the frame proportionally while preserving aspect ratio.
 * @param alpha Opacity multiplier in `[0f, 1f]`.
 * @param filterQuality Sampling quality used when scaling the sprite.
 * @param drawDebugBounds Draws destination bounds over the rendered sprite.
 */
@Composable
fun AtlasStage(
    atlas: LoadedAtlas,
    frame: AtlasFrame,
    modifier: Modifier = Modifier,
    fitToViewport: Boolean = true,
    alpha: Float = 1f,
    filterQuality: FilterQuality = FilterQuality.None,
    drawDebugBounds: Boolean = false
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val viewportWidth = size.width.toInt().coerceAtLeast(1)
        val viewportHeight = size.height.toInt().coerceAtLeast(1)

        val dstSize = if (fitToViewport) {
            val scale = min(
                viewportWidth.toFloat() / frame.width.toFloat(),
                viewportHeight.toFloat() / frame.height.toFloat()
            )
            IntSize(
                width = (frame.width * scale).toInt().coerceAtLeast(1),
                height = (frame.height * scale).toInt().coerceAtLeast(1)
            )
        } else {
            frame.srcSize
        }

        val dstOffset = IntOffset(
            x = (viewportWidth - dstSize.width) / 2,
            y = (viewportHeight - dstSize.height) / 2
        )

        drawAtlasFrame(
            atlas = atlas,
            frame = frame,
            dstOffset = dstOffset,
            dstSize = dstSize,
            alpha = alpha,
            filterQuality = filterQuality,
            drawDebugBounds = drawDebugBounds
        )
    }
}