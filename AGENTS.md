# AGENTS.md — ZUNO

## Repo Identity
- Repository: `ahmed-badr-0111/ZUNO`, default branch: `main`.
- Git uses SHA-256 object format (`GIT_DEFAULT_HASH=sha256`).
- Android app ID MUST stay `com.ahmedbadr.myai` to preserve install/update continuity.
- Stack: Kotlin, Jetpack Compose + Material 3, Room/SQLite (`my_ai_local.db`, schema v3 with migrations 1->2 and 2->3), OkHttp WebSocket + HTTPS REST, Java 17, minSdk 23, compile/targetSdk 36, Gradle 8.13.

## Build & Test Commands
- Default verification (use this for PRs):
  - JVM unit tests: `gradle --no-daemon :app:testDebugUnitTest`
  - Debug APK build: `gradle --no-daemon :app:assembleDebug`
  - Signed release APK (CI/when signing env vars exist): `gradle --no-daemon :app:assembleRelease` (requires `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEYSTORE_ALIAS` in env)
- Check whether a Gradle wrapper exists before invoking `./gradlew`; use `gradle --no-daemon` when none is present.
- **Emulator / instrumentation policy (OFF by default):**
  - Do NOT run `bash scripts/run-room-tests.sh` and do NOT dispatch CI with `run_instrumentation=true` unless the user explicitly asks for it in that turn.
  - Keep `scripts/run-room-tests.sh` and `app/src/androidTest` intact in the repo (do not delete them unless asked), and do not spend turns trying to debug emulator flakiness.
  - In PR summaries, report instrumentation tests in one short line: `Instrumentation tests: skipped (emulator disabled by default)`. Never imply they passed.
  - When a change touches `MyAiDatabase.kt` (Room/migrations) or `ApiKeyVault.kt` (Android Keystore), rely on JVM tests + APK build, then note briefly that the user should verify on a real phone.
- CI workflows: `.github/workflows/android-build.yml` and `.github/workflows/zuno-source-export.yml`.


## Architecture & Security Invariants
- Local-first app with no ZUNO backend. Never store API keys in Room, logs, commits, or chat. Keys live encrypted via AES-256-GCM in `noBackupFilesDir` backed by Android Keystore (`ApiKeyVault.kt`).
- Never hardcode, print, or ask the user to paste raw signing keystores/passwords into chat. Keep signing secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEYSTORE_ALIAS`) out of untrusted/PR build paths when touching CI.
- `SmartApiPool` is a local request scheduler, NOT a quota bypass.
- Chat composer supports **image attachments only** (audio uses dedicated tools). Never build UI or claim PDF/video upload exists just because model metadata lists those modalities.
- Memory suggestions trigger a separate Gemini API request (not offline); pending suggestions require user approval before activation.
- Do not add generic HTTP 400 failover. Any HTTP 400 retry must match the exact credential-invalid reason + Google service within the same error detail.
- Do not enable R8/resource shrinking speculatively without an agreed target and regression test plan.

## Tracking & Batching Rules
- Do NOT maintain a giant narrative audit file in the repo. Track active work as concise Open GitHub Issues (preferred) or a short, one-line-per-item `docs/BACKLOG.md`. Remove/close completed items instead of keeping a huge historical register — merged PRs and git log are the history.
- Group related small/medium fixes into one focused PR (typically 3-5 items) by subsystem bucket:
  - `ci-security` (workflow triggers, secret exposure, scanners, dependency pins)
  - `data-backup` (Room queries, backup export/import, orphan cleanup, migrations)
  - `chat-state` (composer, editing, rotation/SavedStateHandle, partial replies)
  - `audio-live` (Live Voice, Live Transcription, recorded audio, TTS)
  - `pool-usage` (SmartApiPool, ApiKeyVault, usage/token accounting)
  - `ui-perf-docs` (Compose recomposition, error feedback, README sync)
- Separate into a dedicated PR whenever a change touches Room schema/migrations, release signing/secrets, or introduces a risky refactor.
- When opening a PR, list included items/issue IDs (`Closes #...`), tests run, and any unverified areas in one concise summary.
- Update `README.md` only when user-visible behavior changes — keep it aligned with `main`, not aspirations.

## Audit Cap (Anti-Paranoia)
- During any code review, report at most **15 actionable findings** per pass, sorted by real user impact: `P1` (crash, data loss, secret exposure), `P2` (broken UX, wrong state, main-thread I/O, inaccurate accounting), `P3` (meaningful perf/cleanup).
- Omit theoretical edge cases without practical impact, style preferences, and duplicate entries. Verify external API claims against official docs before recording them as bugs.
