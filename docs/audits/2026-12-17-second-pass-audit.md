# ZUNO — Independent Audit Record

**Date:** 2026-12-17  
**Repository:** `ahmed-badr-0111/ZUNO`  
**Branch:** `main`  
**Audit baseline:** `3f6d27211e45e44d14b4119b3725fd4be0592f8d15b093443d34325de313c36c`  
**Application:** `com.ahmedbadr.myai`  
**Scope:** Audit documentation only. No application source, build configuration, tests, or workflows are changed by this record.

## 1. Evidence baseline

The following source files were fetched at the audit baseline and compared with `main`. Their Git blob SHAs matched exactly, confirming that the inspected files on `main` are identical to the baseline versions:

| File | Blob SHA |
|---|---|
| `app/src/main/java/com/ahmedbadr/myai/MyAiApp.kt` | `acce0e849107ae80afe7237ad29f1914c396bd1b085a6233ed92e489d61a70f2` |
| `app/src/main/java/com/ahmedbadr/myai/gemini/GeminiChatRepository.kt` | `012236cd6599fcfe46e7fc11bfc74ca253d6c0e2da5b16e88018059961579889` |
| `app/src/main/java/com/ahmedbadr/myai/gemini/GeminiImageAttachmentStore.kt` | `0a3051388a6d9038f8a9beab2c7b0a892aeb013749b2dfe18abc35cfd77f1a4f` |
| `app/src/main/java/com/ahmedbadr/myai/gemini/GeminiGenerateContentClient.kt` | `e3856f9ca1d75c8e16e93d03ecf22452fdfa51ad72ab14f842a20a899082b9f1` |

This comparison establishes source identity for these four files only; it does not prove that every file in the repository is unchanged.

## 2. Independently inspected findings

### ZUNO-AUD-001 — Editing a message can delete its original image attachments

- **Status:** Confirmed by source inspection.
- **Severity:** High (provisional; assess data-loss scope before final prioritization).
- **Area:** `MyAiApp.kt`, `GeminiImageAttachmentStore.kt`.
- **Observed behavior:** The edit flow loads the original message's images. Removing an image invokes the image store's delete operation immediately. Cancelling the edit clears the edit state but does not restore the deleted file.
- **Impact:** A user can cancel an edit and still lose an image that belonged to the original message.
- **Recommended direction:** Make edit changes transactional. Keep original files intact until the user commits the edit; on cancel, discard only temporary edit state/files. Add tests for remove-then-cancel, remove-then-save, and edit failure.
- **Verification required:** Reproduce with a persisted message containing one or more images; confirm original message and files remain intact after cancellation.

### ZUNO-AUD-002 — Historical image aggregation can block later messages at the 12 MB limit

- **Status:** Confirmed by source inspection.
- **Severity:** High (provisional).
- **Area:** `GeminiChatRepository.kt`, `GeminiGenerateContentClient.kt`.
- **Observed behavior:** The send path persists the new message, loads images from conversation history, and applies a 12 MB aggregate image limit to that history.
- **Impact:** Once historical attachments exceed the aggregate limit, subsequent sends in the same conversation can fail even when the new message contains no image or only a small image. The just-created message may already have been persisted when the limit is encountered.
- **Recommended direction:** Validate the payload actually being sent and define an explicit, user-understandable context/attachment policy. Do not silently make old image bytes consume a permanent per-conversation upload allowance. Ensure failed sends have a consistent retry state.
- **Verification required:** Test conversations just below, at, and above the limit; include text-only follow-up messages and verify persistence/retry behavior.

### ZUNO-AUD-003 — Per-second usage refresh and streamed-response scrolling may cause avoidable UI work

- **Status:** Source-level performance concern; runtime impact not yet measured.
- **Severity:** Medium (provisional).
- **Area:** `MyAiApp.kt`.
- **Observed behavior:** Usage data is refreshed on a one-second cadence, and streamed response updates trigger scroll animation.
- **Impact:** Potential unnecessary recomposition/work and interference with a user's attempt to scroll upward during streaming. Actual battery, frame-time, and interaction impact remain unmeasured.
- **Recommended direction:** Measure before changing behavior. Decouple usage refresh from unrelated chat state, and only auto-scroll when the user is already near the bottom or has not manually scrolled away.
- **Verification required:** Profile recompositions/frame time and test manual scrolling during a long streamed response.

## 3. Findings from the initial external Gemini audit — not yet independently validated

The initial Gemini audit reported the following additional areas. These remain **claims to investigate**, not confirmed defects, until each has a reproducible scenario and source evidence:

### Critical claims
- Configuration changes may dispose UI state, cancel work, lose state, or orphan image files.
- A 12 MB aggregate historical-image limit may prevent later messages. (Separately confirmed as ZUNO-AUD-002 above; exact boundary and user-visible behavior still need tests.)
- HTTP 401 may cause an account-level `Long.MAX_VALUE` block without a UI recovery/reset path.

