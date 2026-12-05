---
name: two-machine-workflow
description: "User works on this project from home and office PCs, syncing via GitHub repo incl. Claude session/memory snapshots"
metadata:
  node_type: memory
  type: project
  originSessionId: bb4f9749-0a4c-408d-bbf9-f24421db66f9
  modified: 2026-12-05T03:52:14.012Z
---

User develops car-media-player on two machines (home + office) and syncs through https://github.com/toannguyen6321/car-media-player.git. Claude session transcripts and memory are snapshotted into `.claude-session/` in the repo (requested 2026-12-05).

**Why:** so work can continue on the other machine with full context.
**How to apply:** at the end of a working session, when the user asks to sync, re-copy the current session `.jsonl` and `memory/` into `.claude-session/` before committing. Durable decisions belong in CLAUDE.md / docs/08-IMPLEMENTATION-PLAN.md, not only in the transcript. User communicates in Vietnamese and wants unclear points confirmed before implementing.

2026-12-05: user asked to stop committing/pushing the transcript snapshots (`.claude-session/sessions/*.jsonl`, GitHub warned at 52MB). They are git-ignored and untracked; only memory/scripts still sync. Don't re-add them unless the user asks.
