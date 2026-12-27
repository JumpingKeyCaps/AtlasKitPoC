package com.lebaillyapp.atlaskitpoc.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lebaillyapp.atlaskitpoc.loader.AtlasLoader
import com.lebaillyapp.atlaskitpoc.loader.LoadedAtlas
import com.lebaillyapp.atlaskitpoc.model.AtlasPivot
import com.lebaillyapp.atlaskitpoc.ui.stage.AtlasFramingMode
import com.lebaillyapp.atlaskitpoc.ui.stage.AtlasMinimap
import com.lebaillyapp.atlaskitpoc.ui.stage.AtlasStage
import kotlinx.coroutines.delay

private sealed interface AtlasFlipbookLoadState {
    data object Loading : AtlasFlipbookLoadState
    data class Ready(val atlas: LoadedAtlas) : AtlasFlipbookLoadState
    data class Error(val message: String) : AtlasFlipbookLoadState
}

private data class LabPalette(
    val bg: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val border: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color
)

private fun labPalette(dark: Boolean): LabPalette = if (dark) {
    LabPalette(
        bg = Color(0xFF0B0E14),
        surface = Color(0xFF131822),
        surfaceAlt = Color(0xFF1A2230),
        border = Color(0xFF283244),
        text = Color(0xFFF1F5F9),
        muted = Color(0xFF8B9BB4),
        accent = Color(0xFF00E5FF),
        onAccent = Color(0xFF061014)
    )
} else {
    LabPalette(
        bg = Color(0xFFE9EEF5),
        surface = Color(0xFFF8FAFC),
        surfaceAlt = Color(0xFFE2E8F0),
        border = Color(0xFFCBD5E1),
        text = Color(0xFF0F172A),
        muted = Color(0xFF475569),
        accent = Color(0xFF0284C7),
        onAccent = Color(0xFFFFFFFF)
    )
}

private fun clampSheetPan(pan: Offset, scale: Float, boxW: Float, boxH: Float): Offset {
    if (scale <= 1f) return Offset.Zero
    val maxX = ((scale - 1f) * boxW * 0.5f).coerceAtLeast(0f)
    val maxY = ((scale - 1f) * boxH * 0.5f).coerceAtLeast(0f)
    return Offset(
        x = pan.x.coerceIn(-maxX, maxX),
        y = pan.y.coerceIn(-maxY, maxY)
    )
}

/**
 * Single-screen Atlas Lab with a clean HUD, live interactive sheet radar above
 * the active frame viewport, framing/pivot stabilization, and playback deck.
 */
