package com.varun.obsidian.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.varun.obsidian.theme.ObsidianTheme
import com.varun.obsidian.theme.obsidian

fun main() = application {
    val reducedMotion = remember { ReducedMotion.detectSystemPreference() }
    var dark by remember { mutableStateOf(true) }
    Window(onCloseRequest = ::exitApplication, title = "Night Shot") {
        ObsidianTheme(darkTheme = dark) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.obsidian.bgCanvas))
            NightShotLaunchOverlay(reducedMotion = reducedMotion)
        }
    }
}
