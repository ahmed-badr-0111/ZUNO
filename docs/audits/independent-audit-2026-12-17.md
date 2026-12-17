# ZUNO — Independent Source Audit

**Date:** 2026-12-17  
**Repository:** `ahmed-badr-0111/ZUNO`  
**Branch reviewed:** `main`  
**Scope:** Read-only source review. No application code, build configuration, workflow, or release artifact was modified.

## Executive summary

This is a preliminary independent audit of the Gemini review claims against the source currently present on `main`. Findings below are separated into source-confirmed issues and items that still require runtime or broader source verification. A source pattern is not automatically proof of every user-visible consequence; runtime checks remain necessary.

### Confirmed findings

| ID | Severity | Finding | Evidence in source | Assessment |
|---|---|---|---|---|
| Z-01 | High | Image-size limit is cumulative across the full conversation history | `app/src/main/java/com/ahmedbadr/myai/gemini/GeminiGenerateContentClient.kt` — request builder flattens images from all `turns` and checks their combined byte count against `MAX_TOTAL_IMAGE_BYTES`. | Confirmed. Old image attachments remain part of the request history, so a later request can exceed 12 MB even when the newly selected images are within the limit. |
| Z-02 | Medium | Live transcription joins finalized segments with a literal backslash-n sequence | `app/src/main/java/com/ahmedbadr/myai/MyAiApp.kt` — `liveTranscript + "\\n" + text` in the final-transcript callback. | Confirmed source defect. The intended separator is a newline character, not the two-character escape text. |
| Z-03 | High | HTTP 401 blocks an API account indefinitely in the local pool | `app/src/main/java/com/ahmedbadr/myai/gemini/SmartApiPool.kt` — the 401 branch stores `blockedUntil = Long.MAX_VALUE`; account eligibility excludes blocked accounts. | Confirmed. There is no time-based recovery. The settings/recovery path must be checked before choosing a safe correction (for example, explicit revalidation or clearing the account's auth block after the key is replaced). |
| Z-04 | Medium | Message-level generation-settings snapshots are omitted from backup export/import | `app/src/main/java/com/ahmedbadr/myai/data/local/entity/MessageEntity.kt` defines `generationSettingsJson`; `ChatBackupArchive.kt` serializes message fields without it and reconstructs imported messages without it. | Confirmed data-loss behavior for per-message snapshots. The README says model settings are excluded from backups; this finding is specifically about the snapshot attached to an individual message and its effect on later regeneration. Product intent should be confirmed. |
| Z-05 | Low / hardening | Release build does not enable code/resource shrinking | `app/build.gradle.kts` — release build sets `isMinifyEnabled = false`. | Confirmed configuration. This is not by itself a functional defect or proof of a security vulnerability. Assess size, startup, and obfuscation requirements before changing it. |
| Z-06 | Medium | Image thumbnails decode the full original bitmap | `app/src/main/java/com/ahmedbadr/myai/MyAiApp.kt` — `ImageAttachmentThumbnail` reads the original file and calls `BitmapFactory.decodeByteArray` without bounds-only sampling or downsampling, then displays it at 76 dp. | Confirmed inefficient decode path. A compressed image up to 8 MB can expand to a much larger bitmap in memory; profile on low-memory devices and use sampled decoding if measurements support it. |

## Claims not yet established

These items were raised in the initial Gemini review, but the source inspection completed for this report does not yet justify marking them as confirmed:

- Compose state loss / cancellation when changing settings or navigating while a generation is active. `selectedConversationId`, `isSending`, and `activeSendJob` use ordinary `remember`, while some UI state uses `rememberSaveable`. This is a risk signal, not sufficient proof of the reported failure. The settings and navigation controls also disable some actions while sending. Reproduce on device before classifying.
- None for thumbnail decoding: the thumbnail composable has now been located. It decodes the complete original bitmap with `BitmapFactory.decodeByteArray` and renders it at 76 dp. The precise user impact (jank/OOM frequency) still requires profiling.
- Live Voice race conditions. The app contains explicit lifecycle handling and a separate session-start effect; inspect the full client callbacks and reproduce repeated start/stop/background transitions before deciding whether a race exists.
- Edge-to-edge and keyboard/inset layout. `MainActivity.kt` currently calls `WindowCompat.setDecorFitsSystemWindows(window, true)`; the manifest targets API 36. This alone does not establish a user-visible layout defect on all supported Android versions.
- Gemini stream parsing, `finishReason`, thought parts, and error handling. The stream parser currently filters parts marked as thoughts and uses candidate `finishReason`; protocol compatibility and edge cases still need tests against captured API responses.
- Orphaned image files, TTS cleanup, privacy behavior, and general performance. These require broader path-by-path inspection and targeted tests.

## Additional source observations

- `MyAiApp.kt` starts streaming work in a coroutine and cancels `activeSendJob` from the stop control. The cancellation handler preserves partial visible text for a user-initiated save/retry flow. This is relevant context when investigating the reported state-loss concern.
- The thumbnail composable decodes full-resolution image bytes before rendering a 76 dp preview; this should be profiled with high-resolution images and multiple attachments.
- The image picker enforces up to four images and 12 MB for the currently selected attachments. Separately, the request builder enforces the same 12 MB limit across all image parts in all conversation turns. These are two different scopes and explain why the UI can accept a selection that later fails during request construction.
- `README.md` documents the 12 MB combined image limit and says backups exclude model settings. The implementation should make the scope of the image limit explicit and the backup behavior explicit about message-level snapshots.
- `MainActivity.kt` currently opts into fitting system windows rather than explicitly enabling edge-to-edge. Validate behavior on Android 15/16 devices before changing window handling.

## Recommended verification order

1. **Image-history limit:** create a conversation whose historical image attachments total just below 12 MB, then add a small new image and send. Capture the resulting error and verify whether the request builder rejects it. Repeat with a fresh conversation as a control.
2. **401 recovery:** use a disposable invalid test key, confirm the account becomes blocked, replace it with a valid key, and test whether the account can be revalidated or unblocked without clearing all app data. Do not use a production key for this test.
3. **Live transcript separator:** receive at least two finalized transcript segments and inspect both the displayed text and the saved transcript.
4. **Backup snapshot:** export a conversation with non-default per-message settings, import it, and regenerate the same user turn. Compare the settings used before and after import.
5. **Compose lifecycle:** while streaming, rotate the device, background/foreground the app, and attempt every available navigation/settings action. Record whether the request continues, cancels, or becomes detached from the UI.
6. **Image thumbnail memory:** inspect the thumbnail composable and profile decoding of a near-8 MB image on a memory-constrained device.
7. **Release configuration:** compare release APK/AAB size and run regression tests before considering R8/minification.

## Proposed fix policy

- Fix only issues reproduced or directly established by source and tests.
- Keep each correction small and isolated; do not perform an architectural rewrite as part of this audit.
- For the 12 MB image limit, decide whether the intended product rule is per-message or per-request. If it is per-request, provide clear pre-send feedback and avoid silently retaining an unbounded image history in every request. If it is per-message, the request construction strategy must be changed deliberately rather than simply removing validation.
- For HTTP 401, do not silently retry a known invalid key indefinitely. Provide a deliberate recovery path after the user replaces or validates the credential.
- For backup snapshots, decide whether the backup contract should preserve message-level generation settings. If yes, version the archive format and add compatibility tests before changing it.

## Audit status

**Preliminary — not a complete audit.** Six findings are source-confirmed above. The remaining Gemini claims are not marked as bugs until their relevant source paths and/or runtime behavior are verified.

**No application code was changed. No pull request was opened.**
