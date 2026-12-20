package com.mangalens.app.model

import android.graphics.RectF

enum class ReadingDirection {
    /** Standard Japanese manga order: Right-to-Left, Top-to-Bottom */
    RTL,

    /** Korean manhwa / Western comic order: Left-to-Right, Top-to-Bottom */
    LTR
}

/**
 * Represents a grouped dialogue cluster detected on-device by ML Kit.
 * [bounds] uses pixel coordinates matching the captured screen Bitmap.
 */
data class SpeechBubble(
    val id: Int,
    val bounds: RectF,
    val text: String,
    val lineCount: Int
)
