package com.varun.obsidian.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay

/**
 * Faithful desktop port of Night Shot's one-shot glass identity animation.
 * Sits above the live app without delaying it. Honors reduced motion by
 * removing scale motion and shortening the overlay.
 */
@Composable
fun NightShotLaunchOverlay(reducedMotion: Boolean = false) {
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(reducedMotion) {
        delay(if (reducedMotion) 650 else 1180)
        visible = false
    }
    val launchArt = remember { DesktopAssets.imageBitmap("night_shot_launch_art.webp") }
    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.fillMaxSize().zIndex(1000f),
        enter = if (reducedMotion) {
            fadeIn(animationSpec = tween(180))
        } else {
            fadeIn(animationSpec = tween(180)) + scaleIn(initialScale = 0.965f, animationSpec = tween(420, easing = FastOutSlowInEasing))
        },
        exit = if (reducedMotion) {
            fadeOut(animationSpec = tween(280))
        } else {
            fadeOut(animationSpec = tween(420)) + scaleOut(targetScale = 1.035f, animationSpec = tween(420, easing = FastOutSlowInEasing))
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF17264B), Color(0xF6080D1B), Color(0xFF05070D)),
                        radius = 1050f,
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .size(264.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(38.dp)),
                shape = RoundedCornerShape(38.dp),
                color = Color.White.copy(alpha = 0.055f),
                shadowElevation = 28.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (launchArt != null) {
                        Image(
                            painter = BitmapPainter(launchArt),
                            contentDescription = null,
                            modifier = Modifier.size(226.dp),
                            contentScale = ContentScale.Fit,
                        )
                    }
                }
            }
            Text(
                text = "NIGHT SHOT",
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 350.dp),
                color = Color.White.copy(alpha = 0.94f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 4.sp,
            )
        }
    }
}
