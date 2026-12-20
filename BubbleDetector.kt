package com.mangalens.app.ocr

import android.graphics.Bitmap
import android.graphics.RectF
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.mangalens.app.model.ReadingDirection
import com.mangalens.app.model.SpeechBubble
import kotlinx.coroutines.tasks.await
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Runs 100% on-device Google ML Kit Text Recognition and merges nearby
 * dialogue lines inside the same speech bubble using union-find clustering.
 */
class BubbleDetector {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun detectBubbles(
        bitmap: Bitmap,
        direction: ReadingDirection
    ): List<SpeechBubble> {
        val image = InputImage.fromBitmap(bitmap, 0)
        val visionText = recognizer.process(image).await()

        // 1. Collect raw text line boxes, filtering tiny artifacts & browser chrome chrome text
        val lineBoxes = mutableListOf<RawLine>()
        val minArea = (bitmap.width * bitmap.height) * 0.00018f
        val topChromeCutoff = bitmap.height * 0.06f

        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val box = line.boundingBox ?: continue
                val clean = line.text.trim()
                if (clean.length < 2) continue
                if (box.bottom < topChromeCutoff) continue

                val rect = RectF(box)
                if (rect.width() * rect.height() < minArea) continue

                lineBoxes.add(RawLine(rect, clean))
            }
        }

        if (lineBoxes.isEmpty()) return emptyList()

        // 2. Union-find proximity grouping to merge lines belonging to one speech bubble
        val n = lineBoxes.size
        val parent = IntArray(n) { it }

        fun find(x: Int): Int {
            var cur = x
            while (parent[cur] != cur) {
                parent[cur] = parent[parent[cur]]
                cur = parent[cur]
            }
            return cur
        }

        fun union(a: Int, b: Int) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) parent[rb] = ra
        }

        val maxHorizGap = bitmap.width * 0.055f
        val maxVertGap = bitmap.height * 0.026f

        for (i in 0 until n) {
            for (j in i + 1 until n) {
                val a = lineBoxes[i].rect
                val b = lineBoxes[j].rect
                val dx = max(0f, max(a.left - b.right, b.left - a.right))
                val dy = max(0f, max(a.top - b.bottom, b.top - a.bottom))
                val horizOverlap = min(a.right, b.right) - max(a.left, b.left)

                val avgHeight = (a.height() + b.height()) * 0.5f
                val stackedSameBubble = horizOverlap > -maxHorizGap && dy <= max(maxVertGap, avgHeight * 1.15f)
                val adjacentSameLine = dx <= maxHorizGap && dy <= avgHeight * 0.4f

                if (stackedSameBubble || adjacentSameLine) {
                    union(i, j)
                }
            }
        }

        // 3. Merge clustered lines into padded SpeechBubble bounds
        val clusters = lineBoxes.indices.groupBy { find(it) }
        val padX = bitmap.width * 0.022f
        val padY = bitmap.height * 0.015f

        val rawBubbles = clusters.values.map { indices ->
            val sortedLines = indices.map { lineBoxes[it] }.sortedBy { it.rect.top }
            val merged = RectF(sortedLines.first().rect)
            sortedLines.drop(1).forEach { merged.union(it.rect) }

            merged.inset(-padX, -padY)
            merged.left = merged.left.coerceAtLeast(0f)
            merged.top = merged.top.coerceAtLeast(0f)
            merged.right = merged.right.coerceAtMost(bitmap.width.toFloat())
            merged.bottom = merged.bottom.coerceAtMost(bitmap.height.toFloat())

            SpeechBubble(
                id = 0,
                bounds = merged,
                text = sortedLines.joinToString(" ") { it.text },
                lineCount = sortedLines.size
            )
        }

        // 4. Sort into horizontal reading bands (Top-to-Bottom, then RTL or LTR)
        return sortByReadingOrder(rawBubbles, bitmap.height.toFloat(), direction)
    }

    private fun sortByReadingOrder(
        bubbles: List<SpeechBubble>,
        pageHeight: Float,
        direction: ReadingDirection
    ): List<SpeechBubble> {
        val rowTolerance = pageHeight * 0.14f
        val rows = mutableListOf<MutableList<SpeechBubble>>()

        for (bubble in bubbles.sortedBy { it.bounds.centerY() }) {
            val match = rows.firstOrNull { row ->
                val avgY = row.map { it.bounds.centerY() }.average().toFloat()
                abs(bubble.bounds.centerY() - avgY) <= rowTolerance
            }
            if (match != null) {
                match.add(bubble)
            } else {
                rows.add(mutableListOf(bubble))
            }
        }

        return rows.flatMap { row ->
            when (direction) {
                ReadingDirection.RTL -> row.sortedByDescending { it.bounds.centerX() }
                ReadingDirection.LTR -> row.sortedBy { it.bounds.centerX() }
            }
        }.mapIndexed { index, bubble ->
            bubble.copy(id = index + 1)
        }
    }

    fun close() {
        recognizer.close()
    }

    private data class RawLine(val rect: RectF, val text: String)
}
