# Night Shot — Linux Desktop Porting Audit (Milestone 1)

Date: 2026-12-26
Baseline: `Obsidian-Music-main` / `com.varun.obsidian` 3.5.4 (versionCode 18), commit `9599316`
Scope: read-only audit of the existing Android project before any code change.

## 1. Executive summary

Night Shot is a single-module Android application (`:app`) built with Jetpack Compose
(Material 3), Kotlin, Media3/ExoPlayer, Room, Hilt and a small native FLAC codec. The source
tree contains **375 Kotlin files / ~152,300 lines**, of which **178 files have no Android,
AndroidX, Hilt, Room, Media3, Coil or Haze imports** and are portable Kotlin/JVM logic in
principle. The remaining **197 files** are Android-bound (screens, Activities, Services,
ViewModels using Hilt, Room data layer, Android resource lookups, Haze glass, MediaStore).

The visual identity is fully specified by a small set of pure-Kotlin design token files
(`Color.kt`, `Type.kt`, `Shape.kt`, `Motion.kt`, `AnimationTokens.kt`, `ObsidianChrome.kt`)
plus the original font (`obsidian_sans.ttf`) and launch artwork. The safest Linux port
strategy is therefore:

1. Keep `:app` (Android) compiling and functionally unchanged.
2. Add a new **`:desktopApp`** Compose Multiplatform (JVM/Linux) module.
3. Reproduce the original design tokens, typography, glass surfaces, navigation structure,
   component hierarchy and launch animation faithfully in `:desktopApp`, using the original
   assets (font, launch art, vector drawables converted to Compose `ImageVector`s).
4. Provide real desktop implementations for playback, library scanning, metadata/artwork,
   playlists, favorites, search, lyrics, settings persistence, queue, keyboard/mouse input,
   window resizing and shutdown state restoration.
5. Make layout genuinely desktop-adaptive (compact / normal / large breakpoints, sidebar or
   navigation rail, bounded columns, no stretched mobile UI).
6. Package as a native Linux app (`.deb`, AppImage where practical, Arch `PKGBUILD`) and
   verify Linux builds in GitHub Actions while retaining the existing Android CI job.

The audit below records what exists, what is reusable, what is Android-only, and the
replacement plan for each blocker.

## 2. Repository and build baseline

- Module list: `settings.gradle.kts` includes only `:app`.
- Gradle: wrapper 8.13, AGP 8.9.1, Kotlin 2.0.20, Compose compiler plugin 2.0.20,
  KSP 2.0.20-1.0.25, Hilt 2.51.1.
- Android: compileSdk 36, minSdk 24, targetSdk 35, JDK 17, NDK 27.0.12077973, CMake 3.22.1.
- Compose: AndroidX Compose BOM 2026.03.01, Material 3, Material Icons Extended,
  Cupertino Compose 0.1.0-alpha04, Haze 1.6.0.
- Media/network: Media3 1.10.1 (ExoPlayer, HLS, DASH, Session, UI, OkHttp datasource),
  OkHttp 4.12.0, Retrofit 2.9.0, Kotlinx Serialization JSON 1.7.3, Jsoup 1.18.1,
  PipePipeExtractor / BravePipeExtractor (JitPack).
- Data: Room 2.6.1 (KSP), DataStore/SharedPreferences, Paging 3.3.0, WorkManager 2.9.0.
- Existing CI: `.github/workflows/android-build.yml` builds and uploads the debug APK and
  contains a conditional Linux job that activates only when `desktopApp/` or `linuxApp/`
  exists.
- Existing tests: 131 unit/instrumented test source files under `app/src/test` and
  `app/src/androidTest`.
- Existing docs: `docs/CROSS_PLATFORM_STATUS.md` states Linux/Windows are not implemented.

## 3. Package architecture (Android baseline)

Top-level package `com.varun.obsidian`:

