package com.mangalens.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun FloatingBubbleIcon() {
    Box(
        modifier = Modifier
            .size(50.dp)
            .shadow(10.dp, CircleShape)
            .clip(CircleShape)
            .background(Color(0xE6111114))
            .border(1.5.dp, Color(0xFFF59E0B), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.ZoomIn,
            contentDescription = "Zoom speech bubbles",
            tint = Color(0xFFFAFAFA),
            modifier = Modifier.size(22.dp)
        )
    }
}
