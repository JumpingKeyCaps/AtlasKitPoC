package com.lebaillyapp.atlaskitpoc.ui.stage

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.lebaillyapp.atlaskitpoc.loader.LoadedAtlas
import com.lebaillyapp.atlaskitpoc.model.AtlasFrame
import com.lebaillyapp.atlaskitpoc.model.AtlasPivot
import com.lebaillyapp.atlaskitpoc.renderer.drawAtlasFrame
import com.lebaillyapp.atlaskitpoc.renderer.drawAtlasFrameAnchored
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Framing and stabilization modes supported by [AtlasStage].
 */
enum class AtlasFramingMode {
    /** Fits each frame independently into the viewport (legacy per-frame scaling). */
    FIT_EACH,

    /** Scales all frames using a single factor derived from the largest frame in the atlas. */
    UNIFORM_MAX,

    /** Locks a normalized [AtlasPivot] onto a viewport anchor using uniform atlas scaling. */
    ANCHORED_PIVOT
}

/**
 * Renders a single [AtlasFrame] inside the available viewport with optional
 * uniform atlas scaling and pivot-based stabilization.
 *
 * Keeps rendering stateless and deterministic so parent screens can control
 * atlas loading, selection, pivots, and debug overlays.
 *
 * @param atlas Loaded texture atlas providing the backing bitmap and manifest.
 * @param frame Target sprite descriptor to render.
 * @param modifier Modifier applied to the backing canvas.
 * @param framingMode Controls per-frame fitting, uniform reference bounds, or pivot lock.
 * @param pivot Normalized sprite anchor used when [framingMode] is [AtlasFramingMode.ANCHORED_PIVOT].
 * @param anchorNormalized Target anchor position inside the viewport in `[0f, 1f]`.
 * @param alpha Opacity multiplier in `[0f, 1f]`.
 * @param filterQuality Sampling quality used when scaling the sprite.
 * @param drawDebugBounds Draws destination bounds over the rendered sprite.
 * @param drawPivotCrosshair Draws the registration crosshair when pivot anchoring is active.
 */
@Composable
fun AtlasStage(
    atlas: LoadedAtlas,
    frame: AtlasFrame,
    modifier: Modifier = Modifier,
    framingMode: AtlasFramingMode = AtlasFramingMode.FIT_EACH,
    pivot: AtlasPivot = AtlasPivot.Center,
    anchorNormalized: Offset = Offset(0.5f, 0.5f),
    alpha: Float = 1f,
    filterQuality: FilterQuality = FilterQuality.None,
    drawDebugBounds: Boolean = false,
    drawPivotCrosshair: Boolean = false
) {
    val (maxFrameW, maxFrameH) = remember(atlas.manifest) {
        var maxW = 1
        var maxH = 1
        for ((_, entry) in atlas.manifest.orderedEntries) {
            maxW = max(maxW, entry.width)
            maxH = max(maxH, entry.height)
        }
        maxW to maxH
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val viewportWidth = size.width.toInt().coerceAtLeast(1)
        val viewportHeight = size.height.toInt().coerceAtLeast(1)

        when (framingMode) {
            AtlasFramingMode.FIT_EACH -> {
                val scale = min(
                    viewportWidth.toFloat() / frame.width.toFloat(),
                    viewportHeight.toFloat() / frame.height.toFloat()
                )
                val dstSize = IntSize(
                    width = (frame.width * scale).roundToInt().coerceAtLeast(1),
                    height = (frame.height * scale).roundToInt().coerceAtLeast(1)
                )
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

            AtlasFramingMode.UNIFORM_MAX -> {
                val uniformScale = min(
                    viewportWidth.toFloat() / maxFrameW.toFloat(),
                    viewportHeight.toFloat() / maxFrameH.toFloat()
                )
                val dstSize = IntSize(
                    width = (frame.width * uniformScale).roundToInt().coerceAtLeast(1),
                    height = (frame.height * uniformScale).roundToInt().coerceAtLeast(1)
                )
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

            AtlasFramingMode.ANCHORED_PIVOT -> {
                val uniformScale = min(
                    viewportWidth.toFloat() / maxFrameW.toFloat(),
                    viewportHeight.toFloat() / maxFrameH.toFloat()
                )
                val dstSize = IntSize(
                    width = (frame.width * uniformScale).roundToInt().coerceAtLeast(1),
                    height = (frame.height * uniformScale).roundToInt().coerceAtLeast(1)
                )
                val canvasAnchor = Offset(
                    x = size.width * anchorNormalized.x.coerceIn(0f, 1f),
                    y = size.height * anchorNormalized.y.coerceIn(0f, 1f)
                )

                drawAtlasFrameAnchored(
                    atlas = atlas,
                    frame = frame,
                    dstSize = dstSize,
                    canvasAnchor = canvasAnchor,
                    pivot = pivot,
                    alpha = alpha,
                    filterQuality = filterQuality,
                    drawDebugBounds = drawDebugBounds,
                    drawPivotCrosshair = drawPivotCrosshair
                )
            }
        }
    }
}