| Package | Responsibility | Desktop relevance |
| --- | --- | --- |
| `theme/` | Color palette, typography, shapes, motion tokens, chrome state | **High** — 6 of 7 files pure Kotlin; direct port |
| `core/components/` | 40+ shared UI components (bottom dock, sliders, track rows, cards, dialogs, buttons, loaders, transitions) | **High** — visual language and interaction patterns; selectively portable |
| `core/ui/` | Frosted glass / liquid glass / backdrop wrappers (Haze + Android bitmap capture) | Medium — replace Android blur backend with desktop glass implementation |
| `core/data/` | Room entities/DAOs, repositories, lyrics sources, artwork helpers | Medium — data models portable, Room/Android-specific persistence replaced |
| `core/playback/` | Playback controller, Media3 service, crossfade/automix/transition planners, analysis store | Medium — planner/timing logic portable; ExoPlayer service replaced |
| `core/music/` | Local scanner, LRC/KRC parsers, lyric line lookup, mood categories, search models | **High** — parsers/models portable; MediaStore scanner replaced with filesystem walker |
| `core/audio/` | DSP engine, loudness contour, audio utilities | Medium — DSP math portable; native codec integration desktop-specific |
| `core/sources/` | Online metadata/stream sources (YouTube Innertube, addons, JioSaavn, Monochrome, music sources) | Low priority for offline Linux v1 — network optional, keep architecture open |
| `core/network/`, `core/download/`, `core/updater/`, `core/shows/` | Online integrations, tag writer, updater | Low/Medium — AudioTagWriter and tag logic portable JVM |
| `features/home/` | Home shelves, hero section, categories, animated wordmark/logo | **High** — recreate structure with local library data |
| `features/library/` | Library tabs (Playlists / Folders / Downloads), local folders, import dialogs | **High** — adapt to desktop filesystem and playlists |
| `features/search/` | Search bar, filter tabs, history, voice search, browse categories | **High** — voice search Android-only; keyboard-first desktop search |
| `features/player/` | Full player, lyrics views (kinetic/timeline/dynamic/fluid), queue, artwork | **High** — core desktop experience; needs desktop layout adaptation |
| `features/profile/` | Profile + settings categories, appearance, playback, audio quality, integrations | **High** — settings organization must match original; Android-only rows replaced |
| `features/equalizer/` | Equalizer screen and band controls | Medium — include if DSP backend is implemented; otherwise honest placeholder |
| `features/onboarding/` | Onboarding flow | Medium — can be adapted to first-run folder selection |
| `features/history/`, `features/artist/`, `features/album/`, `features/playlist/`, `features/category/`, `features/discovery/`, `features/auth/`, `features/sources/`, `features/supporters/`, `features/widget/` | Secondary screens and integrations | Selective |

- `MainActivity.kt` hosts the full `ObsidianApp` composable: navigation state, bottom
  dock + morphing mini player, startup update check (already disabled), and
  `NightShotLaunchOverlay()`.
- Android-only entry points/services include `ObsidianPlaybackService.kt` (Media3
  `MediaSessionService`), `MusicService.kt`, WorkManager workers, Receivers and widgets.

## 4. Design system inventory (must be preserved)

### 4.1 Color tokens (`theme/Color.kt`, `theme/Theme.kt`)

Dark palette (default):
- Canvas `#0B0B0F`, surface `#15151B`, elevated surface `#202028`
- Primary text `#F5F5F8`, secondary `#BCBEC8`, tertiary `#9E9FAB`
- Accent `#B8B8FF`, muted accent `#2E2D55`, on-accent `#191946`, outline `#383842`

Light palette:
- Canvas `#FFFFFF`, surface `#F6F6F8`, elevated `#EEEEF2`
- Primary text `#1C1D20`, secondary `#50535D`, tertiary `#626772`
- Accent `#494BB8`, muted accent `#E6E6FA`, on-accent `#FFFFFF`, outline `#D5D6DE`

Additional palette constants: `MoltenOrange #AEA69B`, category gradients A–F, semantic
success/error/live colors, player gradient `#121212 → #000000`.

`ObsidianChrome` (internal object) derives chrome colors from the active light/dark mode,
including dock selection colors, pill surface (`#08080A` dark), pill borders, button
colors and `detailWash` blends. It uses a mutable `lightMode` global state, which is
portable, but it is currently toggled from Android code.

