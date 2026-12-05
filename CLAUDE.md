# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project status

Offline Android media player (audio + video) for a standalone car head unit. Phase 00 (foundation + device spike), Phase 01 (playback core), Phase 02 (storage + library), Phase 03 (player screens + Home), Phase 04 (favorites/playlists/history/folders/file manager) and Phase 05 (car integration: driving mode, theme, screen saver, boot) are implemented in `app/`; Phase 06 not started. None has been verified on the real head unit yet. The user communicates in Vietnamese; docs are in Vietnamese.

- `docs/09-DEVICE-REPORT.md` — results of the on-car spike (storage/SAF/codec/keys/ACC). Phase 01+ design choices (storage adapter, LibVLC or not, boot handling) depend on it; check it before starting those phases.

- `docs/01..07-*.md` — the V1.0 baseline: functional spec (requirement IDs ST/ML/PB/PQ/FV/PL/FM/AR/CAR with P0/P1/P2 priority), UI/UX, architecture, DB schema, roadmap (Phase 00–06), test plan (T01–T26), changelog.
- `docs/08-IMPLEMENTATION-PLAN.md` — task breakdown per phase (`Pxx-yy` IDs) and the **resolved mockup-vs-spec decisions** (D1–D4 confirmed by user, A1–A9 architect defaults). Read section 1–2 before building any screen.
- `design_UI/*.png` — high-fidelity screen mockups (1920×1080 landscape, Vietnamese labels). Mockups are the visual reference, but several show features that were explicitly dropped: no Settings › Âm thanh screen at all (EQ/bass/surround/balance/volume are left to the device), no speed-based driving rules (Driving Mode is manual), no duck/call toggles (always on, D6), only VI + EN languages, no online "check for update". Nav rail follows the mockup (9 items incl. Video, Audio, Thư mục, Quản lý tệp; History is reached from Home). For any other mockup/doc conflict, ask the user rather than silently picking one.

The user works from two machines (home/office) synced via git. `.claude-session/` holds snapshots of Claude Code memory (and transcripts) — run `save-session.ps1` before committing and `restore-session.ps1` after pulling (see its README). Don't edit the snapshot files by hand. Transcripts (`.claude-session/sessions/*.jsonl`, 50MB+) are git-ignored since 2026-12-05 because of GitHub's size warning, so only memory syncs; keep durable decisions in CLAUDE.md/docs.

Requirement IDs (e.g. `PB-07`, `FM-04`) and test IDs (`T08`) from the docs should be referenced in code comments/commits/changelog when implementing them. Per the roadmap, a phase is not "done" without source, a test APK, a changelog entry and recorded test results; update `docs/07-CHANGELOG.md` as phases land.

## Commands

Windows host, JDK 17, use the wrapper batch file (`local.properties` with `sdk.dir` is git-ignored; create it per machine):
```
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat testDebugUnitTest --tests "com.carmedia.player.diagnostics.ReportBuilderTest"
.\gradlew.bat connectedDebugAndroidTest      # Room constraints/migrations/UI, needs device or emulator
.\gradlew.bat lintDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```
`gradle.properties` compiles Kotlin in-process with a 2g heap because the dev PC ran out of commit memory with a separate Kotlin daemon; keep it unless builds get slow. Local emulator: AVD `cmp_api28` (Android 9, 1920×1080 landscape, 240dpi). Room schema JSON is exported to `app/schemas/` and must be committed with every DB version change.

If the head unit has no ADB, the APK is copied via USB and side-loaded. Never commit keystores/passwords; release builds must keep the same signing key so updates install over the existing DB.

## Code layout notes

