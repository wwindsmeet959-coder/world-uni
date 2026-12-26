# Cross-platform status

## Source baseline

This archive currently contains a single Android application module (`:app`) built with Android Gradle Plugin, Kotlin Android, Jetpack Compose, Media3/ExoPlayer, Room, Hilt, and Android native CMake code. It does not currently contain a Compose Multiplatform desktop target, Linux application module, or Windows application module.

## What this fork preparation changes

- Keeps the supplied Android source, assets, UI, navigation, and existing feature implementations as the primary baseline.
- Disables the upstream Obsidian update JSON check and upstream APK download/install paths in `UpdateManager`.
- Removes the root `update.json` file because the upstream updater no longer consumes it.
- Removes the automatic startup update-check call from `MainActivity`.
- Adds `.github/workflows/android-build.yml` to run Android unit tests and build/upload a debug APK.
- Adds a conditional Linux desktop CI job. It activates only after a `desktopApp` or `linuxApp` Gradle module exists and exposes a supported Compose Desktop packaging task.

## Linux and Windows status

Linux and Windows are **not implemented yet**. The Android source cannot be honestly described as a desktop application: Android framework APIs, Media3 services, Android storage APIs, Android notifications, Hilt bindings, and Android-only UI dependencies require deliberate platform separation or desktop equivalents. The conditional Linux CI job is a future build hook, not proof of a working Linux application.

The next engineering milestone is an incremental Compose Multiplatform migration that reuses portable existing composables and design tokens, while retaining Android-specific implementations in the Android source set. Linux playback, filesystem access, MPRIS, notifications, and packaging must be implemented and tested before enabling the Linux CI job. Windows should be added after the shared desktop layer is stable.

## Build Android locally

```bash
chmod +x ./gradlew
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is produced under `app/build/outputs/apk/debug/`.

## Licensing

The original GPL-3.0 license and third-party license notices are retained. This project preparation does not transfer copyright in upstream code; distribute covered derivative works in compliance with GPL-3.0 and all applicable third-party licenses.
