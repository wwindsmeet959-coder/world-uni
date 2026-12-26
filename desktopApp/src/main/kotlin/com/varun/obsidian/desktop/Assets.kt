package com.varun.obsidian.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import java.io.File
import java.nio.file.Files

/** Loads bundled desktop assets from the classpath without touching Android resources. */
object DesktopAssets {
    private val cache = HashMap<String, ByteArray>()

    fun bytes(name: String): ByteArray = synchronized(cache) {
        cache.getOrPut(name) {
            val stream = Thread.currentThread().contextClassLoader?.getResourceAsStream("assets/$name")
                ?: error("Missing desktop asset: assets/$name")
            stream.use { it.readBytes() }
        }
    }

    fun imageBitmap(name: String): ImageBitmap? = runCatching {
        decodeImage(bytes(name))
    }.getOrNull()

    fun decodeImage(data: ByteArray): ImageBitmap =
        org.jetbrains.skia.Image.makeFromEncoded(data).toComposeImageBitmap()

    fun decodeFile(file: File): ImageBitmap? = runCatching {
        if (!file.isFile || file.length() > 40L * 1024 * 1024) return null
        decodeImage(Files.readAllBytes(file.toPath()))
    }.getOrNull()

    /** Launcher icon PNG bytes for the AWT window icon. */
    fun iconBytes(): ByteArray = bytes("night_shot_icon.png")
}
