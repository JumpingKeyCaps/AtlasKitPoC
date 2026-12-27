package com.lebaillyapp.atlaskitpoc.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lebaillyapp.atlaskitpoc.loader.AtlasLoader
import com.lebaillyapp.atlaskitpoc.loader.LoadedAtlas
import com.lebaillyapp.atlaskitpoc.model.AtlasPivot
import com.lebaillyapp.atlaskitpoc.ui.stage.AtlasFramingMode
import com.lebaillyapp.atlaskitpoc.ui.stage.AtlasStage

private sealed interface AtlasLoadState {
    data object Loading : AtlasLoadState
    data class Ready(val atlas: LoadedAtlas) : AtlasLoadState
    data class Error(val message: String) : AtlasLoadState
}

/**
 * Top-level PoC screen that loads the texture atlas from assets and exposes
 * interactive framing, pivot stabilization, and debug controls around [AtlasStage].
 *
 * @param modifier Modifier applied to the root container.
 * @param manifestAssetPath Asset path of the JSON manifest.
 * @param imageAssetPath Asset path of the backing atlas bitmap.
 */
@Composable
fun AtlasInspectorScreen(
    modifier: Modifier = Modifier,
    manifestAssetPath: String = "atlas.json",
    imageAssetPath: String = "atlas.png"
) {
    val context = LocalContext.current
    val loader = remember(context) { AtlasLoader(context.applicationContext) }

    val loadState by produceState<AtlasLoadState>(
        initialValue = AtlasLoadState.Loading,
        key1 = loader,
        key2 = manifestAssetPath,
        key3 = imageAssetPath
    ) {
        value = runCatching {
            AtlasLoadState.Ready(loader.load(manifestAssetPath, imageAssetPath))
        }.getOrElse { throwable ->
            AtlasLoadState.Error(throwable.message ?: "Failed to load atlas.")
        }
    }

    var selectedIndex by remember { mutableIntStateOf(0) }
    var darkBackdrop by remember { mutableStateOf(true) }
    var showBounds by remember { mutableStateOf(true) }
    var showCrosshair by remember { mutableStateOf(true) }
    var framingMode by remember { mutableStateOf(AtlasFramingMode.FIT_EACH) }
    var pivotU by remember { mutableFloatStateOf(0.5f) }
    var pivotV by remember { mutableFloatStateOf(0.5f) }

    when (val state = loadState) {
        AtlasLoadState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = "Loading atlas...")
            }
        }

        is AtlasLoadState.Error -> {
            Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(text = state.message, color = MaterialTheme.colorScheme.error)
            }
        }

        is AtlasLoadState.Ready -> {
            val entries = state.atlas.manifest.orderedEntries
            val safeIndex = selectedIndex.coerceIn(0, entries.lastIndex)
            val (frameName, frame) = entries[safeIndex]
            val backdropColor = if (darkBackdrop) Color(0xFF101318) else Color(0xFFE8ECF2)
            val contentColor = if (darkBackdrop) Color.White else Color.Black
            val activePivot = remember(pivotU, pivotV) { AtlasPivot(u = pivotU, v = pivotV) }

            Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(backdropColor)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Spacer(modifier = Modifier.height(46.dp))

                Text(
                    text = "${safeIndex + 1}/${entries.size} \n$frameName \n(${frame.width}x${frame.height}) · ${framingMode.name}",
                    color = contentColor,
                    style = MaterialTheme.typography.titleMedium
                )

                AtlasStage(
                    atlas = state.atlas,
                    frame = frame,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    framingMode = framingMode,
                    pivot = activePivot,
                    anchorNormalized = Offset(0.5f, 0.5f),
                    drawDebugBounds = showBounds,
                    drawPivotCrosshair = showCrosshair && framingMode == AtlasFramingMode.ANCHORED_PIVOT
                )

                if (framingMode == AtlasFramingMode.ANCHORED_PIVOT) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "U ${"%.2f".format(pivotU)}",
                            color = contentColor,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Slider(
                            value = pivotU,
                            onValueChange = { pivotU = it },
                            valueRange = 0f..1f,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "V ${"%.2f".format(pivotV)}",
                            color = contentColor,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Slider(
                            value = pivotV,
                            onValueChange = { pivotV = it },
                            valueRange = 0f..1f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            selectedIndex = if (safeIndex == 0) entries.lastIndex else safeIndex - 1
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text = "Prev")
                    }
                    Button(
                        onClick = {
                            selectedIndex = (safeIndex + 1) % entries.size
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text = "Next")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = framingMode == AtlasFramingMode.FIT_EACH,
                        onClick = { framingMode = AtlasFramingMode.FIT_EACH },
                        label = { Text(text = "Fit") }
                    )
                    FilterChip(
                        selected = framingMode == AtlasFramingMode.UNIFORM_MAX,
                        onClick = { framingMode = AtlasFramingMode.UNIFORM_MAX },
                        label = { Text(text = "Uniform") }
                    )
                    FilterChip(
                        selected = framingMode == AtlasFramingMode.ANCHORED_PIVOT,
                        onClick = { framingMode = AtlasFramingMode.ANCHORED_PIVOT },
                        label = { Text(text = "Pivot") }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = darkBackdrop,
                        onClick = { darkBackdrop = !darkBackdrop },
                        label = { Text(text = if (darkBackdrop) "Dark BG" else "Light BG") }
                    )
                    FilterChip(
                        selected = showBounds,
                        onClick = { showBounds = !showBounds },
                        label = { Text(text = "Bounds") }
                    )
                    FilterChip(
                        selected = showCrosshair,
                        onClick = { showCrosshair = !showCrosshair },
                        enabled = framingMode == AtlasFramingMode.ANCHORED_PIVOT,
                        label = { Text(text = "Crosshair") }
                    )
                }
            }
        }
    }
}