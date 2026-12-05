# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project status

Offline Android media player (audio + video) for a standalone car head unit. The repo is currently **documentation + UI mockups only** — no Gradle project, source, or APK exists yet. The user communicates in Vietnamese; docs are in Vietnamese.

- `docs/01..07-*.md` — the V1.0 baseline: functional spec (requirement IDs ST/ML/PB/PQ/FV/PL/FM/AR/CAR with P0/P1/P2 priority), UI/UX, architecture, DB schema, roadmap (Phase 00–06), test plan (T01–T26), changelog.
- `docs/08-IMPLEMENTATION-PLAN.md` — task breakdown per phase (`Pxx-yy` IDs) and the **resolved mockup-vs-spec decisions** (D1–D4 confirmed by user, A1–A9 architect defaults). Read section 1–2 before building any screen.
- `design_UI/*.png` — high-fidelity screen mockups (1920×1080 landscape, Vietnamese labels). Mockups are the visual reference, but several show features that were explicitly dropped: no Settings › Âm thanh screen at all (EQ/bass/surround/balance/volume are left to the device), no speed-based driving rules (Driving Mode is manual), only VI + EN languages, no online "check for update". Nav rail follows the mockup (9 items incl. Video, Audio, Thư mục, Quản lý tệp; History is reached from Home). For any other mockup/doc conflict, ask the user rather than silently picking one.

The user works from two machines (home/office) synced via git. `.claude-session/` holds snapshots of Claude Code transcripts and memory — run `save-session.ps1` before committing and `restore-session.ps1` after pulling (see its README). Don't edit the snapshot files by hand.

Requirement IDs (e.g. `PB-07`, `FM-04`) and test IDs (`T08`) from the docs should be referenced in code comments/commits/changelog when implementing them. Per the roadmap, a phase is not "done" without source, a test APK, a changelog entry and recorded test results; update `docs/07-CHANGELOG.md` as phases land.

## Commands (once Phase 00 creates the Gradle wrapper)

Windows host, use the wrapper batch file:
```
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat testDebugUnitTest --tests "com.carmedia.player.playback.queue.QueueManagerTest"
.\gradlew.bat connectedDebugAndroidTest      # Room/migration/UI instrumentation
.\gradlew.bat lintDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```
If the head unit has no ADB, the APK is copied via USB and side-loaded. Never commit keystores/passwords; release builds must keep the same signing key so updates install over the existing DB.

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
