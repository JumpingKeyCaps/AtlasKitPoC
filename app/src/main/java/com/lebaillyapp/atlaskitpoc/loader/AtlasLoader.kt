package com.lebaillyapp.atlaskitpoc.loader

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.lebaillyapp.atlaskitpoc.model.AtlasFrame
import com.lebaillyapp.atlaskitpoc.model.AtlasManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * # Loaded runtime representation of a texture atlas from Android assets.
 *
 * @property image Decoded [ImageBitmap] preserving source alpha.
 * @property manifest Validated [AtlasManifest] describing frame rectangles.
 */
data class LoadedAtlas(
    val image: ImageBitmap,
    val manifest: AtlasManifest
)

/**
 * # Loads and validates an [AtlasManifest] and its backing [ImageBitmap] from `assets/`.
 *
 * Uses only Android SDK primitives (`JSONObject` and `BitmapFactory`) to avoid
 * third-party serialization dependencies during the PoC.
 */
class AtlasLoader(
    private val context: Context
) {
    /**
     * #### Reads [manifestAssetPath] and [imageAssetPath] off the main thread and returns a [LoadedAtlas].
     *
     * @param manifestAssetPath Relative asset path to `atlas.json`.
     * @param imageAssetPath Relative asset path to `atlas.png`.
     * @throws IllegalArgumentException If the JSON schema or frame bounds are invalid.
     * @throws IllegalStateException If the bitmap cannot be decoded.
     */
    suspend fun load(
        manifestAssetPath: String = "atlas.json",
        imageAssetPath: String = "atlas.png"
    ): LoadedAtlas = withContext(Dispatchers.IO) {
        val manifest = parseManifest(readAssetText(manifestAssetPath))
        val image = decodeImageBitmap(imageAssetPath)

        require(image.width == manifest.width && image.height == manifest.height) {
            "Atlas dimension mismatch: image=${image.width}x${image.height}, " +
                    "manifest=${manifest.width}x${manifest.height}."
        }

        LoadedAtlas(image = image, manifest = manifest)
    }

    private fun readAssetText(assetPath: String): String =
        context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }

    private fun decodeImageBitmap(assetPath: String): ImageBitmap {
        val options = BitmapFactory.Options().apply {
            inScaled = false
        }
        val bitmap = context.assets.open(assetPath).use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        } ?: error("Failed to decode atlas bitmap from assets/$assetPath.")
        return bitmap.asImageBitmap()
    }

    private fun parseManifest(rawJson: String): AtlasManifest {
        val root = JSONObject(rawJson)
        val width = root.optInt("width", -1)
        val height = root.optInt("height", -1)
        val framesObj = root.optJSONObject("frames")
            ?: error("Missing or invalid 'frames' object in atlas manifest.")

        val frames = LinkedHashMap<String, AtlasFrame>(framesObj.length())
        val keys = framesObj.keys()
        while (keys.hasNext()) {
            val name = keys.next()
            val entry = framesObj.optJSONObject(name)
                ?: error("Frame '$name' must be a JSON object.")

            val index = entry.optInt("index", -1)
            val x = entry.optInt("x", -1)
            val y = entry.optInt("y", -1)
            val frameWidth = if (entry.has("width")) entry.optInt("width", -1) else entry.optInt("w", -1)
            val frameHeight = if (entry.has("height")) entry.optInt("height", -1) else entry.optInt("h", -1)

            frames[name] = AtlasFrame(
                index = index,
                x = x,
                y = y,
                width = frameWidth,
                height = frameHeight
            )
        }

        return AtlasManifest(
            width = width,
            height = height,
            frames = frames
        )
    }
}