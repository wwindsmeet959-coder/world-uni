package com.varun.obsidian.desktop

import java.util.concurrent.TimeUnit

/** Detects reduced-motion intent from environment or Linux desktop settings. */
object ReducedMotion {
    fun detectSystemPreference(): Boolean {
        if (System.getenv("NIGHT_SHOT_REDUCED_MOTION").let { it == "1" || it.equals("true", true) }) return true
        if (System.getenv("REDUCED_MOTION").let { it == "1" || it.equals("true", true) }) return true
        val desktop = System.getenv("XDG_CURRENT_DESKTOP")?.lowercase().orEmpty()
        return try {
            if (desktop.contains("gnome") || desktop.contains("unity") || desktop.contains("cinnamon") || desktop.contains("mate")) {
                val process = ProcessBuilder("gsettings", "get", "org.gnome.desktop.interface", "enable-animations")
                    .redirectErrorStream(true)
                    .start()
                val finished = process.waitFor(400, TimeUnit.MILLISECONDS)
                if (!finished) {
                    process.destroyForcibly()
                    false
                } else {
                    process.inputStream.bufferedReader().readLine()?.trim() == "false"
                }
            } else false
        } catch (_: Exception) {
            false
        }
    }
}