- Library versions are locked in `gradle/libs.versions.toml` (AGP 8.7.3, Kotlin 2.0.21 + KSP, Compose BOM 2024.12.01, Media3 1.5.1, Room 2.6.1, Hilt 2.53.1). Bump only as a checked set.
- `MainActivity` is an `AppCompatActivity` on purpose: per-app language (VI/EN) via `AppCompatDelegate.setApplicationLocales` needs it on Android 9–12.
- `ui/scaffold/` holds the persistent chrome (TopBar with source chips + clock, NavRail, MiniPlayerBar); `ui/navigation/` the rail destinations and NavHost. Back at the root moves the task to background instead of finishing (never stop playback).
- `diagnostics/` + `ui/diagnostics/` is the Phase 00 spike (device/storage/SAF/codec/playback/keys/ACC probes, Markdown report). `PlaybackTester` there owns a throwaway ExoPlayer + MediaSession — it is NOT the production player; Phase 01 builds `PlaybackService`.
- Playback (Phase 01): `playback/service/PlaybackService` owns the one ExoPlayer, which only ever holds the **current item**. `playback/queue/PlaybackQueue` (pure Kotlin, unit-tested) decides next/previous/repeat/shuffle; `playback/engine/PlaybackCoordinator` drives ExoPlayer from it (error skip, restore/wait-for-source, persistence); `QueuePlayer` (ForwardingPlayer) exposes queue navigation + repeat/shuffle to the MediaSession and blocks controllers' `setMediaItems`. The UI uses `playback/session/PlaybackStateHolder` (MediaController) plus custom commands `PLAY_SNAPSHOT`/`PLAY_ENTRY`, and reads the queue list from `PlaybackSessionState`. Keep queue rules in `PlaybackQueue`, not in ExoPlayer's playlist/repeat/shuffle.
- Player UI (Phase 03): `ui/player/VideoSurface` has the single activity-wide `TextureView` (`VideoSurfaceHost`, attached to the MediaController once) and `VideoSlot`s (MINI < SPLIT < FULLSCREEN) that borrow it by priority; `videoFrameSize` (unit-tested) does Fit/Zoom from `videoSize` × PAR. Fullscreen is an overlay inside `AppScaffold` (`surface.fullscreen`), not a nav route. `NowPlayingViewModel` is activity-scoped and shared by the mini bar, Audio/Video screens and fullscreen. Queue edits from the UI go through custom commands `PLAY_NEXT`/`ADD_TO_QUEUE`/`REMOVE_ENTRY`/`CLEAR_QUEUE`; `play_history` is written by `PlaybackCoordinator` when an entry starts playing.
- Storage/library (Phase 02): `data/storage/StorageRegistry` keeps `storage_devices` in step with `VolumeMonitor` and picks one scan root per volume (File API on API ≤29, MediaStore on 30+, else the user's SAF folders); `StorageKeys` gives one stable key per volume across adapters. `data/scanner/MediaScanner` upserts by (storage, relative path) and marks missing only after a complete root listing; `MetadataExtractor` fills tags lazily; `data/metadata/Thumbnails` is the Coil fetcher. Library SQL lives in the pure `data/repository/LibraryQueries` (unit-tested) and runs through `LibraryDao` `@RawQuery`; filter prefs are in `data/settings/LibraryPrefs` (DataStore). `PlaybackCoordinator` watches available storages and skips/pauses when the current item's volume disappears. DB entities for all docs/04 tables exist in `data/database/entity/Entities.kt`; references to `media_items` use `RESTRICT` so referenced media can't be hard-deleted.
- Personal library + file ops (Phase 04): shared list/grid/menu/dialog pieces live in `ui/components` (`MediaViews`, `MenuButton`, `MediaActions` — one `MediaActionsViewModel` for favorite/queue/playlist actions on any screen, `TableViews`). File operations: `data/fileops/FileOpsEngine` (journal per item, conflict SKIP/KEEP_BOTH, never overwrite, blocks the playing file, verify-then-delete on cross-volume move) over `FsRoot` (`FileApiFs`/`SafFs`) resolved by `FileLocations` from `StorageRegistry.fileRoots()`; library rows follow via `FileOpsDao` transactions; `FileOpsReconciler` replays PENDING journal rows at startup. Paths are volume-relative so media IDs match the scanner. `MediaChanges` tells the coordinator which media rows moved. History is recorded at ≥30s or completion; video bookmarks are kept in `PlaybackCoordinator`.
- Car integration (Phase 05): `ui/driving/DrivingMode` (@Singleton, process-lived flag, started in `CarMediaApp`) disables the video track through `PlaybackStateHolder.setVideoTrackEnabled` while on; `AppScaffold` then renders only `DrivingScreen`. Colours: `CarColors` is backed by a snapshot-state `CarPalette` (Dark/Light) set by `CarMediaTheme(light)`; `MainActivity` picks light/dark via `ThemeRules` (unit-tested). Text on a Primary background uses `CarColors.OnPrimary`. Screen saver + rest reminder (`RestTimer`, unit-tested) live in `AppScaffold`/`SafetyOverlays`. `SystemEventReceiver` opens the app after boot only if `autoBoot`. `diagnostics/FocusProbe` fakes nav/call/other-media focus for T12.

## Target and stack constraints

- minSdk 28 (Android 9), landscape 1920×1080 reference (also verify 1024×600), ~4GB RAM, fully offline — no `INTERNET` permission, no backend/login/ads.
- Kotlin, Jetpack Compose, Media3 (ExoPlayer + `MediaSessionService`), Room, DataStore, Coroutines/Flow, Coil, Hilt, Gradle Kotlin DSL with a version catalog. Single `app` module, package `com.carmedia.player`. Dependency versions are chosen and locked at Phase 00 as a compatible set — don't bump to "latest" casually.
- Strings in `res/values` (EN) and `res/values-vi`; no hardcoded UI text. Dark theme default; colors in `docs/02-UI-UX-DESIGN.md`. Touch targets ≥48dp (prefer 56–72dp).

## Architecture (big picture)

```
Compose UI -> ViewModel -> UseCase -> MediaController -> MediaSessionService -> ExoPlayer
                        -> Repository -> Room / DataStore
                        -> Storage adapters -> MediaStore / SAF / File API
                        -> Scanner / Metadata / Thumbnail cache
```
Packages: `core/{model,util}`, `data/{database,repository,scanner,storage,metadata}`, `domain/usecase`, `playback/{engine,service,queue,session}`, `ui/{home,player,library,folder,favorites,playlist,history,settings,components,theme}`, `receiver`, `di`.

Invariants that span many files — violating them breaks multiple requirements:

- **The service is the single owner** of the player, the queue, and playback state. Exactly one ExoPlayer instance and one video surface at a time. UI layouts (Split / Mini / fullscreen / Audio / Video screens) only attach/detach the surface; switching layout or navigating must never recreate/release the player or reset position (T10).
- **Video aspect ratio (PB-20, T27)**: video is never stretched. Default Fit with black letterbox/pillarbox (portrait video on the landscape screen = full height, empty sides) in every surface — Split, Mini, fullscreen. Compute from `videoSize` incl. pixel aspect ratio and rotation metadata; the only alternative mode is Zoom (crop, no distortion). Never use `RESIZE_MODE_FILL`/stretch.
- **Queue semantics** (PB/PQ, T06–T09): selecting an item from Library/Favorites/Playlist snapshots the entire current filtered+sorted result and starts at that item; selecting inside Queue does not rebuild it; browsing/filtering/scanning/favoriting never mutates the queue. Duplicate media IDs allowed as separate entries. Shuffle stores a permutation + cursor (repeat-all reuses it). Repeat-one only applies on natural completion — manual Next still advances. All-files-failing must stop after a bounded attempt, never loop.
- **Persistence/resume** (AR): queue + `playback_state` commit in one transaction; the 5s position checkpoint updates state only, not the whole queue. Never auto-play if the user had paused, or after permanent focus loss. On startup wait up to 30s for the source volume to mount.
- **Storage identity**: media rows are never hard-deleted while referenced; unmount marks unavailable, and "missing" is only set after a *complete, successful* scan generation. Favorites/playlists/history survive USB removal. Rename/move inside the app keeps the media ID; copy creates a new one.
- **File operations** go through adapter capabilities and the `file_operation_journal` (pending/committed/failed) with crash reconciliation. Never overwrite by default, never touch the currently playing file, cross-volume move deletes the source only after verifying the destination, and a failed op must not update the DB as if it succeeded.
- **Storage access**: API 28 uses READ/WRITE_EXTERNAL_STORAGE; API 29+ scoped storage via MediaStore + SAF persisted tree URIs; API 33+ READ_MEDIA_AUDIO/VIDEO. Don't request `MANAGE_EXTERNAL_STORAGE` by default; OEM USB may not be exposed as a volume, so manual folder pick must work.
- **Audio focus** handled in exactly one place (Media3's handling or one coordinator), never duplicated. Navigation prompts duck; calls/permanent loss pause.
- Room: foreign keys on, no destructive migrations, every migration has a test. UI preferences live in DataStore, never the queue. Search uses a normalized `search_text` (diacritics and `đ` folded) with escaped `LIKE` for MVP.
