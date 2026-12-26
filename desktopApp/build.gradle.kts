import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.jaudiotagger)
    implementation(libs.soundlibs.jlayer)
    implementation(libs.soundlibs.mp3spi)
    implementation(libs.soundlibs.vorbisspi)
    implementation(libs.jflac.codec)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

compose.desktop {
    application {
        mainClass = "com.varun.obsidian.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Deb)
            packageName = "night-shot"
            packageVersion = "3.5.4"
            description = "Night Shot — desktop music player (Linux port of Obsidian Music)"
            vendor = "Night Shot contributors"
            modules("java.desktop", "java.logging", "java.xml", "jdk.unsupported")
            linux {
                packageName = "night-shot"
                menuGroup = "AudioVideo"
                appCategory = "AudioVideo"
                shortcut = true
            }
        }
    }
}
