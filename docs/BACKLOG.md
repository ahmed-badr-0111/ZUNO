# ZUNO Backlog (Active Only)

Rules:
- One line per item. No essays, no boilerplate disclaimers.
- Delete items once their PR is merged (git log & PRs are the archive).
- Max 3-5 related items per batch PR (same bucket). High-risk items go solo.

## P1 — Crash / Data Loss / Security
<!-- - [ ] [ci-security] Short title — `path/File.kt` -->

## P2 — Broken UX / State / Main-Thread / Accuracy
- [ ] [pool-usage] Move `ApiKeyVault` reads/writes off the main thread in `SecureApiAccountRepository` — `data/repository/SecureApiAccountRepository.kt`
- [ ] [audio-live] Skip accounts with missing/corrupt keys and continue failover in pooled audio requests — `MyAiApp.kt`
- [ ] [chat-state] Add a token-aware context window for text history while preserving the full local conversation — `gemini/GeminiChatRepository.kt`
- [ ] [pool-usage] Replace repeated full-JSON usage-tracker scans/rewrites and main-thread snapshots with bounded aggregation — `gemini/ModelUsageTracker.kt`
- [ ] [data-backup] Preserve Room schema snapshots and add migration-path tests for versions 1→2→3 — `data/local/MyAiDatabase.kt`
- [ ] [data-backup] Validate imported backup message roles/statuses before inserting rows — `data/backup/ChatBackupArchive.kt`
- [ ] [pool-usage] Add a confirmed API-account removal flow that also clears its vault key and related pool/usage state — `MyAiApp.kt`

## P3 — Meaningful Perf / Docs / Hardening
- [ ] [ci-security] Add Debug-build and critical UI-flow coverage to CI; keep emulator instrumentation opt-in — `.github/workflows/android-build.yml`
- [ ] [ci-security] Pin GitHub Actions to immutable commit SHAs and verify required checks/branch rules — `.github/workflows/android-build.yml`
- [ ] [ui-perf-docs] Split the oversized `MyAiApp.kt` orchestration/UI responsibilities into focused components — `MyAiApp.kt`
