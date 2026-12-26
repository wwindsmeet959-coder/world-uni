package com.varun.obsidian.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.varun.obsidian.theme.ObsidianChrome
import com.varun.obsidian.theme.obsidian
import androidx.compose.material3.MaterialTheme

/**
 * Desktop glass surface matching Night Shot's frosted glass treatment:
 * translucent fill, soft top highlight, hairline light border and gentle elevation.
 * Implemented with Compose/Skia gradients instead of Android Haze bitmap capture.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    tint: Color = MaterialTheme.obsidian.bgSurface.copy(alpha = 0.72f),
    borderAlpha: Float = 0.12f,
    elevation: Dp = 12.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = !ObsidianChrome.lightMode
    val topHighlight = if (dark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.75f)
    val bottomTint = if (dark) Color.White.copy(alpha = 0.02f) else Color.Black.copy(alpha = 0.02f)
    Box(
        modifier = modifier
            .shadow(elevation, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.30f), spotColor = Color.Black.copy(alpha = 0.36f))
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        tint.copy(alpha = (tint.alpha + 0.05f).coerceAtMost(1f)),
                        tint,
                        tint.copy(alpha = (tint.alpha - 0.06f).coerceAtLeast(0f)),
                    )
                )
            )
            .background(Brush.verticalGradient(listOf(topHighlight, Color.Transparent, bottomTint)))
            .border(1.dp, Color.White.copy(alpha = borderAlpha), shape),
        content = content,
    )
}

/** Glass card with the original 16dp token radius. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    content: @Composable BoxScope.() -> Unit,
) = GlassSurface(
    modifier = modifier,
    shape = shape,
    tint = if (!ObsidianChrome.lightMode) Color(0xFF15151B).copy(alpha = 0.64f) else Color.White.copy(alpha = 0.58f),
    borderAlpha = if (!ObsidianChrome.lightMode) 0.10f else 0.55f,
    elevation = 8.dp,
    content = content,
)