### 4.2 Typography (`theme/Type.kt`)

Single family: `obsidian_sans.ttf` registered at Normal/Medium/SemiBold/Bold/Black.
Roles (size / line / weight / tracking):
- display/headline large 28/36 Bold -0.5sp; headline medium 28/36 Bold; small 20/28 SemiBold
- title large 20/28 SemiBold; medium 16/20 Medium; small 15/20 Medium
- body large 16/24 Medium; medium 15/20 Medium; small 13/16 Normal
- label large 15/20 Medium; medium 13/16 Medium; small 13/16 Normal
- Additional font resources exist (`obsidian_display_*`, `obsidian_rounded*`) but the app
  typography uses `obsidian_sans.ttf` for all roles.

### 4.3 Shapes, spacing and layout metrics (`theme/Shape.kt`, `theme/Theme.kt`)

- Shapes: extraSmall 8dp, small 16dp, medium 24dp, large 32dp, pill 999dp.
- `ObsidianLayout`: inset 16dp, gutter 8dp, section 24dp, row 8dp, touch 48dp,
  artwork radius small 8dp / large 12dp, pill 24dp, tab rail 56dp, mini player height 60dp,
  player art 40dp, progress 2dp, compact height 58dp.
- Motion: `ObsidianMotion` springs (snap/bouncy/smooth/gentle), tweens 150/250/350/400ms,
  stagger 30ms max 300ms, screen enter 320ms / exit 280ms, player enter 380ms / exit 320ms.
  `AnimationTokens`: jelly spring (0.55/300), soft spring (0.75/400), snappy spring
  (0.65/600), standard 550ms, fast 300ms, card radius 26dp, tap squish 0.92.

### 4.4 Glass and surfaces

- `core/ui/FrostedGlassBox.kt`, `FrostedLiquidGlass.kt`, `Backdrop.kt` rely on Android/Haze
  (`HazeState`, `asAndroidBitmap`, `LocalView`). Visual intent: translucent dark/light glass
  cards with subtle gradient borders, highlights, blur/backdrop and soft shadows.
- Desktop replacement: Compose `Modifier.graphicsLayer` + layered translucent brushes,
  radial/linear highlight gradients, soft drop shadow (no Android bitmap capture). Blur can
  be approximated with Skia `BlurEffect`/`RenderEffect` where available or layered glass
  gradients for performance on integrated GPUs. Keep the same corner radii, border opacity
  and highlight treatment.

### 4.5 Launch animation (`MainActivity.kt` `NightShotLaunchOverlay`)

- Overlay sits above the app without delaying it; duration ~1180 ms.
- Background radial gradient `#17264B → #080D1B → #05070D`.
- Centered 264dp glass card radius 38dp containing `night_shot_launch_art.webp` and
  "NIGHT SHOT" wordmark, fade/scale/glow motion.
- Desktop port must reproduce this animation faithfully and honor reduced motion
  (skip or shorten animation when OS/app reduced-motion preference is set).

## 5. Screen-by-screen UI audit

- **Main navigation & dock (`MainActivity.kt`, `BottomNavigationBar.kt` 1257 LOC):**
  home/library/search/profile destinations; floating pill dock with liquid selection pill
  and morphing mini player; full-screen player expands from the mini player with a shared
  morph transition.
- **Home (`HomeScreen.kt` 2051 LOC):** wordmark header, animated logo, hero shelf with
  large cards, standard shelves, category gradient cards, loading skeletons.
- **Library (`LibraryScreen.kt` 2253 LOC):** segmented pill header (Playlists / Folders),
  create/rename/delete dialogs, playlist rows/composite covers, local folder rows, liked
  songs entry, history entry, import dialogs, downloads tab (Android-specific).
- **Search (`SearchScreen.kt` 2137 LOC):** rounded search field, back/clear, filter tabs,
  recent search history, idle browse/mood category grid, live results with track action rows,
  swipe-to-queue, voice search (Android permission flow).
