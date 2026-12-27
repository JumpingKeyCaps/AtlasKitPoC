package com.lebaillyapp.atlaskitpoc.ui.stage

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.lebaillyapp.atlaskitpoc.loader.LoadedAtlas
import com.lebaillyapp.atlaskitpoc.model.AtlasFrame
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Compact live overview of [atlas] highlighting [activeFrame] with a moving bounding rect.
 *
 * Supports camera [zoomScale] and [panOffset] with inverse-transformed tap-to-select.
 */
@Composable
fun AtlasMinimap(
    atlas: LoadedAtlas,
    activeFrame: AtlasFrame,
    modifier: Modifier = Modifier,
    allFrames: List<Pair<String, AtlasFrame>> = emptyList(),
    showAllBounds: Boolean = true,
    zoomScale: Float = 1f,
    panOffset: Offset = Offset.Zero,
    onSelectFrameIndex: ((Int) -> Unit)? = null
) {
    val shape = RoundedCornerShape(8.dp)

    Canvas(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF0A0D12))
            .border(1.dp, Color(0x33FFFFFF), shape)
            .pointerInput(atlas, allFrames, zoomScale, panOffset, onSelectFrameIndex) {
                if (onSelectFrameIndex == null || allFrames.isEmpty()) return@pointerInput
                detectTapGestures { tapOffset ->
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                    val safeZoom = zoomScale.coerceAtLeast(0.25f)
                    // Inverse de la transformation centrée + pan
                    val localTap = (tapOffset - center - panOffset) / safeZoom + center

                    val atlasW = atlas.manifest.width.coerceAtLeast(1).toFloat()
                    val atlasH = atlas.manifest.height.coerceAtLeast(1).toFloat()
                    val scale = min(size.width / atlasW, size.height / atlasH)
                    val drawnW = atlasW * scale
                    val drawnH = atlasH * scale
                    val originX = (size.width - drawnW) * 0.5f
                    val originY = (size.height - drawnH) * 0.5f

                    val atlasX = (localTap.x - originX) / scale
                    val atlasY = (localTap.y - originY) / scale

                    val hitIndex = allFrames.indexOfFirst { (_, f) ->
                        atlasX >= f.x && atlasX <= f.x + f.width &&
                                atlasY >= f.y && atlasY <= f.y + f.height
                    }
                    if (hitIndex >= 0) {
                        onSelectFrameIndex(hitIndex)
                    }
                }
            }
    ) {
        val atlasW = atlas.manifest.width.coerceAtLeast(1)
        val atlasH = atlas.manifest.height.coerceAtLeast(1)

        val baseScale = min(size.width / atlasW.toFloat(), size.height / atlasH.toFloat())
        val drawnW = (atlasW * baseScale).roundToInt().coerceAtLeast(1)
        val drawnH = (atlasH * baseScale).roundToInt().coerceAtLeast(1)
        val originX = ((size.width - drawnW) * 0.5f).roundToInt()
        val originY = ((size.height - drawnH) * 0.5f).roundToInt()

        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        val safeZoom = zoomScale.coerceAtLeast(0.25f)

        withTransform({
            translate(left = panOffset.x, top = panOffset.y)
            scale(scaleX = safeZoom, scaleY = safeZoom, pivot = center)
        }) {
            drawImage(
                image = atlas.image,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(atlasW, atlasH),
                dstOffset = IntOffset(originX, originY),
                dstSize = IntSize(drawnW, drawnH),
                filterQuality = FilterQuality.None
            )

            if (showAllBounds && allFrames.isNotEmpty()) {
                val strokeW = (1f / safeZoom).coerceIn(0.6f, 2f)
                for ((_, f) in allFrames) {
                    drawRect(
                        color = Color(0x44FFFFFF),
                        topLeft = Offset(originX + f.x * baseScale, originY + f.y * baseScale),
                        size = Size(f.width * baseScale, f.height * baseScale),
                        style = Stroke(width = strokeW)
                    )
                }
            }

            val activeTopLeft = Offset(
                originX + activeFrame.x * baseScale,
                originY + activeFrame.y * baseScale
            )
            val activeSize = Size(
                activeFrame.width * baseScale,
                activeFrame.height * baseScale
            )
            drawRect(
                color = Color(0x3300E5FF),
                topLeft = activeTopLeft,
                size = activeSize
            )
            drawRect(
                color = Color(0xFF00E5FF),
                topLeft = activeTopLeft,
                size = activeSize,
                style = Stroke(width = (2.2f / safeZoom).coerceIn(1f, 3.5f))
            )
        }
    }
}