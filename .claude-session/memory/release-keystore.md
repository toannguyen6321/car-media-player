---
name: release-keystore
description: Where the Car Media Player release signing key lives (50-year key, created 2026-12-12) and how it must be handled
metadata:
  type: project
---

Release keystore (user decision 2026-12-12): `carmedia-release.jks` in the **project root** (git-ignored via `*.jks` + an explicit `.gitignore` line the user added). PKCS12, alias `carmedia`, RSA 4096, valid until 2076-12-12 (50 years, user asked), SHA-256 cert fingerprint starts `28:C8:CD:77`. `keystore.properties` (root, git-ignored) has `storeFile=carmedia-release.jks` (relative; build.gradle.kts resolves it with `rootProject.file`) and the passwords. The earlier 27-year key in `C:\Users\PC\.carmedia-keys` was deleted at the user's request; nothing was ever installed with it on the car.

**Why:** every release update must be signed with this same key or it will not install over the existing app/DB on the head unit; losing it means uninstall + data loss. Git does not carry it between the two machines ([[two-machine-workflow]]).

**How to apply:** never commit or print the key/passwords; the user copies the .jks + keystore.properties to the other machine manually (relative path, so no edit needed). Release APKs go to `dist/` (git-ignored `*.apk`). A debug-signed install on the car must be uninstalled before the first release install (Settings › Sao lưu first).
