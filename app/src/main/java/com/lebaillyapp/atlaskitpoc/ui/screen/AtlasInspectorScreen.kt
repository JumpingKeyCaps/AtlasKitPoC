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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lebaillyapp.atlaskitpoc.loader.AtlasLoader
import com.lebaillyapp.atlaskitpoc.loader.LoadedAtlas
import com.lebaillyapp.atlaskitpoc.ui.stage.AtlasStage

private sealed interface AtlasLoadState {
    data object Loading : AtlasLoadState
    data class Ready(val atlas: LoadedAtlas) : AtlasLoadState
    data class Error(val message: String) : AtlasLoadState
}

/**
 * ## Top-level PoC screen that loads the texture atlas from assets and exposes interactive controls around [AtlasStage].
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

            Column(
                modifier = modifier
                    .fillMaxSize()
                    .background(backdropColor)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Spacer(modifier = Modifier.height(46.dp))

                Text(
                    text = "${safeIndex + 1}/${entries.size} \n$frameName \n(${frame.width}x${frame.height})",
                    color = if (darkBackdrop) Color.White else Color.Black,
                    style = MaterialTheme.typography.titleMedium
                )

                AtlasStage(
                    atlas = state.atlas,
                    frame = frame,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    drawDebugBounds = showBounds
                )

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
                        selected = darkBackdrop,
                        onClick = { darkBackdrop = !darkBackdrop },
                        label = { Text(text = if (darkBackdrop) "Dark BG" else "Light BG") }
                    )
                    FilterChip(
                        selected = showBounds,
                        onClick = { showBounds = !showBounds },
                        label = { Text(text = "Bounds") }
                    )
                }
            }
        }
    }
}