- **Profile/Settings (`ProfileScreen.kt` 3486 LOC):** account card, settings categories
  (Playback, Audio Quality, Native Lossless, Downloads, Appearance, etc.), grouped settings
  rows with circular icon backgrounds (`#262833` dark / `#EDE8DF` light), switches,
  dialogs, legal/about links.
- **Player (`PlayerScreen.kt` 12617 LOC, `UnifiedPlayerOverlay.kt`):** full-screen player
  with large artwork, dynamic background wash, track info, seek/controls, shuffle/repeat,
  queue sheet with drag-to-reorder and swipe-to-remove, lyrics modes (standard, kinetic,
  timeline, fluid), sleep timer, favorite action, gesture drag-to-dismiss (mobile; replaced
  by window/mini-player behavior on desktop).
- **Equalizer (`EqualizerScreen.kt` 2027 LOC):** band sliders and presets using Android
  audio effects; desktop port can implement its own DSP bands or clearly mark unsupported.
- **History/Artist/Album/Playlist/Category/Discovery/Onboarding:** list/detail screens
  using the same shared components, glass cards, artwork and typography.

## 6. Reuse classification

Automated import scan of 375 Kotlin files:

- **Pure Kotlin files (no Android/AndroidX/Hilt/Room/Media3/Coil/Haze import): 178**
  - `theme/` 6 files (`Color`, `Type` except R.font, `Shape`, `Motion`, `AnimationTokens`,
    `ObsidianChrome`; `Type.kt` only needs its font resource swapped for desktop resource)
  - `core/music/` 11 (LRC/KRC parsers, lyric lookup, mood categories, search models,
    import reconciliation, folder models)
  - `core/data/lyrics/` 24 and `features/player/lyrics/*` models/parsers/animators
    (kinetic, timeline, dynamic, fluid lyrics)
  - `core/playback/` 8 (transition planner/policy, automix planner, analysis store)
  - `core/audio/dsp/` 11 (DSP/loudness math)
  - `features/player/fluid/` 20+ (animation/canvas/parser/models)
  - `core/components/` 14 pure components (e.g. `ObsidianDurationSlider`,
    `ElasticOverscroll`, `LiquidPillMotion`)
  - `core/sources/` 7+, `core/network/` 2, `core/download/AudioTagWriter.kt` (tag writing)
- **Android-bound files: 197** — include all Hilt ViewModels, `MainActivity`,
  `PlayerScreen.kt` (Android/Compose UI + painterResource + shared-element imports),
  `MusicService`, `ObsidianPlaybackService`, Room entities/DAOs, SharedPreferences manager,
  MediaStore scanner, Haze wrappers, Android-only permission flows.

Portable code is reused by copying the minimal pure files into `desktopApp` (or a future
shared JVM module) with package references preserved, rather than rewriting parsers or
planners. Android source remains untouched so Android behavior cannot regress.

## 7. Android-only blockers and desktop replacements

| Android dependency | Where used | Linux/desktop replacement |
| --- | --- | --- |
| `Activity`, window/insets APIs (`Theme.kt`) | theme setup, status bars | No-op desktop theme wrapper; `Window` handling in Compose Desktop |
| `R.font` / `R.drawable` / `painterResource` | `Type.kt`, components, launch art | Compose Multiplatform resources (`Res.font`, `Res.drawable`) or classpath assets loaded as `Font`/`Painter` |
| Haze backdrop, `LocalView`, `asAndroidBitmap` | frosted/liquid glass | Desktop glass composables (layered gradients, translucent borders, optional Skia blur) |
| Media3 ExoPlayer + `MediaSessionService` | playback | Desktop `AudioEngine` using JVM Sound API + pure-Java codecs (MP3/JLayer, OGG/Vorbis, FLAC) or GStreamer/FFmpeg; coroutine state flows; optional MPRIS later |
| Room + KSP | playlists, tracks, history, search history, downloads | JSON/persistence store under `~/.config/night-shot/` with atomic writes; in-memory flows |
| SharedPreferences | `UserPreferencesManager` | Settings repository writing JSON in XDG config dir |
| Hilt/Dagger + ViewModels | every screen | Plain Kotlin state holders/view models with coroutine scopes; manual dependency container |
| MediaStore / SAF `DocumentFile` | local library scanner, folder picker | `java.nio.file` recursive walker + native file chooser (`JFileChooser` or AWT `FileDialog`) and folder selection; playlist import via file chooser |
| Coil Android `LocalContext` | artwork loading | Desktop image loader (`ImageIO`/Skia + memory/disk LRU cache, background decoding) |
| Android audio effects | equalizer | Desktop DSP implementation (if implemented) or unsupported state |
| Voice search / permissions / haptics / notifications / widgets | search, feedback | Omit or replace with desktop equivalents (haptics no-op, keyboard shortcuts, notifications optional) |
| WorkManager / updater / auth / network sources | background jobs, YouTube login | Out of scope for offline v1; desktop settings can list integrations as unavailable |
| Cupertino Compose | dialogs/adaptive controls | Compose Material 3 equivalents with original styling |
| Native FLAC CMake | lossless decoder | Pure-Java FLAC decoder or FFmpeg/VLC backend |

