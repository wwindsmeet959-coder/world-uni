# Independent fork preparation notes

- The supplied source archive remains the primary application baseline.
- Existing UI and feature source files have intentionally not been redesigned or replaced.
- The upstream automatic update endpoint, automatic startup check, updater download path, and APK installation entry points are disabled.
- The original update manifest has been removed from the root because it is no longer used.
- Android CI is provided in `.github/workflows/android-build.yml`.
- Linux and Windows desktop applications are not yet implemented; see `docs/CROSS_PLATFORM_STATUS.md`.
- GPL-3.0 and third-party license notices are preserved.

No new app name, package ID, developer identity, signing key, or repository URL was invented. Set these only after the maintainer supplies the final values.

## Night Shot branding update

- Android launcher/display name: **Night Shot**.
- Replaced the Android launcher icon assets with the new glassy moon/equalizer artwork.
- Added a short Compose glass launch identity animation over the existing app UI; it fades away automatically and does not replace or redesign the existing screens.
- The Android namespace/application ID remain `com.varun.obsidian` for now to avoid an unrequested package-identity migration. Existing internal Kotlin package names and upstream attribution are retained.
