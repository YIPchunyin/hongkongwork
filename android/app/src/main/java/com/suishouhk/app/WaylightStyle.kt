package com.suishouhk.app

// ScreenBench — Waylight Mist (MIT) · https://screenbench.dev · https://github.com/xintu1314/screenbench
// Mist-blue glass, circular glass buttons and frosted sheets adapted for the MTR screens.

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

internal val WaylightBgTop = Color(0xFFF3F6FA)
internal val WaylightBgMid = Color(0xFFEDF1F7)
internal val WaylightBgBottom = Color(0xFFE8EEF6)
internal val WaylightInk = Color(0xFF1C2432)
internal val WaylightInk2 = Color(0xFF4B586C)
internal val WaylightMuted = Color(0xFF6E7B8F)
internal val WaylightAccent = Color(0xFF4D679B)
internal val WaylightAccentSoft = Color(0xFFE7EEF8)
internal val WaylightGlassTop = Color(0xE8FFFFFF)
internal val WaylightGlassBottom = Color(0xCCF8FAFE)
internal val WaylightWhiteBorder = Color(0xF2FFFFFF)
internal val WaylightShadow = Color(0x24182436)

@Composable
internal fun WaylightBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                listOf(WaylightBgTop, WaylightBgMid, WaylightBgBottom)
            )
        )
    ) {
        Canvas(Modifier.matchParentSize()) {
            val warmCenter = Offset(size.width * 0.82f, size.height * 0.76f)
            val warmRadius = size.width * 0.78f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x66F4DECC), Color(0x00F4DECC)),
                    center = warmCenter,
                    radius = warmRadius
                ),
                radius = warmRadius,
                center = warmCenter
            )
            val coolCenter = Offset(size.width * 0.12f, size.height * 0.12f)
            val coolRadius = size.width * 0.72f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x55D4E0F5), Color(0x00D4E0F5)),
                    center = coolCenter,
                    radius = coolRadius
                ),
                radius = coolRadius,
                center = coolCenter
            )
        }
        content()
    }
}

@Composable
internal fun WaylightGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .shadow(
                elevation = 12.dp,
                shape = shape,
                clip = false,
                ambientColor = WaylightShadow,
                spotColor = WaylightShadow
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(WaylightGlassTop, WaylightGlassBottom)
                )
            )
            .border(1.dp, WaylightWhiteBorder, shape),
        content = content
    )
}

@Composable
internal fun WaylightIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .shadow(
                elevation = 6.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = WaylightShadow,
                spotColor = WaylightShadow
            )
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(WaylightGlassTop, WaylightGlassBottom)
                )
            )
            .border(1.dp, WaylightWhiteBorder, CircleShape)
            .pressClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