@Composable
fun AtlasFlipbookScreen(
    modifier: Modifier = Modifier,
    manifestAssetPath: String = "atlas.json",
    imageAssetPath: String = "atlas.png"
) {
    val context = LocalContext.current
    val loader = remember(context) { AtlasLoader(context.applicationContext) }

    val loadState by produceState<AtlasFlipbookLoadState>(
        initialValue = AtlasFlipbookLoadState.Loading,
        key1 = loader,
        key2 = manifestAssetPath,
        key3 = imageAssetPath
    ) {
        value = runCatching {
            AtlasFlipbookLoadState.Ready(loader.load(manifestAssetPath, imageAssetPath))
        }.getOrElse { throwable ->
            AtlasFlipbookLoadState.Error(throwable.message ?: "Failed to load atlas.")
        }
    }

    when (val state = loadState) {
        AtlasFlipbookLoadState.Loading -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(Color(0xFF0B0E14)),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "Loading atlas...", color = Color(0xFFF1F5F9))
            }
        }

        is AtlasFlipbookLoadState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(Color(0xFF0B0E14))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(text = state.message, color = MaterialTheme.colorScheme.error)
            }
        }

        is AtlasFlipbookLoadState.Ready -> {
            val atlas = state.atlas
            val entries = remember(atlas) { atlas.manifest.orderedEntries }

            var frameIndex by remember { mutableIntStateOf(0) }
            var direction by remember { mutableIntStateOf(1) }
            var playing by remember { mutableStateOf(false) }
            var pingPong by remember { mutableStateOf(false) }
            var darkBackdrop by remember { mutableStateOf(true) }
            var showBounds by remember { mutableStateOf(true) }
            var showCrosshair by remember { mutableStateOf(false) }
            var sheetExpanded by remember { mutableStateOf(false) }
            var framingMode by remember { mutableStateOf(AtlasFramingMode.UNIFORM_MAX) }
            var pivotU by remember { mutableFloatStateOf(0.5f) }
            var pivotV by remember { mutableFloatStateOf(0.5f) }
            var frameDelayMs by remember { mutableFloatStateOf(140f) }

            var sheetScale by remember { mutableFloatStateOf(1f) }
            var sheetPan by remember { mutableStateOf(Offset.Zero) }

            val latestDelayMs by rememberUpdatedState(frameDelayMs.toLong().coerceAtLeast(16L))
            val latestPingPong by rememberUpdatedState(pingPong)

            LaunchedEffect(playing, entries.size) {
                if (!playing || entries.size <= 1) return@LaunchedEffect
                while (true) {
                    delay(latestDelayMs)
                    if (latestPingPong) {
                        val next = frameIndex + direction
                        if (next >= entries.lastIndex) {
                            frameIndex = entries.lastIndex
                            direction = -1
                        } else if (next <= 0) {
                            frameIndex = 0
                            direction = 1
                        } else {
                            frameIndex = next
                        }
                    } else {
                        frameIndex = (frameIndex + 1) % entries.size
                    }
                }
            }

            val safeIndex = frameIndex.coerceIn(0, (entries.size - 1).coerceAtLeast(0))
            val (frameName, frame) = entries[safeIndex]
            val p = labPalette(darkBackdrop)
            val activePivot = remember(pivotU, pivotV) { AtlasPivot(u = pivotU, v = pivotV) }
            val approxFps = 1000f / frameDelayMs.coerceAtLeast(16f)
            val sheetHeight by animateDpAsState(
                targetValue = if (sheetExpanded) 310.dp else 108.dp,
                label = "sheetHeight"
            )

            Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(p.bg)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Spacer(modifier = Modifier.height(34.dp))

                // Top HUD
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(p.surfaceAlt)
                            .border(1.dp, p.border, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "%02d/%02d".format(safeIndex + 1, entries.size),
                            color = p.accent,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = frameName,
                            color = p.text,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "${frame.width}×${frame.height} · ${frameDelayMs.toInt()}ms · ${"%.1f".format(approxFps)}fps",
                            color = p.muted,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    Surface(
                        onClick = { darkBackdrop = !darkBackdrop },
                        shape = CircleShape,
                        color = p.surface,
                        border = BorderStroke(1.dp, p.border)
                    ) {
                        Text(
                            text = if (darkBackdrop) "DARK" else "LIGHT",
                            color = p.text,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Sheet / Radar card above active viewport
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = p.surface,
                    border = BorderStroke(1.dp, p.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "ATLAS SHEET · ${atlas.manifest.width}×${atlas.manifest.height}",
                                color = p.muted,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.labelSmall
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "-",
                                    color = p.text,
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(p.surfaceAlt)
                                        .pointerInput(Unit) {
                                            detectTapGestures {
                                                sheetScale = (sheetScale / 1.5f).coerceIn(1f, 8f)
                                                if (sheetScale <= 1f) sheetPan = Offset.Zero
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                                Text(
                                    text = "${"%.1f".format(sheetScale)}x",
                                    color = p.accent,
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .pointerInput(Unit) {
                                            detectTapGestures {
                                                sheetScale = 1f
                                                sheetPan = Offset.Zero
                                            }
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                                Text(
                                    text = "+",
                                    color = p.text,
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(p.surfaceAlt)
                                        .pointerInput(Unit) {
                                            detectTapGestures {
                                                sheetScale = (sheetScale * 1.5f).coerceIn(1f, 8f)
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        var sheetBoxSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(sheetHeight)
                                .clip(RoundedCornerShape(10.dp))
                                .onSizeChanged { sheetBoxSize = it }
                                .pointerInput(sheetBoxSize) {
                                    val boxW = sheetBoxSize.width.toFloat()
                                    val boxH = sheetBoxSize.height.toFloat()
                                    if (boxW <= 0f || boxH <= 0f) return@pointerInput
                                    detectTransformGestures { _, gesturePan, gestureZoom, _ ->
                                        val nextScale = (sheetScale * gestureZoom).coerceIn(1f, 8f)
                                        sheetScale = nextScale
                                        sheetPan = clampSheetPan(
                                            pan = sheetPan + gesturePan,
                                            scale = nextScale,
                                            boxW = boxW,
                                            boxH = boxH
                                        )
                                    }
                                }
                                .pointerInput(sheetExpanded) {
                                    detectTapGestures(
                                        onDoubleTap = {
                                            if (sheetScale > 1.05f) {
                                                sheetScale = 1f
                                                sheetPan = Offset.Zero
                                            } else {
                                                sheetExpanded = !sheetExpanded
                                                if (!sheetExpanded) {
                                                    sheetScale = 1f
                                                    sheetPan = Offset.Zero
                                                }
                                            }
                                        }
                                    )
                                }
                        ) {
                            AtlasMinimap(
                                atlas = atlas,
                                activeFrame = frame,
                                allFrames = entries,
                                showAllBounds = showBounds,
                                zoomScale = sheetScale,
                                panOffset = sheetPan,
                                onSelectFrameIndex = { idx ->
                                    playing = false
                                    frameIndex = idx
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                // Active Stage Viewport
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = p.surface,
                    border = BorderStroke(1.dp, p.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val step = 28.dp.toPx()
                            val gridColor = p.border.copy(alpha = 0.28f)
                            var x = 0f
                            while (x <= size.width) {
                                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                                x += step
                            }
                            var y = 0f
                            while (y <= size.height) {
                                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                                y += step
                            }
                        }

                        AtlasStage(
                            atlas = atlas,
                            frame = frame,
                            modifier = Modifier.fillMaxSize(),
                            framingMode = framingMode,
                            pivot = activePivot,
                            anchorNormalized = Offset(0.5f, 0.5f),
                            drawDebugBounds = showBounds,
                            drawPivotCrosshair = showCrosshair && framingMode == AtlasFramingMode.ANCHORED_PIVOT
                        )

                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(p.bg.copy(alpha = 0.78f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = framingMode.name,
                                color = p.muted,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                // Control Deck
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = p.surface,
                    border = BorderStroke(1.dp, p.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Pivot drawer
                        AnimatedVisibility(visible = framingMode == AtlasFramingMode.ANCHORED_PIVOT) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(p.surfaceAlt)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "PIVOT U ${"%.2f".format(pivotU)} · V ${"%.2f".format(pivotV)}",
                                        color = p.text,
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Text(
                                        text = "CENTER",
                                        color = p.accent,
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.pointerInput(Unit) {
                                            detectTapGestures {
                                                pivotU = 0.5f
                                                pivotV = 0.5f
                                            }
                                        }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Slider(
                                        value = pivotU,
                                        onValueChange = { pivotU = it },
                                        valueRange = 0f..1f,
                                        modifier = Modifier.weight(1f),
                                        colors = SliderDefaults.colors(
                                            thumbColor = p.accent,
                                            activeTrackColor = p.accent
                                        )
                                    )
                                    Slider(
                                        value = pivotV,
                                        onValueChange = { pivotV = it },
                                        valueRange = 0f..1f,
                                        modifier = Modifier.weight(1f),
                                        colors = SliderDefaults.colors(
                                            thumbColor = p.accent,
                                            activeTrackColor = p.accent
                                        )
                                    )
                                }
                            }
                        }

                        // Cadence slider
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "RATE",
                                color = p.muted,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.labelSmall
                            )
                            Slider(
                                value = frameDelayMs,
                                onValueChange = { frameDelayMs = it },
                                valueRange = 24f..600f,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = p.accent,
                                    activeTrackColor = p.accent
                                )
                            )
                            Text(
                                text = "${frameDelayMs.toInt()}ms",
                                color = p.text,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }

                        // Transport row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    playing = false
                                    frameIndex = if (safeIndex == 0) entries.lastIndex else safeIndex - 1
                                },
                                enabled = entries.size > 1,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(vertical = 10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Prev", color = p.text)
                            }

                            Button(
                                onClick = { playing = !playing },
                                enabled = entries.size > 1,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(vertical = 10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = p.accent,
                                    contentColor = p.onAccent
                                ),
                                modifier = Modifier.weight(1.35f)
                            ) {
                                Text(if (playing) "Pause" else "Play", fontWeight = FontWeight.SemiBold)
                            }

                            OutlinedButton(
                                onClick = {
                                    playing = false
                                    frameIndex = (safeIndex + 1) % entries.size
                                },
                                enabled = entries.size > 1,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(vertical = 10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Next", color = p.text)
                            }
                        }

                        // Framing & Sheet row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val chipColors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = p.accent.copy(alpha = 0.18f),
                                selectedLabelColor = p.accent,
                                labelColor = p.text
                            )
                            FilterChip(
                                selected = framingMode == AtlasFramingMode.FIT_EACH,
                                onClick = { framingMode = AtlasFramingMode.FIT_EACH },
                                label = { Text("Fit", maxLines = 1) },
                                colors = chipColors
                            )
                            FilterChip(
                                selected = framingMode == AtlasFramingMode.UNIFORM_MAX,
                                onClick = { framingMode = AtlasFramingMode.UNIFORM_MAX },
                                label = { Text("Uniform", maxLines = 1) },
                                colors = chipColors
                            )
                            FilterChip(
                                selected = framingMode == AtlasFramingMode.ANCHORED_PIVOT,
                                onClick = { framingMode = AtlasFramingMode.ANCHORED_PIVOT },
                                label = { Text("Pivot", maxLines = 1) },
                                colors = chipColors
                            )
                            FilterChip(
                                selected = sheetExpanded,
                                onClick = {
                                    sheetExpanded = !sheetExpanded
                                    if (!sheetExpanded) {
                                        sheetScale = 1f
                                        sheetPan = Offset.Zero
                                    }
                                },
                                label = { Text("Sheet", maxLines = 1) },
                                colors = chipColors
                            )
                        }

                        // Overlays row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val chipColors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = p.surfaceAlt,
                                selectedLabelColor = p.text,
                                labelColor = p.muted
                            )
                            FilterChip(
                                selected = pingPong,
                                onClick = { pingPong = !pingPong },
                                label = { Text("Ping-Pong", maxLines = 1) },
                                colors = chipColors
                            )
                            FilterChip(
                                selected = showBounds,
                                onClick = { showBounds = !showBounds },
                                label = { Text("Bounds", maxLines = 1) },
                                colors = chipColors
                            )
                            FilterChip(
                                selected = showCrosshair,
                                onClick = { showCrosshair = !showCrosshair },
                                enabled = framingMode == AtlasFramingMode.ANCHORED_PIVOT,
                                label = { Text("Cross", maxLines = 1) },
                                colors = chipColors
                            )
                        }
                    }
                }
            }
        }
    }
}