### High-priority claims
- Live transcript may append the literal characters `\\n` instead of a newline.
- Full-resolution bitmap decoding for small thumbnails may create memory pressure/OOM risk.
- Live Voice mute/audio concurrency may race.
- Release builds may be unminified/unshrunk and include `material-icons-extended`.
- Android 15/16 edge-to-edge and keyboard insets may be mishandled.
- Thought parts, finish reasons, and memory-suggestion JSON output may not be handled robustly.
- Backup import/export may buffer large content in memory and omit `generationSettingsJson`.

### Medium-priority claims
- Audio-analysis privacy dialog text may be stale.
- Creativity/temperature UI state may diverge from persisted settings.
- Markdown quote indicators, underscores, and mixed list types may render incorrectly.
- New Chat/edit cancellation may leave orphaned image files. (Related to, but distinct from, ZUNO-AUD-001.)
- `HttpURLConnection.disconnect()` may run on the main thread during cancellation.
- TTS disk writes may run on the main thread and audio focus may be missing.
- Live Transcription drawer/settings and recorder operations may race.
- Memory deduplication behavior may not match its intended query semantics; TTS may omit request headers or `store:false`.

### Low-priority claims
- Mixed-language strings and dead code.
- Double-tap races on send/regenerate; audio URIs with unknown sizes may be rejected.

## 4. Security and privacy claims requiring validation

The initial external audit described these strengths and weaknesses. They are not independently certified by this document.

**Reported strengths:** Android Keystore AES-GCM key protection; account-bound AAD; atomic key-file handling; raw API keys excluded from Room/backups; `allowBackup=false`; ZIP import protections and regenerated IDs; consent dialogs and microphone permission; best-effort remote Files API deletion; workflow secret scanning.

**Reported risks to verify:** immutable API-key strings in memory; Live WebSocket API key in a URL query; Keystore authentication policy; cleartext-traffic behavior on API 23–27; memory suggestions transmitting completed chat turns to Gemini when enabled; conversation/image data not encrypted at rest beyond Android app sandbox protections.

## 5. Model/API compatibility validation

Do not treat model IDs, endpoint support, API revisions, quotas, or feature availability as verified merely because a model name appears in source or a prior report. For each configured model and operation, record:

1. Exact model ID and API endpoint.
2. Operation and modality (generate content, streaming, TTS, transcription, Live, Files).
3. Required headers/API revision and request fields.
4. Official Google documentation or a reproducible successful/failing request.
5. Current quota/rate-limit evidence and date checked.

The earlier documentation review surfaced official Google materials mentioning model families and API revisions, but it did not establish the validity of every model ID used by this app. Names such as `gemini-4-hydrogen`, `gemini-transcribe-1`, and `gemini-3.8-flash-lite-tts` require individual verification; do not label them invalid without evidence.

## 6. Required audit record for every remaining finding

Before an issue is promoted to confirmed, capture:

- Stable finding ID.
- Exact source path and line range at the current commit.
- Triggering conditions and a minimal reproduction.
- Actual user impact and data-loss/security implications.
- Evidence type: source inspection, unit test, instrumentation test, device reproduction, profiler, or official API documentation.
- Severity with rationale.
- Smallest safe fix and regression tests.
- Status: `UNVERIFIED`, `CONFIRMED`, `FIX PROPOSED`, `APPROVED`, `IMPLEMENTED`, or `VERIFIED`.

## 7. Proposed execution order

1. Protect user data and attachment integrity (ZUNO-AUD-001 and related orphan-file paths).
2. Correct image payload limits and failed-send/retry semantics (ZUNO-AUD-002).
3. Reproduce lifecycle/configuration-change failures before choosing a state-retention fix.
4. Verify 401 recovery and account-pool behavior.
5. Test memory, Live Voice, transcription, TTS, and networking concurrency.
6. Validate Android 15/16 layout/insets and image decoding performance on real devices.
7. Verify backup completeness and large-backup memory behavior.
8. Complete the model/API compatibility matrix using official documentation and controlled requests.
9. Address Markdown, localization, dead code, and other lower-risk polish items.

This order is provisional and should be revised if reproducible evidence reveals a more severe security or data-loss issue.

## 8. Change-control rules

- This audit record does not authorize application code changes.
- No source code, Gradle configuration, tests, signing configuration, or workflow files are changed as part of this documentation commit.
- Before implementation, inspect the exact current code and present the proposed minimal change and tests for approval.
- Do not mark a finding implemented or verified without test/reproduction evidence.
- Keep deferred work out of the active execution checklist.
- Preserve the user's requirement that the app work with a fresh account and do not depend on a high-progress test account.

## 9. Evidence limitations

This record contains the independent source-level checks listed in Section 2 and the initial Gemini audit claims summarized above. It does not include the full verbatim Gemini report, a full repository-wide line-by-line re-audit, device test results, profiler traces, or a completed official API compatibility matrix. Those must be attached or added as follow-up evidence rather than inferred.