## 8. Desktop functionality plan

- **Audio engine:** `AudioEngine` abstraction (play/pause/next/previous/seek/volume,
  shuffle/repeat, queue, position/duration/state flows). Decode via JVM Sound API with
  pure-Java SPI codecs for MP3/OGG/FLAC/WAV (dependencies verified during implementation).
  Non-UI thread decode; graceful error handling for unsupported files.
- **Library scan:** user picks one or more music folders; recursive scan on
  `Dispatchers.IO` with progress; supports mp3/flac/ogg/opus/wav/m4a where metadata can be
  parsed; batch emit to UI via `StateFlow`; cancelable. Metadata via `jaudiotagger` (tags,
  duration, embedded artwork); fallback to filename/folder and sidecar cover images
  (`cover.jpg`, `folder.jpg`, etc.).
- **Artwork cache:** disk cache under `~/.cache/night-shot/artwork`, bounded memory LRU,
  asynchronous decoding, placeholder music artwork in original style.
- **Playlists/favorites:** create/rename/delete playlists, add/remove tracks, favorite/liked
  songs, persisted across restarts; playlist cover composed from artwork squares like
  original `CompositePlaylistCover`.
- **Search:** instant search across title/artist/album/folder, filter tabs
  (All/Songs/Artists/Albums/Playlists), keyboard focus, search history persisted.
- **Lyrics:** load sidecar `.lrc`/`.krc` files next to audio or embedded lyrics; reuse
  original `LrcParser`; synchronized display with active-line highlight in player.
- **Settings:** original settings organization retained (Playback, Audio Quality,
  Appearance, Library, About); working controls: theme toggle (dark/light matching original
  palettes), reduced motion, launch animation toggle, crossfade/toggle where meaningful,
  music folders management, volume, about/licenses. Android-only rows are shown accurately
  as desktop-appropriate options or removed rather than faked.
- **State restoration/shutdown:** persist current track, position, queue, shuffle/repeat,
  volume, active tab, window size/position, settings; restore on launch; flush on window
  close.
- **Keyboard/mouse:** Space play/pause, arrows seek/volume, Ctrl/Cmd+F search,
  Ctrl+O add folder, Ctrl+1..4 navigation, Esc close overlays, media keys where delivered;
  hover states, tooltips, context menus, scrollbars, clickable rows/cards.
- **Desktop adaptive layout:** breakpoints compact (<840dp: bottom dock / compact sidebar),
  normal (840–1280dp: navigation rail + content), large (>=1280dp: full sidebar + bounded
  content width, multi-column grids, player side panel layout where appropriate). No
  upscaling or stretching of mobile composition; sizes use dp/sp naturally and Compose
  Desktop handles display density/DPI scaling.
- **Launch animation:** faithful Night Shot radial gradient + glass card + launch art +
  wordmark 1180ms animation; skipped/shortened when reduced motion is enabled.
- **Performance:** lazy lists/grids (`LazyColumn`/`LazyVerticalGrid`), cached artwork
  bitmaps, background scanning/decoding with bounded parallelism, no disk I/O on UI thread,
  lightweight glass effects.

