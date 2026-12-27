package com.lebaillyapp.atlaskitpoc.model

/**
 * Represents the parsed metadata contract for a texture atlas (`atlas.json`).
 *
 * @property width Total width of the backing atlas texture in pixels; must be strictly positive.
 * @property height Total height of the backing atlas texture in pixels; must be strictly positive.
 * @property frames Map of sprite names to their corresponding [AtlasFrame] descriptors.
 */
data class AtlasManifest(
    val width: Int,
    val height: Int,
    val frames: Map<String, AtlasFrame>
) {
    init {
        require(width > 0) { "AtlasManifest width must be positive, got $width." }
        require(height > 0) { "AtlasManifest height must be positive, got $height." }
        require(frames.isNotEmpty()) { "AtlasManifest must contain at least one frame." }
        frames.forEach { (name, frame) ->
            require(name.isNotBlank()) { "Atlas frame name must not be blank." }
            require(frame.x + frame.width <= width) {
                "Frame '$name' exceeds atlas width ($width): x=${frame.x}, width=${frame.width}."
            }
            require(frame.y + frame.height <= height) {
                "Frame '$name' exceeds atlas height ($height): y=${frame.y}, height=${frame.height}."
            }
        }
    }

    /** Frames sorted by ascending [AtlasFrame.index] for deterministic iteration. */
    val orderedEntries: List<Pair<String, AtlasFrame>> by lazy {
        frames.entries
            .sortedWith(
                Comparator { left, right ->
                    val byIndex = left.value.index.compareTo(right.value.index)
                    if (byIndex != 0) byIndex else left.key.compareTo(right.key)
                }
            )
            .map { entry -> entry.key to entry.value }
    }

    /**
     * Returns the [AtlasFrame] registered under [name], or `null` if absent.
     */
    fun frameOrNull(name: String): AtlasFrame? = frames[name]

    /**
     * Returns the named frame matching [index], or `null` if no frame uses that index.
     */
    fun entryByIndexOrNull(index: Int): Pair<String, AtlasFrame>? =
        orderedEntries.firstOrNull { it.second.index == index }
}