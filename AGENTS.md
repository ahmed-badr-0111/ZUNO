# AGENTS.md — ZUNO

## Repo Identity
- Repository: `ahmed-badr-0111/ZUNO`, default branch: `main`.
- Git uses SHA-256 object format (`GIT_DEFAULT_HASH=sha256`).
- Android app ID MUST stay `com.ahmedbadr.myai` to preserve install/update continuity.
- Stack: Kotlin, Jetpack Compose + Material 3, Room/SQLite (`my_ai_local.db`, schema v3 with migrations 1->2 and 2->3), OkHttp WebSocket + HTTPS REST, Java 17, minSdk 23, compile/targetSdk 36, Gradle 8.13.

## Build & Test Commands
- Default verification (use this for PRs):
  - Run the local Gradle commands below when a local shell/Gradle environment is available; otherwise rely on the automatic GitHub Actions PR workflow.
  - JVM unit tests: `gradle --no-daemon :app:testDebugUnitTest`
  - Debug APK build: `gradle --no-daemon :app:assembleDebug`
  - Signed release APK (CI/when signing env vars exist): `gradle --no-daemon :app:assembleRelease` (requires `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` in env)
- Check whether a Gradle wrapper exists before invoking `./gradlew`; use `gradle --no-daemon` when none is present.
- **Emulator / instrumentation policy (OFF by default):**
  - Do NOT run `bash scripts/run-room-tests.sh` and do NOT dispatch CI with `run_instrumentation=true` unless the user explicitly asks for it in that turn.
  - Keep `scripts/run-room-tests.sh` and `app/src/androidTest` intact in the repo (do not delete them unless asked), and do not spend turns debugging emulator flakiness.
  - In PR summaries, report instrumentation tests in one short line: `Instrumentation tests: skipped (emulator disabled by default)`. Never imply they passed.
  - When a change touches `MyAiDatabase.kt` (Room/migrations) or `ApiKeyVault.kt` (Android Keystore), rely on JVM tests + APK build, then note briefly that the user should verify on a real phone.
- CI workflows: `.github/workflows/android-build.yml` and `.github/workflows/zuno-source-export.yml`.

## CI Quota, Branching & Commit Hygiene
- Always work on a dedicated feature branch; do not commit or push directly to `main` unless the user explicitly instructs otherwise.
- The Android build workflow runs automatically for qualifying pull-request changes targeting `main`; it must NOT have an automatic `push` trigger. Do not add one without the user's explicit approval.
- Treat a successful PR workflow run as the required CI verification for the change. Do not add a duplicate post-merge build solely to repeat checks already completed on the PR.
- Keep `concurrency` enabled for the Android build workflow with `cancel-in-progress: true`, so newer updates supersede older runs for the same PR.
- Manual `workflow_dispatch` is opt-in only. Never dispatch it unless the user explicitly asks in that turn; instrumentation additionally requires explicit `run_instrumentation=true` approval.
- Batch all edits for a task into one atomic commit. Never update files one by one via per-file commits or GitHub API single-file edits, especially on `main` or an already-open PR.
- Verification policy: if local Gradle execution is available, run `gradle --no-daemon :app:testDebugUnitTest` and `gradle --no-daemon :app:assembleDebug` before opening a PR. If working in a remote GitHub-only environment without local Gradle execution, do NOT block or refuse the task — verify all imports, types, and cross-file references carefully across the repo, push one atomic commit to a feature branch, and rely on the automatic GitHub Actions PR workflow for verification. In the PR summary, state `Local Gradle verification: skipped (remote GitHub-only environment; relying on PR CI)`. Still avoid trial-and-error push loops: batch any CI fixes into a single commit.
- Minimize pushes on an open PR: batch follow-up fixes into one commit and push once instead of pushing small tweaks file by file.
- Docs/tracking files (`AGENTS.md`, `README.md`, `docs/**`) are excluded from Android build workflow path filters; doc-only commits should still include `[skip ci]` as an extra safeguard.

