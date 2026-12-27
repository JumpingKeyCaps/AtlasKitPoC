package com.lebaillyapp.atlaskitpoc.model

import androidx.compose.ui.geometry.Offset

/**
 * ## Defines a normalized anchor point inside an [AtlasFrame] used for pivot-locked rendering.
 *
 * Coordinates are expressed in `[0f, 1f]` relative to the frame's own bounds, where
 * `(0.5f, 0.5f)` represents the geometric center.
 *
 * @property u Horizontal normalized pivot coordinate within `[0f, 1f]`.
 * @property v Vertical normalized pivot coordinate within `[0f, 1f]`.
 */
data class AtlasPivot(
    val u: Float = 0.5f,
    val v: Float = 0.5f
) {
    init {
        require(u in 0f..1f) { "AtlasPivot u must be within [0f, 1f], got $u." }
        require(v in 0f..1f) { "AtlasPivot v must be within [0f, 1f], got $v." }
    }

    /**
     * Converts this normalized pivot into pixel coordinates relative to [frame].
     */
    fun toFrameOffset(frame: AtlasFrame): Offset =
        Offset(
            x = frame.width * u,
            y = frame.height * v
        )

    companion object {
        /** Centered anchor default. */
        val Center: AtlasPivot = AtlasPivot(u = 0.5f, v = 0.5f)
    }
}