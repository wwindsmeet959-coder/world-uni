# Building this independent fork

This archive keeps the supplied Obsidian Music Android source as its starting point. The existing Android UI and feature code have not been redesigned.

## Android local build

Requirements: JDK 17, Android SDK, Android NDK `27.0.12077973`, and CMake `3.22.1`.

```bash
chmod +x ./gradlew
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is written to:

```text
app/build/outputs/apk/debug/
```

## GitHub Actions

The workflow `.github/workflows/android-build.yml` runs on pushes, pull requests, and manual dispatch. It runs unit tests, builds the debug APK, and uploads the APK as the `android-debug-apk` workflow artifact.

The same workflow contains a conditional Linux desktop packaging job. It remains skipped until a real `desktopApp` or `linuxApp` Gradle module is added. This repository currently has no Linux desktop target, so the job does not claim to build one yet.

## Releases and signing

Do not commit signing keys or passwords. Configure release signing secrets in GitHub Actions only after choosing the final application identity and release process. The current workflow intentionally builds a debug APK so it works without private signing credentials.

## Current platform scope

- Android: existing app source retained; CI build configured.
- Linux: not implemented yet; migration status in `docs/CROSS_PLATFORM_STATUS.md`.
- Windows: future target; not implemented yet.
