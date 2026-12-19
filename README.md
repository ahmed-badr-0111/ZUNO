# ZUNO

ZUNO is a local-first Android AI assistant built with Kotlin and Jetpack Compose. It connects directly to Google's Gemini APIs for chat, image understanding, audio transcription and analysis, live voice, and text-to-speech. Conversation data and app settings are stored on the device; ZUNO does not operate a separate application backend.

> **Project status:** Version **0.4.1** (version code **32**). The repository's current release configuration targets Android API 36 and supports Android 6.0 (API 23) and newer.

## Features

### Gemini chat
- Streaming text responses using Gemini's `streamGenerateContent` API.
- Conversation history with search, rename, delete, and response retry/regeneration.
- Edit a previous user message and regenerate the conversation from that point.
- Image attachments (JPEG, PNG, WebP, HEIC, and HEIF), with up to four images and 12 MB combined per request.
- Markdown rendering for headings, paragraphs, fenced code, lists, quotes, dividers, and pipe tables.
- Save an interrupted partial response explicitly instead of silently treating it as complete.

### Models and request controls
- A capability-aware catalog of Gemini and Gemma chat models.
- Per-model generation settings, validated against the selected model's declared capabilities. Depending on the model, settings include thinking, output-token limits, sampling, system instructions, stop sequences, seed, penalties, and safety thresholds.
- Smart API Pool to rotate eligible configured API accounts, track local request health, and respect API cooldowns and `Retry-After`. This is a client-side scheduler, **not** a quota bypass.
- Local request and token-usage estimates per account and model.

### Audio and voice
- Recorded-audio transcription through Gemini Transcribe.
- Recorded-audio understanding and analysis with a user-provided instruction.
- Live microphone transcription with interim and final transcript updates.
- Full-duplex Gemini Live voice conversations, including mute, playback, and supported Bluetooth communication routing.
- Text-to-speech for assistant replies, with temporary WAV playback from app cache.

Audio features are separate from the chat composer. The chat composer supports image attachments; it does not provide PDF, video, or audio-file attachments.

### Local memory
- User-managed memories that can be added, edited, accepted, or deleted.
- Optional AI-generated memory suggestions from a separate Gemini request.
- Suggested memories remain pending until the user explicitly approves them.

### Backup and restore
- Export all conversations or an individual conversation to a versioned ZIP archive.
- Backups include conversation messages, image attachments, and per-message generation-settings snapshots.
- Import creates fresh conversation, message, and image identifiers.
- API accounts, API keys, and per-model settings are intentionally excluded from backups.

## Privacy and security

- ZUNO has no application backend. Chat history, memories, model preferences, and account metadata are stored locally using Room/SQLite and app-private storage.
- API keys are encrypted with AES-256-GCM. Encryption keys are generated and retained by Android Keystore; encrypted key files are stored under the app's no-backup directory. API keys are not stored in Room.
- The app requests network access for Gemini API calls and microphone access for live audio features.
- The app displays privacy disclosures before sending images or audio, starting live audio sessions, or generating speech. Users can choose to suppress future privacy notices.
- Selected images are kept in app-private storage for chat history. Generated speech files are temporary cache files and are deleted after playback or when playback is stopped.
- Google receives the content required by the feature when a user confirms and invokes it. Google's own data handling and Free Tier terms apply; consult Google's current documentation and account settings before sending sensitive content.
- Live voice uses a standard API key for this personal app. The source code notes that production client applications should prefer Google's ephemeral-token approach.

## Tech stack

| Area | Technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose, Material 3 |
| Persistence | Room / SQLite |
| API transport | OkHttp WebSocket and HTTPS REST |
| Secret storage | Android Keystore, AES-256-GCM, Android `AtomicFile` |
| Async work | Kotlin Coroutines and Flow |
| Build | Gradle Kotlin DSL, Android Gradle Plugin |
| Room code generation | KSP |

