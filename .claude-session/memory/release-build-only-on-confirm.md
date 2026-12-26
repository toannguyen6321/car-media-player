---
name: release-build-only-on-confirm
description: "Build only debug APKs for testing; build release (assembleRelease, release/*.apk, version bump) only when the user confirms"
metadata:
  node_type: memory
  type: feedback
  originSessionId: f7eaa9d6-1c94-402a-871a-07cc21f57df1
  modified: 2026-12-26T16:36:48.696Z
---

Only run `assembleRelease` / copy an APK into `release/` when the user explicitly confirms (2026-12-26). Otherwise build `assembleDebug` only and test with that.

**Why:** the user said so after I built release 1.0.8 and 1.0.9 on my own for every change.

**How to apply:** after a change, build debug + run unit tests + test on the emulator, then ask whether to make a release. Bump versionCode/versionName and add the release line to the changelog only with that release. Related: [[release-keystore]].
