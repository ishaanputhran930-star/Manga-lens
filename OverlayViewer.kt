package com.mangalens.app.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mangalens.app.model.ReadingDirection
import com.mangalens.app.model.SpeechBubble
import kotlin.math.min

private const val ZOOM_ANIM_MS = 250

@Composable
fun OverlayViewer(
    bitmap: Bitmap,
    bubbles: List<SpeechBubble>,
    readingDirection: ReadingDirection,
    onDismiss: () -> Unit
) {
    var selectedIndex by remember { mutableIntStateOf(-1) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val activeBubble = bubbles.getOrNull(selectedIndex)

    // Compute smooth zoom scale & center offset to make the active bubble comfortably readable
    val targetScale = remember(activeBubble, viewportSize) {
        if (activeBubble == null || viewportSize.width == 0) {
            1f
        } else {
            val sx = (viewportSize.width * 0.78f) / activeBubble.bounds.width().coerceAtLeast(1f)
            val sy = (viewportSize.height * 0.42f) / activeBubble.bounds.height().coerceAtLeast(1f)
            min(sx, sy).coerceIn(1.75f, 3.8f)
        }
    }

    val targetOffsetX = remember(activeBubble, targetScale, viewportSize) {
        if (activeBubble == null || viewportSize.width == 0) 0f
        else (viewportSize.width / 2f - activeBubble.bounds.centerX()) * targetScale
    }

    val targetOffsetY = remember(activeBubble, targetScale, viewportSize) {
        if (activeBubble == null || viewportSize.height == 0) 0f
        else (viewportSize.height / 2f - activeBubble.bounds.centerY()) * targetScale
    }

    val animSpec = tween<Float>(durationMillis = ZOOM_ANIM_MS, easing = FastOutSlowInEasing)
    val scale by animateFloatAsState(targetScale, animSpec, label = "zoomScale")
    val offsetX by animateFloatAsState(targetOffsetX, animSpec, label = "zoomOffsetX")
    val offsetY by animateFloatAsState(targetOffsetY, animSpec, label = "zoomOffsetY")

    fun goNext() {
        if (bubbles.isEmpty()) return
        selectedIndex = if (selectedIndex < 0) 0 else (selectedIndex + 1).coerceAtMost(bubbles.lastIndex)
    }

    fun goPrev() {
        if (bubbles.isEmpty()) return
        selectedIndex = if (selectedIndex <= 0) 0 else selectedIndex - 1
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF509090B))
            .onSizeChanged { viewportSize = it }
    ) {
        // Transformable screenshot layer + detected bubble highlights
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offsetX
                    translationY = offsetY
                }
                .pointerInput(bubbles, selectedIndex) {
                    detectTapGestures { tapOffset ->
                        // Convert tap coordinates from transformed view back to bitmap coordinates
                        val bx = (tapOffset.x - viewportSize.width / 2f - offsetX) / scale + viewportSize.width / 2f
                        val by = (tapOffset.y - viewportSize.height / 2f - offsetY) / scale + viewportSize.height / 2f

                        val hit = bubbles.indexOfFirst { it.bounds.contains(bx, by) }
                        if (hit >= 0) {
                            selectedIndex = hit
                        } else {
                            // Tapping outside any bubble dismisses immediately back to Chrome
                            onDismiss()
                        }
                    }
                }
        ) {
            Image(
                bitmap = imageBitmap,
                contentDescription = "Captured screen",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )

            // Crisp bubble bounding outlines (shown prominently while browsing unzoomed)
            Canvas(modifier = Modifier.fillMaxSize()) {
                bubbles.forEachIndexed { idx, bubble ->
                    val isSelected = idx == selectedIndex
                    val strokeColor = if (isSelected) Color(0xFFF59E0B) else Color(0x99F59E0B)
                    drawRoundRect(
                        color = if (isSelected) Color(0x14F59E0B) else Color(0x1AF59E0B),
                        topLeft = Offset(bubble.bounds.left, bubble.bounds.top),
                        size = Size(bubble.bounds.width(), bubble.bounds.height()),
                        cornerRadius = CornerRadius(18f, 18f)
                    )
                    drawRoundRect(
                        color = strokeColor,
                        topLeft = Offset(bubble.bounds.left, bubble.bounds.top),
                        size = Size(bubble.bounds.width(), bubble.bounds.height()),
                        cornerRadius = CornerRadius(18f, 18f),
                        style = Stroke(width = if (isSelected) 3f else 2.5f)
                    )
                }
            }
        }

        // Invisible left/right side-tap zones when zoomed into a bubble
        if (activeBubble != null) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(0.24f)
                        .fillMaxHeight()
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) {
                            if (readingDirection == ReadingDirection.RTL) goNext() else goPrev()
                        }
                )
                Box(
                    modifier = Modifier
                        .weight(0.52f)
                        .fillMaxHeight()
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { onDismiss() }
                )
                Box(
                    modifier = Modifier
                        .weight(0.24f)
                        .fillMaxHeight()
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) {
                            if (readingDirection == ReadingDirection.RTL) goPrev() else goNext()
                        }
                )
            }
        }

        // Minimal top dismissal bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (activeBubble != null) {
                    "Bubble ${selectedIndex + 1} / ${bubbles.size}"
                } else {
                    "${bubbles.size} bubbles · ${readingDirection.name}"
                },
                color = Color(0xFFE4E4E7),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xE618181B))
                    .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(10.dp))
                    .clickable { onDismiss() }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Back to Chrome",
                    color = Color(0xFFFAFAFA),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Bottom reading-order controls
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            OverlayControlButton(
                label = "Prev",
                enabled = bubbles.isNotEmpty() && selectedIndex > 0,
                onClick = { goPrev() }
            )
            if (activeBubble != null) {
                OverlayControlButton(
                    label = "Full Page",
                    enabled = true,
                    onClick = { selectedIndex = -1 }
                )
            }
            OverlayControlButton(
                label = if (selectedIndex < 0) "Start Zoom" else "Next",
                enabled = bubbles.isNotEmpty() && selectedIndex < bubbles.lastIndex,
                primary = true,
                onClick = { goNext() }
            )
        }
    }
}

@Composable
private fun OverlayControlButton(
    label: String,
    enabled: Boolean,
    primary: Boolean = false,
    onClick: () -> Unit
) {
    val bg = when {
        !enabled -> Color(0x9918181B)
        primary -> Color(0xFFF59E0B)
        else -> Color(0xE618181B)
    }
    val fg = when {
        !enabled -> Color(0x66FFFFFF)
        primary -> Color(0xFF09090B)
        else -> Color(0xFFFAFAFA)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, if (primary) Color.Transparent else Color(0x26FFFFFF), RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
