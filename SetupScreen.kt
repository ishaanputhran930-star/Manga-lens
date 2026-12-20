package com.mangalens.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mangalens.app.model.ReadingDirection

@Composable
fun SetupScreen(
    overlayEnabled: Boolean,
    captureEnabled: Boolean,
    readingDirection: ReadingDirection,
    onToggleOverlay: () -> Unit,
    onToggleCapture: (Boolean) -> Unit,
    onChangeDirection: (ReadingDirection) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF09090B))
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 28.dp)
    ) {
        Text(
            text = "MangaLens",
            color = Color(0xFFFAFAFA),
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Floating speech-bubble zoom for Chrome. 100% on-device—nothing saved or uploaded.",
            color = Color(0xFFA1A1AA),
            fontSize = 14.sp,
            lineHeight = 20.sp
        )

        Spacer(modifier = Modifier.height(32.dp))

        // Permission 1: Overlay Window
        PermissionToggleRow(
            title = "Overlay Permission",
            subtitle = "Draw the floating bubble over Google Chrome",
            checked = overlayEnabled,
            onCheckedChange = { onToggleOverlay() }
        )

        HorizontalDivider(
            color = Color(0x14FFFFFF),
            modifier = Modifier.padding(vertical = 18.dp)
        )

        // Permission 2: Screen Capture (MediaProjection)
        PermissionToggleRow(
            title = "Screen Capture",
            subtitle = "Capture the current screen in RAM on tap",
            checked = captureEnabled,
            enabled = overlayEnabled,
            onCheckedChange = onToggleCapture
        )

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "Reading Order",
            color = Color(0xFFE4E4E7),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF18181B))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DirectionOption(
                label = "RTL · Manga",
                selected = readingDirection == ReadingDirection.RTL,
                modifier = Modifier.weight(1f),
                onClick = { onChangeDirection(ReadingDirection.RTL) }
            )
            DirectionOption(
                label = "LTR · Manhwa",
                selected = readingDirection == ReadingDirection.LTR,
                modifier = Modifier.weight(1f),
                onClick = { onChangeDirection(ReadingDirection.LTR) }
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Text(
            text = if (overlayEnabled && captureEnabled) {
                "Ready — switch back to Chrome and tap the edge bubble."
            } else {
                "Enable both toggles above to launch the floating reader button."
            },
            color = Color(0xFF71717A),
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
    }
}

@Composable
private fun PermissionToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(
                text = title,
                color = if (enabled) Color(0xFFFAFAFA) else Color(0xFF71717A),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                color = Color(0xFF71717A),
                fontSize = 13.sp
            )
        }

        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF09090B),
                checkedTrackColor = Color(0xFFF59E0B),
                uncheckedThumbColor = Color(0xFFA1A1AA),
                uncheckedTrackColor = Color(0xFF27272A)
            )
        )
    }
}

@Composable
private fun DirectionOption(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) Color(0xFF27272A) else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) Color(0x26FFFFFF) else Color.Transparent,
                shape = RoundedCornerShape(9.dp)
            )
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFFFAFAFA) else Color(0xFF71717A),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