## Communication
- Chat language: Always reply to the user in Egyptian Arabic for explanations and summaries, while keeping code, file paths, commit messages, PR titles/descriptions, and repo documentation in English.

## Architecture & Security Invariants
- Local-first app with no ZUNO backend. Never store API keys in Room, logs, commits, or chat. Keys live encrypted via AES-256-GCM in `noBackupFilesDir` backed by Android Keystore (`ApiKeyVault.kt`).
- Never hardcode, print, or ask the user to paste raw signing keystores/passwords into chat. Keep signing secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`) out of untrusted/PR build paths when touching CI.
- `SmartApiPool` is a local request scheduler, NOT a quota bypass.
- Chat composer supports **image attachments only** (audio uses dedicated tools). Never build UI or claim PDF/video upload exists just because model metadata lists those modalities.
- Memory suggestions trigger a separate Gemini API request (not offline); pending suggestions require user approval before activation.
- Do not add generic HTTP 400 failover. Any HTTP 400 retry must match the exact credential-invalid reason + Google service within the same error detail.
- Do not enable R8/resource shrinking speculatively without an agreed target and regression test plan.

## UI & App File Map
The main app UI and supporting components live in `app/src/main/java/com/ahmedbadr/myai/`:

- `MyAiApp.kt` — Root app/chat coordinator; owns screen state, lifecycle effects, launchers, and orchestration between UI and repositories.
- `GenerationViewModel.kt` — Owns message-generation jobs, streaming lifecycle, cancellation, retry context, and partial-response handling.
- `AppHelpers.kt` — Shared non-UI helpers for audio metadata, pooled API requests, Gemini error messages, and context/activity lookup.
- `SettingsScreen.kt` — Settings UI and dialogs for API accounts, model/pool configuration, usage, and related preferences.
- `ChatDrawerComponents.kt` — Chat-history navigation drawer and reusable model picker UI.
- `ChatMessageComponents.kt` — Message/streaming bubbles, image thumbnails, message actions, and message-list helper functions.
- `AppDialogs.kt` — Reusable app dialogs for privacy notices and destructive/rename actions on conversations and API accounts.
- `ChatMediaPanels.kt` — Stateless selected-image/audio, transcription, and live-session panels plus transcript/live-launch state helpers.
- `ChatScreenUi.kt` — Stateless chat chrome and screen UI: top bar, model/account/status cards, welcome state, retry actions, and composer.

## Tracking & Batching Rules
- Do NOT maintain a giant narrative audit file in the repo. Track active work strictly in `docs/BACKLOG.md` (one short line per item).
- Delete completed items from `docs/BACKLOG.md` once their PR is merged — merged PRs and git log are the archive.
- Group related small/medium fixes into one focused PR (typically 3-5 items) by subsystem bucket:
  - `ci-security` (workflow triggers, secret exposure, scanners, dependency pins)
  - `data-backup` (Room queries, backup export/import, orphan cleanup, migrations)
  - `chat-state` (composer, editing, rotation/SavedStateHandle, partial replies)
  - `audio-live` (Live Voice, Live Transcription, recorded audio, TTS)
  - `pool-usage` (SmartApiPool, ApiKeyVault, usage/token accounting)
  - `ui-perf-docs` (Compose recomposition, error feedback, README sync)
- Separate into a dedicated PR whenever a change touches Room schema/migrations, release signing/secrets, or introduces a risky refactor.
- In every PR summary, list included backlog items, tests run, and any unverified areas in a few short lines.
- Update `README.md` only when user-visible behavior changes — keep it aligned with `main`, not aspirations.

## Audit Cap (Anti-Paranoia)
- During any code review, report at most **15 actionable findings** per pass, sorted by real user impact: `P1` (crash, data loss, secret exposure), `P2` (broken UX, wrong state, main-thread I/O, inaccurate accounting), `P3` (meaningful perf/cleanup).
- Omit theoretical edge cases without practical impact, style preferences, and duplicate entries. Verify external API claims against official docs before recording them as bugs.
