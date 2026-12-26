package com.varun.obsidian.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.sp

/** Original Night Shot typeface loaded from desktop classpath resources. */
private val obsidianSansData: ByteArray by lazy {
    val stream = Thread.currentThread().contextClassLoader?.getResourceAsStream("assets/obsidian_sans.ttf")
        ?: error("Missing desktop asset assets/obsidian_sans.ttf")
    stream.use { it.readBytes() }
}

// One app font. Different roles use size and weight, not a different font family.
val ObsidianSansFontFamily = FontFamily(
    Font(identity = "obsidian_sans_regular", data = obsidianSansData, weight = FontWeight.Normal, style = FontStyle.Normal),
    Font(identity = "obsidian_sans_medium", data = obsidianSansData, weight = FontWeight.Medium, style = FontStyle.Normal),
    Font(identity = "obsidian_sans_semibold", data = obsidianSansData, weight = FontWeight.SemiBold, style = FontStyle.Normal),
    Font(identity = "obsidian_sans_bold", data = obsidianSansData, weight = FontWeight.Bold, style = FontStyle.Normal),
    Font(identity = "obsidian_sans_black", data = obsidianSansData, weight = FontWeight.Black, style = FontStyle.Normal),
)
val ObsidianRoundedFontFamily = ObsidianSansFontFamily
val ObsidianDisplayFontFamily = ObsidianSansFontFamily
val SectionHeadingFontFamily = ObsidianSansFontFamily
val DisplayFontFamily = ObsidianSansFontFamily
val BodyFontFamily = ObsidianSansFontFamily

private fun appStyle(size: Int, line: Int, weight: FontWeight, tracking: Float = 0f) = TextStyle(
    fontFamily = ObsidianSansFontFamily, fontSize = size.sp, lineHeight = line.sp,
    fontWeight = weight, letterSpacing = tracking.sp
)

val ObsidianTypography = Typography(
    displayLarge = appStyle(28, 36, FontWeight.Bold, -0.5f),
    displayMedium = appStyle(28, 36, FontWeight.Bold, -0.5f),
    displaySmall = appStyle(28, 36, FontWeight.Bold, -0.5f),
    headlineLarge = appStyle(28, 36, FontWeight.Bold, -0.5f),
    headlineMedium = appStyle(28, 36, FontWeight.Bold, -0.5f),
    headlineSmall = appStyle(20, 28, FontWeight.SemiBold),
    titleLarge = appStyle(20, 28, FontWeight.SemiBold),
    titleMedium = appStyle(16, 20, FontWeight.Medium),
    titleSmall = appStyle(15, 20, FontWeight.Medium),
    bodyLarge = appStyle(16, 24, FontWeight.Medium),
    bodyMedium = appStyle(15, 20, FontWeight.Medium),
    bodySmall = appStyle(13, 16, FontWeight.Normal),
    labelLarge = appStyle(15, 20, FontWeight.Medium),
    labelMedium = appStyle(13, 16, FontWeight.Medium),
    labelSmall = appStyle(13, 16, FontWeight.Normal),
)