## 9. Packaging and CI plan

- `desktopApp` built with Compose Multiplatform Desktop (`org.jetbrains.compose`).
- Native distributions configured for Linux (package name `night-shot`, `.deb` output).
- AppImage: custom Gradle task / CI step using appimagetool when available, plus tar.gz
  distribution fallback; existing workflow accepts `.deb`/AppImage/tar.gz.
- Arch packaging: `packaging/arch/PKGBUILD` building from the release tarball/source and
  installing the app launcher, icons and desktop entry into `/usr`.
- Desktop entry (`night-shot.desktop`), icons from original mipmaps/launch art.
- GitHub Actions: keep `android-build.yml` Android job unchanged; enable Linux job to run
  desktop tests + `packageReleaseDeb` (+ AppImage/tar task) and upload artifacts.
- Keep `LICENSE` (GPL-3.0) and `THIRD_PARTY_LICENSES.md`; add desktop dependency notices as
  needed.

## 10. Risks and mitigations

| Risk | Mitigation |
| --- | --- |
| Android build breaks due to Gradle/settings changes | Keep `:app` module, plugins and source untouched; only add module include/catalog entries; verify Android CI on push |
| Huge existing screens not directly compilable on desktop | Port visual structure/composition and necessary components deliberately; keep original Android files untouched |
| No local Android SDK/display in dev environment | Local JDK 17 + Gradle available for `:desktopApp` compile/unit tests; Android + Linux package builds verified by GitHub Actions |
| Codec coverage/audio device variation on Linux | Pure-JVM Sound API + SPI codecs; fallback clear error state; optional FFmpeg/GStreamer backend can be added behind `AudioEngine` |
| Audio device unavailable on headless CI | Unit tests avoid opening audio device; playback engine testable with fake sink |
| Time/scope of 152k LOC | Prioritize faithful shell/theme/player/library/search/settings + real functionality; reuse pure parsers/planners; do not fake features |
| High-DPI/graphics memory | Lazy layouts, bitmap LRU, bounded decode sizes, avoid heavy blur; Skiko handles DPI scaling |

## 11. Milestones

1. **M1 — Audit:** this document; clean repo; Android CI intact.
2. **M2 — Desktop scaffold + design system:** `:desktopApp` module builds; original theme
   tokens/typography/font/shapes/motion and desktop glass primitives ported; launch
   animation implemented with reduced-motion support.
3. **M3 — App shell + adaptive navigation:** window, sidebar/rail/bottom dock breakpoints,
   high-DPI, route structure, keyboard shortcuts, persistent window/settings skeleton.
4. **M4 — Audio playback engine:** play/pause/next/prev/seek/volume, shuffle/repeat, queue,
   position updates, error handling; unit tests for queue/engine state.
5. **M5 — Local library:** native folder chooser, recursive scan, metadata/artwork,
   persistence, library screen (songs/albums/artists/folders), favorites.
6. **M6 — Home, Search, Playlists:** original-styled home shelves from library, search with
   filters/history, playlist create/rename/delete/add, composite covers.
7. **M7 — Player overlay + lyrics + queue:** mini player, full player with original
   controls/seek/artwork wash, queue reorder/remove, synchronized lyrics via LRC parser.
8. **M8 — Settings, state restoration, interactions:** original settings organization,
   theme switch, reduced motion, folder management, state persistence/restore on shutdown,
   mouse/keyboard polish, launch animation integration.
9. **M9 — Packaging + CI:** Linux `.deb`, AppImage/tar.gz, Arch `PKGBUILD`, desktop entry,
   icons, GitHub Actions Linux build & artifacts, docs update, final verification and push.

## 12. Non-negotiable constraints

- Do not redesign or replace the Night Shot visual language; preserve palette, typography,
  glass treatment, gradients, icons, cards, navigation, player and launch animation.
- Do not stretch the Android phone UI onto desktop; use real adaptive layouts.
- Do not break or delete existing Android source/features; keep `:app` buildable.
- Never modify or delete the attached source archive.
- No unverified claims: every milestone must be backed by actual build/test evidence.