## Project structure

```text
.
├── app/
│   ├── src/main/
│   │   ├── java/com/ahmedbadr/myai/
│   │   │   ├── gemini/       # Gemini clients, model catalog, API pool, audio and live voice
│   │   │   ├── data/         # Room entities, DAOs, repositories, backup archive
│   │   │   ├── security/     # Encrypted API-key vault
│   │   │   ├── ui/           # Compose panels and theme
│   │   │   └── MyAiApp.kt    # App composition and main interaction flows
│   │   ├── res/              # App resources
│   │   └── AndroidManifest.xml
│   ├── src/test/             # JVM unit tests
│   ├── src/androidTest/      # Android / emulator instrumentation tests
│   └── schemas/              # Exported Room database schemas
├── docs/
│   └── BACKLOG.md            # Active, actionable work only
├── scripts/
│   └── run-room-tests.sh     # Bounded ADB boot checks and instrumentation runner
├── .github/workflows/
│   ├── android-build.yml     # JVM tests, release build, optional manual instrumentation
│   └── zuno-source-export.yml
└── AGENTS.md                 # Repository-specific development rules
```

## Requirements

- JDK 17.
- Android SDK Platform 36 and Build Tools 36.0.0.
- Gradle 8.13.
- An Android device or emulator running API 23 or newer for installation; live audio also requires a working microphone.
- A Google Gemini API key for online Gemini features.

The repository does not include a Gradle wrapper, so install Gradle 8.13 and use the `gradle` command.

## Build and test

Run these commands from the repository root:

```bash
# Run JVM unit tests
gradle --no-daemon :app:testDebugUnitTest

# Build a debug APK
gradle --no-daemon :app:assembleDebug

# Build a signed release APK (requires the signing environment below)
gradle --no-daemon :app:assembleRelease
```

The debug application ID is `com.ahmedbadr.myai.debug`. The release application ID is `com.ahmedbadr.myai`.

### Release signing

The release build reads these environment variables:

- `ANDROID_KEYSTORE_PATH`: path to a PKCS12 keystore.
- `ANDROID_KEYSTORE_PASSWORD`: keystore password.
- `ANDROID_KEY_ALIAS`: alias of the release key in that keystore.

For CI, configure the corresponding GitHub Actions secrets:

- `ANDROID_KEYSTORE_BASE64`: Base64-encoded PKCS12 keystore.
- `ANDROID_KEYSTORE_PASSWORD`.
- `ANDROID_KEY_ALIAS`.

Never commit keystores, passwords, API keys, or other signing material.

The release APK is generated at:

```text
app/build/outputs/apk/release/app-release.apk
```

## Continuous integration

The **Android APK** workflow runs JVM unit tests and builds a signed Release APK on matching pushes and pull requests. It also uploads the Room schemas and release APK as workflow artifacts.

Android instrumentation tests are **disabled by default**. To run them:

1. Open **Actions → Android APK → Run workflow** on the `main` branch.
2. Enable `run_instrumentation`.
3. Start the workflow.

Only that explicit manual dispatch enables the disk-space cleanup, KVM permission setup, and Android emulator instrumentation step. The workflow checks that `/dev/kvm` is writable before starting the emulator. The instrumentation script waits for Android boot and package-manager readiness before running:

```bash
gradle --no-daemon :app:connectedDebugAndroidTest
```

Do not interpret skipped instrumentation steps in an ordinary push or pull-request run as passing tests.

## Data and compatibility notes

- Application ID: `com.ahmedbadr.myai` (keep this stable to preserve app update continuity).
- Room database: `my_ai_local.db`, schema version 3, with migrations 1→2 and 2→3.
- Minimum SDK: 23.
- Compile SDK / Target SDK: 36.
- Java and Kotlin JVM target: 17.

## License

No license file is currently present in this repository. Unless and until a license is added, do not assume the source is available for unrestricted reuse.
