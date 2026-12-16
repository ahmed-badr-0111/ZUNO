# ZUNO

**A native Android AI assistant powered by Google Gemini.** ZUNO combines streaming chat, model-specific controls, image input, audio transcription and understanding, live voice, text-to-speech, local conversation history, optional on-device memory, and encrypted API-key storage in one Android app.

> **بالعربي:** ZUNO مساعد ذكاء اصطناعي لأندرويد يعتمد على Google Gemini API. يوفر محادثات مباشرة، وإعدادات للنماذج، وفهم الصور والصوت، والتفريغ الصوتي المباشر، والمحادثة الصوتية، وقراءة الردود بصوت، وسجل محادثات وذاكرة محلية اختيارية، مع تخزين مشفر لمفاتيح API.

This README describes the implementation currently present on the `main` branch. Model availability, identifiers, quotas, and Google API behavior can change; values shown in the app's model catalog are configuration snapshots, not guarantees of current Google availability or free quota.

## Contents

- [Project at a glance](#project-at-a-glance)
- [Features](#features)
- [Gemini models and capabilities](#gemini-models-and-capabilities)
- [Privacy and security](#privacy-and-security)
- [Data storage and backups](#data-storage-and-backups)
- [Architecture and project structure](#architecture-and-project-structure)
- [Requirements](#requirements)
- [Build and test](#build-and-test)
- [GitHub Actions release build](#github-actions-release-build)
- [Known boundaries](#known-boundaries)
- [Permissions](#permissions)

## Project at a glance

| Item | Current implementation |
|---|---|
| Product name | ZUNO |
| Platform | Android |
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| AI provider | Google Gemini API |
| Local database | AndroidX Room / SQLite |
| Networking | HTTPS REST + OkHttp WebSocket |
| Minimum Android version | Android 6.0 (API 23) |
| Target / compile SDK | API 36 |
| Java / Kotlin JVM target | Java 17 |
| Gradle used by CI | 8.13 |
| Application ID | `com.ahmedbadr.myai` |
| Current app version in Gradle | `0.4.1` (versionCode 32) |
| Current database schema | Room version 3 |

The application ID intentionally remains `com.ahmedbadr.myai` to preserve the existing Android installation/update identity while the product branding is ZUNO.

## Features

### 1. Gemini chat

- Send text prompts to Gemini and receive streamed responses.
- Stream text incrementally instead of waiting for the entire response.
- Keep conversations and messages locally on the device.
- Start a fresh chat; reopen, search, rename, export, or delete saved conversations.
- Automatically create a short local conversation title from the first user message. Title generation is on-device and does not call Gemini.
- Edit a previous user message. Later messages in that conversation are removed before the edited turn is sent again.
- Regenerate an assistant response from its preceding user message.
- Cancel an in-progress generation.
- Save a partial response after an interrupted or failed generation, then retry.
- Copy or share individual messages.
- Render supported Markdown in assistant messages: headings, paragraphs, bold/italic/strike-through, inline code, fenced code blocks, lists, block quotes, dividers, and pipe tables. Code blocks include a copy action.

### 2. Image input

- Select multiple images from Android's document picker and attach them to a chat message.
- Preview selected images and remove individual attachments before sending.
- Supported image MIME types: JPEG, PNG, WebP, HEIC, and HEIF.
- Up to **4 images per message**.
- Maximum **8 MB per image** and **12 MB combined per request**.
- Image bytes are copied into the app's private files directory; Room stores attachment metadata and references.
- An explicit confirmation explains that images and the message are sent to Google before image content is submitted.

Image attachments are currently an image-input workflow; the presence of other modalities in a model's capability metadata does not mean every file type has a corresponding attachment picker in the chat composer.

### 3. Audio transcription and understanding

Choose an audio file through Android's document picker, then use one of two separate actions:

- **Transcribe:** uploads the selected audio to Google's Files API and requests a transcript using the configured Gemini transcription model.
- **Analyze audio:** uploads the recording and sends a user-written instruction, such as asking for a summary, translation, key points, or an answer about the recording.

Implementation limits and behavior:

- Audio file limit: up to **2 GB**.
- The interface describes recordings of up to **8 hours**.
- The app checks the MIME type and reported file size before processing.
- Transcription and analysis results can be added to the current chat or discarded.
- The analysis instruction is limited to 2,000 characters.
- The audio-understanding instruction asks Gemini to answer in the dominant language actually spoken in the recording unless the user explicitly requests another output language.
- The app requests deletion of temporary Google Files API uploads after the operation.
- A confirmation dialog explains that audio is uploaded to Google and describes the relevant data-handling implications.

### 4. Live transcription

- Stream microphone audio to Gemini Transcribe Live over a WebSocket.
- Show interim text while the speaker is talking and append finalized transcript segments.
- Detect and display the language code returned for finalized segments.
- Stop the session manually, or let it stop when the app leaves the foreground.
- The implementation has a **10-minute session limit**.
- Add the completed transcript to a chat or discard it.
- Microphone permission is requested only after the user chooses the feature and confirms the privacy dialog.

ZUNO does not save a raw live-transcription audio recording.

### 5. Live voice conversation

- Start a real-time, full-duplex voice session with Gemini Live.
- Capture microphone input and play Gemini's spoken audio response.
- Display recognized user speech and the assistant's response transcript.
- Mute/unmute the microphone and end the call.
- Save finalized user and assistant text turns into the selected local conversation.
- Start each Live voice call with a fresh Gemini context; existing chat messages are not automatically sent as context.
- Stop the live session when the app leaves the foreground or the user ends the call.
- The implementation uses a session limit of approximately **9 minutes 30 seconds**.
- The app requests microphone permission only after confirmation.

ZUNO does not save raw Live voice audio. Only finalized speech transcripts are added to the conversation.

### 6. Read assistant replies aloud (TTS)

- Generate speech for an assistant message using Gemini text-to-speech.
- Play the returned audio in the app.
- Stop generation or playback.
- The current default voice identifier is `Kore`.
- A single TTS request accepts up to 6,000 text characters.
- Generated WAV audio is temporary and is removed from the app cache after playback or when stopped.
- A confirmation dialog appears before the assistant reply is sent to Google's TTS service.

### 7. Model selection and per-model settings

The chat model can be changed from the main chat screen. Model-specific settings are validated against the selected model's capability record.

The settings UI exposes the following where supported by the selected model:

- Thinking level.
- Maximum output token count.
- System instruction to define the assistant's role, tone, and behavior.
- Creativity presets for models that support sampling.
- Safety thresholds for harassment, hate speech, sexually explicit content, and dangerous content.

Unsupported settings are not sent for models that do not support them. Model settings are stored locally and associated with the model ID, so changing models uses that model's own saved settings.

### 8. Multiple Gemini API accounts and Smart API Pool

- Add more than one Gemini API account/project.
- Give each account a display label and project label.
- Select an account manually, or enable **Smart API Pool** to rotate eligible accounts.
- The pool tracks health independently for each account and model.
- It respects server `Retry-After` information and applies cooldowns for authentication, permission, rate-limit, and temporary server errors.
- A request can fail over to another eligible account for selected HTTP errors.
- The settings screen shows account/model status, request counts, successes, and failures.

**Important:** Smart API Pool is a local request scheduler, not a quota bypass. Google can apply limits across projects, organizations, or services. Using multiple API keys does not guarantee more quota or uninterrupted access.

### 9. Usage tracking

- Track requests generated by this app for each account and model.
- Show request counts for the last minute and current Pacific-time day.
- Track token usage when Gemini returns usage metadata.
- Compare local counts with the configured model quota snapshot.
- Show remaining request/token estimates where quota data is configured.

This is an **app-only estimate**. It does not include requests made through Google AI Studio, other apps, or other clients using the same project. Quotas and free-tier eligibility are controlled by Google and may change independently of this app.

### 10. Optional local Memory

- Memory is disabled by default.
- Add, edit, delete, or clear saved memories.
- Enable or disable Memory independently of memory suggestions.
- When enabled, active memories are included as context in chat requests.
- After a completed reply, ZUNO can suggest stable facts from the exchange.
- Suggested memories remain pending until the user explicitly accepts them.
- Rejecting a suggestion dismisses it.
- Memory records are stored locally in Room.
- When Memory is off, saved memories are not added to Gemini requests.

Memory is a user-controlled local feature; it is not a cloud account or cross-device sync service.

### 11. Conversation backup and restore

- Export all conversations to a ZIP archive.
- Export one conversation at a time.
- Import a previously exported archive.
- Include image attachments in the archive.
- Validate archive structure, paths, counts, and size limits before importing.
- Generate fresh conversation, message, and image IDs during import to avoid collisions.
- Import conversation records in a Room transaction.

Backup format details:

| Limit / property | Value |
|---|---:|
| Archive format | ZIP |
| Archive suffix | `.myai-backup.zip` |
| Maximum archive size | 40 MB |
| Maximum total image data | 32 MB |
| Maximum image size | 8 MB |
| Maximum conversations | 10,000 |
| Maximum messages | 100,000 |
| Maximum image entries | 20,000 |

**Backups intentionally exclude API accounts, API keys, and model settings.** Keep API credentials separate and configure them again on another installation.

## Gemini models and capabilities

The current source contains these chat-model catalog entries:

| Model ID | Display name | Notes in the source catalog |
|---|---|---|
| `gemini-3.5-flash-lite` | Gemini 3.5 Flash-Lite | Thinking levels; configured dashboard quota snapshot |
| `gemini-3.1-flash-lite` | Gemini 3.1 Flash-Lite | Thinking levels; configured dashboard quota snapshot |
| `gemini-3.8-flash` | Gemini 3.8 Flash | Thinking levels; configured dashboard quota snapshot |
| `gemini-3.6-flash` | Gemini 3.6 Flash | Thinking levels; configured dashboard quota snapshot |
| `gemini-3-flash-preview` | Gemini 3 Flash (Preview) | Preview model; thinking levels |
| `gemini-4-hydrogen` | Gemini 4 Hydrogen | Extended thinking-level options; additional input types listed in metadata |
| `gemini-2.5-flash-lite` | Gemini 2.5 Flash-Lite (Legacy) | Conditional access note; thinking-budget configuration |
| `gemma-4-26b-a4b-it` | Gemma 4 26B A4B | Gemma model; sampling controls |
| `gemma-4-31b-it` | Gemma 4 31B | Gemma model; sampling controls |

The specialized audio features use these model IDs in the current implementation:

| Feature | Configured model ID |
|---|---|
| Recorded audio transcription | `gemini-transcribe-1` |
| Recorded audio understanding | `gemini-3.5-flash-lite` |
| Live transcription | `gemini-transcribe-live-1` |
| Live voice conversation | `gemini-3.8-live` |
| Text-to-speech | `gemini-3.8-flash-lite-tts` |

The source also contains a broader audio-model reference catalog. A catalog entry is not necessarily an implemented feature or an enabled model in the user's Google project. Always check Google's current model documentation, AI Studio, project access, and quotas before relying on a model. Do not treat the quota notes in source as live quota data.

## Privacy and security

ZUNO is designed around local-first storage and explicit user actions for sending media:

- Conversation data, model settings, API-account labels, usage estimates, and memories are stored on the device.
- The app does not include a ZUNO-operated backend or cloud conversation-sync service.
- API keys are **not stored in Room**. They are encrypted with **AES-256-GCM**; the encryption key is generated and retained by Android Keystore.
- Encrypted API-key files are stored in the app's no-backup files directory.
- API-key byte/character buffers are cleared after use where implemented.
- The app requests Internet access for Gemini requests and microphone access for live audio features.
- Image, recorded-audio, live-transcription, live-voice, and TTS actions show confirmation UI before sending the relevant content to Google.
- Recorded audio uploads are followed by a best-effort request to delete the temporary Google file.
- Live audio is streamed to Google while the session is active; raw live audio is not saved by ZUNO.
- TTS audio is temporary and is not stored as conversation content.

### Important security boundaries

- A user-supplied Gemini API key is still a client-side credential. The app encrypts it at rest, but a rooted/compromised device or a sufficiently privileged attacker may still access secrets while the app is using them.
- The current Live API implementation authenticates using the configured API key. The source comments explicitly recommend Google's ephemeral-token approach for production client deployments.
- Google processes prompts and media sent to its APIs. Google's retention, logging, and free-tier data-use policies apply; consult Google's current terms and privacy documentation before sending sensitive content.
- Android backup is disabled in the manifest. The app also stores API-key ciphertext in the no-backup directory.
- Deleting a conversation removes its local messages and associated image attachments. It does not delete content already sent to Google or copies exported elsewhere.

Do not commit API keys, keystore files, passwords, or personal backup archives to this repository.

## Data storage and backups

Room database: `my_ai_local.db`

Current Room entities:

- `conversations` — conversation metadata and selected model.
- `messages` — user/assistant messages, status, model ID, attachment metadata, and generation-settings snapshot.
- `model_settings` — saved settings per model.
- `api_accounts` — account/project labels and a secure-key reference only; no API key value.
- `memories` — user-managed memories and pending suggestions.

Database schema version: **3**. Migrations from versions 1 → 2 and 2 → 3 are defined in `MyAiDatabase.kt`.

Image attachments are stored under the app-private `files/chat-images` directory. API-key ciphertext is stored separately under the app's no-backup files directory and its encryption keys are held by Android Keystore.

## Architecture and project structure

The project is a single Android application module using Kotlin and Jetpack Compose.

```text
.
├── .github/
│   └── workflows/
│       └── android-build.yml
├── app/
│   ├── build.gradle.kts
│   ├── src/
│   │   ├── main/
│   │   │   ├── AndroidManifest.xml
│   │   │   ├── java/com/ahmedbadr/myai/
│   │   │   │   ├── MainActivity.kt
│   │   │   │   ├── MyAiApp.kt
│   │   │   │   ├── ChatMarkdownParser.kt
│   │   │   │   ├── ChatMarkdownRenderer.kt
│   │   │   │   ├── ModelSettingsPanel.kt
│   │   │   │   ├── ModelUsagePanel.kt
│   │   │   │   ├── TtsAudioPlayer.kt
│   │   │   │   ├── data/
│   │   │   │   │   ├── backup/
│   │   │   │   │   ├── local/
│   │   │   │   │   └── repository/
│   │   │   │   ├── gemini/
│   │   │   │   │   ├── GeminiChatRepository.kt
│   │   │   │   │   ├── GeminiGenerateContentClient.kt
│   │   │   │   │   ├── GeminiImageAttachmentStore.kt
│   │   │   │   │   ├── GeminiAudioUnderstandingClient.kt
│   │   │   │   │   ├── GeminiTranscriptionClient.kt
│   │   │   │   │   ├── GeminiLiveTranscriptionClient.kt
│   │   │   │   │   ├── GeminiLiveVoiceClient.kt
│   │   │   │   │   ├── GeminiTtsClient.kt
│   │   │   │   │   ├── ModelCapabilityRegistry.kt
│   │   │   │   │   ├── ModelUsageTracker.kt
│   │   │   │   │   └── SmartApiPool.kt
│   │   │   │   ├── security/
│   │   │   │   │   └── ApiKeyVault.kt
│   │   │   │   └── ui/
│   │   │   │       ├── MemoryManagerPanel.kt
│   │   │   │       └── theme/
│   │   │   └── res/drawable/
│   │   ├── test/
│   │   └── androidTest/
│   └── proguard-rules.pro
├── build.gradle.kts
├── gradle.properties
├── scripts/
│   └── run-room-tests.sh
└── settings.gradle.kts
```

### Main components

- **UI:** `MyAiApp.kt` coordinates the chat screen, history drawer, settings, media workflows, privacy confirmations, and live-session lifecycle. Reusable settings, memory, Markdown, and usage panels live in separate files.
- **Gemini API:** dedicated clients handle GenerateContent streaming, recorded audio, live WebSocket sessions, and text-to-speech.
- **Chat repository:** loads completed conversation history, prepares model requests, streams responses, and persists message state.
- **Local data:** Room DAOs and `LocalDataRepository` provide a local persistence boundary.
- **API credentials:** `SecureApiAccountRepository` coordinates account metadata with `ApiKeyVault`.
- **Capability registry:** `ModelCapabilityRegistry` describes model input/output metadata and validates supported generation settings.
- **Smart API Pool:** schedules requests among configured accounts and tracks account/model cooldown state.
- **Backup archive:** `ChatBackupArchive` encodes and validates versioned ZIP backups.

## Requirements

For local development:

- Android SDK with platform 36 and build-tools 36.0.0.
- JDK 17.
- Gradle 8.13.
- An Android device or emulator running API 23 or later.
- A Gemini API key from Google AI Studio for live API functionality.

The repository currently does not include a Gradle Wrapper; use an installed Gradle 8.13 distribution or the provided GitHub Actions workflow.

## Build and test

From the repository root:

### Run JVM unit tests

```bash
gradle --no-daemon :app:testDebugUnitTest
```

### Build a debug APK

```bash
gradle --no-daemon :app:assembleDebug
```

Output:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### Build a signed release APK

The app's release signing configuration reads these environment variables:

- `ANDROID_KEYSTORE_PATH` — path to a PKCS12 keystore file.
- `ANDROID_KEYSTORE_PASSWORD` — keystore password.
- `ANDROID_KEY_ALIAS` — signing key alias.

```bash
gradle --no-daemon :app:assembleRelease
```

The CI workflow decodes the base64 PKCS12 keystore into a temporary runner file before building. Never put signing material in source control.

### Instrumentation tests

Room and API-key vault instrumentation tests are under `app/src/androidTest`. The helper script is:

```bash
bash scripts/run-room-tests.sh
```

These tests require an Android emulator/device. The GitHub Actions workflow runs them only when manually dispatched with `run_instrumentation=true`.

## GitHub Actions release build

Workflow: `.github/workflows/android-build.yml`

The workflow:

1. Checks out the selected branch.
2. Sets up JDK 17, Android SDK 36, and Gradle 8.13.
3. Optionally runs instrumentation tests when explicitly requested.
4. Runs JVM unit tests.
5. Validates and decodes the release PKCS12 signing material.
6. Builds the signed release APK.
7. Uploads the Room schema files and release APK as workflow artifacts.

Repository Actions secrets used by the release workflow:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`

The workflow also passes `ANDROID_KEY_PASSWORD` to the Gradle build environment; the current PKCS12 Gradle configuration uses the store password for the private key password.

Artifact retention is configured in the workflow: APK artifacts for 14 days and Room schema artifacts for 30 days.

## Known boundaries

- ZUNO currently integrates with **Google Gemini**; it is not a provider-agnostic client for OpenAI, Anthropic, or local models.
- An Internet connection and a working Google API project/key are required for AI requests.
- Free-tier access and quotas are determined by Google, can vary by model/project/region, and can change. ZUNO does not promise unlimited free use.
- Smart API Pool cannot override or bypass Google's quota enforcement.
- The chat composer currently exposes image attachments. Audio is handled through dedicated transcription/analysis/live tools. Do not infer that PDF or video upload is implemented merely because a model's metadata lists those input types.
- The app has no ZUNO account system, server-side user profile, cloud chat synchronization, or multi-device memory synchronization.
- Conversation backup does not include API accounts, keys, or model settings.
- Model IDs and capability metadata are maintained in source and should be reviewed against Google's current API documentation when models change.
- The app's source package and application ID retain the historical `com.ahmedbadr.myai` namespace for compatibility; the visible product identity is ZUNO.

## Permissions

Declared in `AndroidManifest.xml`:

| Permission | Purpose |
|---|---|
| `INTERNET` | Communicate with Google Gemini APIs |
| `RECORD_AUDIO` | Live transcription and Live voice |
| `MODIFY_AUDIO_SETTINGS` | Configure audio behavior for live voice |

The microphone permission is requested at runtime only when the user starts a live audio feature.

---

## Project maintenance

When updating this README, keep feature descriptions aligned with the actual implementation on `main`. In particular, distinguish between:

- a model listed in the capability catalog and a feature actually wired into the UI;
- locally estimated usage and Google's authoritative quota dashboard;
- local deletion and deletion of content already transmitted to a third-party API;
- Smart API Pool account rotation and any claim of quota bypass (which it does not provide).
