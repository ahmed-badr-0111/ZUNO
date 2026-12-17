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
| Z-01 | Needs product decision | Image-size limit is cumulative across the full conversation history | `app/src/main/java/com/ahmedbadr/myai/gemini/GeminiGenerateContentClient.kt` — request builder flattens images from all `turns` and checks their combined byte count against `MAX_TOTAL_IMAGE_BYTES`. | Behavior confirmed, but not automatically a bug: the limit may intentionally apply to the complete request payload. The UI currently validates the newly selected images, not the aggregate historical payload, so the user-facing failure may be confusing. Decide the intended scope and add a multi-turn test. |
| Z-02 | Medium | Live transcription joins finalized segments with a literal backslash-n sequence | `app/src/main/java/com/ahmedbadr/myai/MyAiApp.kt` — `liveTranscript + "\\n" + text` in the final-transcript callback. | Confirmed source defect. The intended separator is a newline character, not the two-character escape text. |
| Z-03 | High | HTTP 401 blocks an API account indefinitely in the local pool | `app/src/main/java/com/ahmedbadr/myai/gemini/SmartApiPool.kt` — the 401 branch stores `blockedUntil = Long.MAX_VALUE`; account eligibility excludes blocked accounts. | Confirmed. There is no time-based recovery. The settings/recovery path must be checked before choosing a safe correction (for example, explicit revalidation or clearing the account's auth block after the key is replaced). |
| Z-04 | Product decision accepted; implementation in progress | Message-level generation-settings snapshots are omitted from backup export/import | `MessageEntity` defines `generationSettingsJson`; archive version 1 does not serialize or restore it. | User approved preserving per-message snapshots while continuing to exclude per-model settings and credentials. Implement version 2 with version 1 import compatibility and regression tests. |
| Z-05 | Low / hardening | Release build does not enable code/resource shrinking | `app/build.gradle.kts` — release build sets `isMinifyEnabled = false`. | Confirmed configuration. This is not by itself a functional defect or proof of a security vulnerability. Assess size, startup, and obfuscation requirements before changing it. |
| Z-06 | Medium | Image thumbnails decode the full original bitmap | `app/src/main/java/com/ahmedbadr/myai/MyAiApp.kt` — `ImageAttachmentThumbnail` reads the original file and calls `BitmapFactory.decodeByteArray` without bounds-only sampling or downsampling, then displays it at 76 dp. | Confirmed inefficient decode path. A compressed image up to 8 MB can expand to a much larger bitmap in memory; profile on low-memory devices and use sampled decoding if measurements support it. |

## Test and CI evidence

- The latest successful **Android APK** workflow inspected is run `49909265843` (2026-12-16). Its JVM unit-test step `:app:testDebugUnitTest` passed, and the signed Release APK build passed.
- The workflow step for Android instrumentation tests was **skipped** in that run. The workflow runs those only on an explicit manual dispatch with `run_instrumentation=true`.
- Existing unit tests cover request-body image validation, stream parsing, Live Transcription protocol parsing, and backup archive round-trips. However, the image request test exercises a single user turn; it does not test the historical multi-turn aggregate boundary.
- The backup archive tests verify conversation/message basics and image references, but do not verify `generationSettingsJson`.
- No `SmartApiPoolTest.kt` exists in the current test tree; the 401 permanent-block behavior has no dedicated unit test.
- The Live Transcription tests validate protocol parsing, not the UI callback's string concatenation in `MyAiApp.kt`.
- The thumbnail decode path is in a Compose UI function and has no targeted bitmap-sampling or memory regression test.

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
- For the 12 MB image limit, decide whether the intended product rule is for the entire request or only newly selected images. If it applies to the entire request, provide clear pre-send feedback when historical attachments push the request over the cap; do not simply remove validation.
- For HTTP 401, do not silently retry a known invalid key indefinitely. Provide a deliberate recovery path after the user replaces or validates the credential.
- For backup snapshots, decide whether the backup contract should preserve message-level generation settings. If yes, version the archive format and add compatibility tests before changing it.

## Audit status

**Preliminary — not a complete audit.** Six source behaviors/configurations are confirmed, but Z-01, Z-04, and Z-05 require product or release-policy decisions before being classified as defects. Z-02, Z-03, and Z-06 are actionable source defects/risks. Runtime and device verification remain outstanding.

**No application code was changed. No pull request was opened.**

## Ongoing implementation and verification log

This section is maintained as work progresses. A finding is moved to **Completed** only after the relevant change is merged into `main` and the available verification evidence is recorded. A merged code change is not described as device-tested unless the user or a recorded test run confirms that.

| Audit item | Current status | Completion record |
|---|---|---|
| Z-02 — Live transcription newline separator | **Completed** | Fixed and merged in PR [#7](https://github.com/ahmed-badr-0111/ZUNO/pull/7), merge commit `5f0b758d`. |
| Z-03 — HTTP 401 account recovery | **Completed** | Recovery after API-key replacement implemented and merged in PR [#7](https://github.com/ahmed-badr-0111/ZUNO/pull/7), merge commit `5f0b758d`. The PR records passing JVM tests and user-confirmed on-device checks. |
| Z-06 — Thumbnail bitmap downsampling | **Completed** | Sampled decoding implemented and merged in PR [#7](https://github.com/ahmed-badr-0111/ZUNO/pull/7), merge commit `5f0b758d`. |
| Image attachment lifecycle during message editing | **Completed** | Original files are retained until edit persistence succeeds; draft cleanup is success-gated. Merged in PR [#8](https://github.com/ahmed-badr-0111/ZUNO/pull/8), merge commit `5d62624f`; JVM lifecycle tests were added. |
| Conversation-wide Gemini image context budget | **Completed** | Newest-first selection and request-wide 4-image / 12 MB budget merged in PR [#9](https://github.com/ahmed-badr-0111/ZUNO/pull/9), merge commit `91bd4d74`; omitted historical images remain stored. |
| Compose screen recreation while generation is active | **Completed** | Activity-retained `GenerationViewModel` merged in PR [#11](https://github.com/ahmed-badr-0111/ZUNO/pull/11), merge commit `66f0ed8d`. PR CI #33 passed; user confirmed rotation, continued generation, stop, partial-save, and retry checks on device. Process-death recovery remains out of scope. |

### Current investigation: Compose recreation during generation

**Source observations (main, reviewed 2026-12-17):**
- The active conversation ID and selected image draft are held in ordinary Compose `remember` state, so they are not restored by the normal saved-state mechanism after Activity recreation.
- Streaming state and the Job handle are also held in ordinary `remember` state.
- `startStreaming` launches the request in the composition-bound `rememberCoroutineScope`. The code handles `CancellationException` and updates transient UI state, but that state belongs to the composition being destroyed.
- The user message is appended to local storage before the network stream starts. The assistant response is saved only after the stream completes, so a canceled stream may leave the user turn persisted without the completed assistant turn.

**Not yet established:**
- The exact device-visible behavior on supported devices (including whether rotation reproduces consistently).
- Whether any separate lifecycle path restores the relevant conversation/request state before the Compose screen is rebuilt.
- The exact impact on draft text, selected image files, partial generated text, and retry affordances after recreation.

**Next verification steps:**
1. **Completed:** inspected the stream client's cancellation path. The callbackFlow's awaitClose cancels its worker and disconnects the HTTP connection.
2. **Completed:** inspected the repository test tree and app test dependencies. There are JVM unit tests and Android instrumentation tests for Room/Keystore/API-key recovery, but no Compose UI/lifecycle test files or Compose UI test dependencies are currently present. A genuine Activity-recreation test would require additional test infrastructure and likely an emulator.
3. Confirm the exact user-visible result with a focused device reproduction if required; do not consume emulator Actions minutes without a test that materially proves the behavior.
4. Only after validation, propose the smallest fix and its regression test. Do not move long-running generation into a new service or redesign the app as part of this finding.

### Audit maintenance rule

For every subsequent audit task, update this log in the same change set as its implementation or verification result:
- Record the finding as **Completed** only after it is merged into `main`.
- Record tests and device confirmation separately.
- Keep unresolved or decision-dependent items open; do not repeat completed items as future work.
- Preserve the original Gemini finding IDs and clearly label any new investigation that is not itself a confirmed Gemini finding.


**Investigation update (2026-12-17):** The streaming client's cancellation path has now been inspected. `callbackFlow.awaitClose` explicitly cancels the IO worker and disconnects the HTTP connection. Combined with the composition-bound Job and transient state in `MyAiApp.kt`, the lifecycle risk is now source-confirmed; device-level reproduction remains pending. This is not marked as a completed fix.


**Test-infrastructure check (2026-12-17):** The repository currently has JVM unit tests plus Android instrumentation tests for Room, Keystore, and API-key recovery. No Compose UI/lifecycle tests or Compose UI test dependencies were found. Therefore, a true Activity-recreation regression test cannot honestly be represented by a plain JVM unit test; adding one would require explicit test-infrastructure changes and likely emulator execution. Avoid adding emulator usage until the smallest useful test scope is agreed.



**Lifecycle architecture review (2026-12-17):** Further source inspection confirms that `MainActivity` does not declare configuration-change handling in the manifest and does not override configuration callbacks; it simply calls `setContent { MyAiApp() }`. The app's streaming coroutine is launched from the composition's `rememberCoroutineScope`, and the Gemini client's `callbackFlow.awaitClose` cancels its IO worker and disconnects the HTTP connection. Therefore, when the Activity is recreated for a configuration change, the old composition is disposed, its scope is cancelled, and the active HTTP stream is cancelled by design. This is a source-level causal chain, not yet a device reproduction.

The send path also has a second composition-bound launch: `startSendingDraft()` launches conversation creation / message preparation in the same scope before it calls `startStreaming()`. The user turn is persisted by the repository before network collection; the assistant turn is persisted only after a completed stream. Cancellation between these stages can leave a persisted user turn without a completed assistant response. The in-memory retry context and partial stream text are also composition state.

**Architecture constraint:** `MyAiApp.kt` currently constructs the database, repositories, image store, API pool, and clients with `remember` inside the composable. `app/build.gradle.kts` has no explicit ViewModel or lifecycle-viewmodel-ktx dependency, and the inspected application package has no existing ViewModel/state-holder class. `rememberSaveable` alone cannot keep an in-flight network stream alive: it restores serializable UI values but does not preserve the cancelled coroutine or HTTP connection. Moving only the visible flags into saved state would therefore be an incomplete fix.

**Recommended minimal direction — proposal only, no code changed:** Introduce one narrowly scoped, Activity-retained generation owner (a ViewModel with `viewModelScope`, created with a small factory using the existing repository dependencies) for the send operation and its durable UI state: active conversation ID, generation status, accumulated partial text, and retry context. The owner should receive the already-created repository/services from the composable rather than trigger a broad dependency-injection rewrite. The composable observes its state and sends start/stop intents. Preserve the existing user-visible stop/partial-save/retry behavior. Keep unsent image draft ownership in the UI initially; do not serialize image bytes into `SavedStateHandle`. After process death, the ViewModel and active HTTP request cannot be assumed to survive; restore the conversation selection from saved state and expose a clear interrupted-generation/retry state rather than claiming the stream continues. A separate decision is still needed on how to represent an interrupted user turn if the process dies after persistence.

**Test strategy proposal:** First add a small JVM-testable generation-state/operation abstraction if it can verify ownership, cancellation, completion, and partial-response state without Android UI dependencies. That test does not prove Activity recreation. A single focused Activity-recreation instrumentation test would ultimately be the only direct automated proof of the rotation behavior; do not add Compose UI test infrastructure or run emulator Actions until the proposed scope and cost are approved.

**Current status:** Source cause and cancellation chain are confirmed; proposed fix is not implemented; device reproduction and Activity-recreation test remain pending. No app source, Gradle file, manifest, or workflow was modified.


## Generation lifecycle implementation update — 2026-12-17

**Status: merged into `main` and verified.**

- Replaced the composition-owned generation job with an Activity-retained `GenerationViewModel` owner. The ViewModel owns its coroutine scope, active send job, selected conversation ID, sending flag, accumulated stream text, retry context, partial-save state, generation error, and memory-suggestion status.
- Moved draft-send preparation and regeneration preparation into the same retained owner scope so those steps are not cancelled merely because the screen composition is recreated.
- Kept the existing Gemini repository methods, retry/partial-save behavior, image attachment storage, and API-key ownership unchanged. The ViewModel receives the existing repositories/services through a small factory; no dependency-injection redesign was introduced.
- `MainActivity` and the manifest were not changed. The implementation relies on the standard Activity ViewModelStore retention behavior during configuration recreation.
- Added this audit branch to the Android build workflow push filter so the normal JVM unit-test + signed release build can validate this branch. The workflow's emulator/instrumentation step remains opt-in and was not enabled.
- No process-death continuity is claimed: the ViewModel scope and active HTTP stream do not survive process death. The existing fresh-launch behavior remains; a process-death recovery/retry affordance is still an explicit unresolved follow-up and must not be marked complete.
- Device verification requested from the user: start a long response, rotate the phone while text is streaming, confirm the same conversation remains selected and the response continues without restarting; then stop a second response after rotation and confirm partial text can still be saved or retried. These tests require no emulator.
- **CI verification completed:** workflow run [#32](https://github.com/ahmed-badr-0111/ZUNO/actions/runs/50064350649) on commit `08cecf26e780000893135a5aec7c1974e7099c756d99031d26f09941199b8433` succeeded. JVM unit tests, signing-secret validation, signed Release APK build, schema upload, and APK upload all passed. The opt-in Android instrumentation step was skipped by workflow configuration.
- **Device verification completed (user-confirmed 2026-12-17):** user reports all planned phone checks passed, including rotation during active generation, continued response in the same conversation, stop after rotation, partial-response save, and retry. This is user-reported device evidence, not an automated instrumentation result.
- **Release artifact:** `My-AI-release-apk` uploaded successfully for run #32 (artifact ID `17121773445`; SHA-256 `46ec28875ef825bb5d5d88d6aad1231243b53213dd75dcd6b34fb093cadc66cd`; expires 2026-12-31).
- **Merge completed:** PR [#11](https://github.com/ahmed-badr-0111/ZUNO/pull/11) was squash-merged into `main` on 2026-12-17 after explicit user approval. Merge commit `66f0ed8d8119f51a49a3728a0064abac138a4e3ea27b58dde2cd09fb2919b453`. PR workflow [#33](https://github.com/ahmed-badr-0111/ZUNO/actions/runs/50067102978) completed successfully; JVM tests and signed Release build passed; opt-in instrumentation tests were skipped. The `main` branch head was verified to equal the merge commit.


**Audit log correction (2026-12-17):** The earlier lifecycle section recorded the pre-PR state and is superseded by the merge record above. PR #11 is merged; the generation lifecycle item is now **Completed** under the audit maintenance rule. The only stated lifecycle limitation is process-death continuity, which was not part of this fix.


## Backup settings decision and implementation — 2026-12-17

**Product decision:** The user approved preserving each message's `generationSettingsJson` in exported backups. This is distinct from saved per-model settings: backups continue to exclude API accounts, API keys, and the `model_settings` records.

**Implementation scope on branch `fix/backup-message-generation-settings`:**
- Write archive format version 2 and include the optional `generationSettingsJson` value on each message.
- Import both versions 1 and 2. Version 1 messages receive `null` for this field and retain the existing regeneration fallback behavior.
- Preserve the settings JSON snapshot as stored; do not reinterpret or normalize it during archive import.
- Add a version 2 round-trip test and a handcrafted version 1 compatibility test.
- Update README backup-contract documentation.
- Add this feature branch to the workflow push filter so the JVM tests and signed Release build run without requiring a pull request.

**Verification status (2026-12-17): Completed — merged into `main`.**

- PR [#12](https://github.com/ahmed-badr-0111/ZUNO/pull/12) was squash-merged after explicit user authorization. Merge commit: `35e808f19f096ad3b2cfd0cb4e32541724a8f41fd3601d7e0ec7e9fda16faaa1`.
- PR workflow [#36](https://github.com/ahmed-badr-0111/ZUNO/actions/runs/50071823054) completed successfully on the final PR head. JVM unit tests, signing-secret validation, signed Release APK build, Room schema upload, and APK upload passed. The opt-in instrumentation step was skipped by workflow configuration.
- The user independently confirmed that the Release build succeeded and multiple on-device tests passed.
- GitHub confirmed PR #12 is merged and the `main` branch head equals the merge commit.
- **Final status: Completed.** The instrumentation step remains an explicit CI limitation, not a claimed passing test.


**Process-death recovery follow-up (2026-12-17, source inspection on `main`):** The retained generation owner resolves Activity configuration recreation, but it does not provide process-death recovery. The ViewModel's `generationScope` is an in-memory `CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)`, and `onCleared()` cancels it. The selected conversation ID, retry context, partial streaming text, and sending state are also in-memory Compose/ViewModel state; a new process creates a new owner with a null selected conversation ID. The app comment explicitly describes a fresh launch as starting without an active conversation.

The persistence boundary is now clearer from the repository implementation: `GeminiChatRepository.streamMessage()` writes the user message to Room with status `complete` before it begins collecting the network stream. A model message is written only after the stream finishes successfully; an explicitly saved partial response is written with status `partial`. Therefore, if Android kills the process during generation, the user turn and its image metadata remain persisted, but the in-memory partial output/retry context are lost and there is no persisted "interrupted generation" marker. On the next fresh launch, the user must reopen the saved conversation from history. If the interrupted user turn has no assistant response, the current message UI exposes the normal user-message edit action, but no dedicated interrupted-turn/retry affordance; the regenerate action is attached to an existing assistant message.

**Assessment:** This is a confirmed recovery/UX gap after process death, not a regression in the already-merged Activity-rotation fix. The current code does not delete the persisted user turn or its saved attachments during this path. It also does not persist streamed partial text automatically, consistent with the existing explicit-save-only policy. Do not claim the in-flight HTTP request or partial text survives process death.

**User decision (2026-12-17): Option A approved.** Keep the fresh-launch model; do not restore the last selected conversation automatically.

**Implementation on branch `fix/retry-interrupted-generation`:**
- Detect a conversation whose final stored turn is an unanswered user message, or whose final model message is explicitly marked `partial`.
- Show an in-chat "Response interrupted" notice and Retry action when that conversation is reopened from history.
- Retry through `GeminiChatRepository.retryLastMessage()`, which reuses the stored user turn rather than appending a duplicate.
- Reuse the saved user message's model ID, generation-settings snapshot, and attachment metadata. The currently selected API account is used because account IDs are not persisted with messages.
- Add JVM regression tests for unanswered user turns, saved partial replies, completed replies, empty chats, and latest-turn selection.
- No Room schema, automatic conversation restoration, or automatic partial-text persistence is introduced.

**Verification status:** Implementation committed to the feature branch; PR and CI verification pending. Do not mark complete until CI and review are successful and the change is merged with user approval.


## Process-death interrupted-generation recovery — 2026-12-17

**Status: Completed — merged into `main`.**

- User selected Option A: retain the fresh-launch behavior; do not automatically restore the last selected conversation.
- Added detection of the latest unanswered user turn, including a turn followed by a saved partial assistant response.
- Added an in-conversation “Response interrupted” notice and Retry action when the saved conversation is reopened.
- Retry reuses the existing user message and its original model ID, generation-settings snapshot, and attachment metadata; it does not append a duplicate user message. The currently selected API account is used because account identity is not stored per message.
- No Room schema change, automatic partial-text persistence, or automatic conversation restoration was introduced.
- Added five JVM regression tests for unanswered turns, saved partial responses, completed responses, empty conversations, and selecting the latest unanswered turn.
- PR [#13](https://github.com/ahmed-badr-0111/ZUNO/pull/13) merged on 2026-12-17. Merge commit: `297593f877cedc77cfbe18a68a743360dd9c66fcb398f0a81f02a97b7471ff4e`. GitHub confirmed `main` points to this merge commit.
- CI workflow [#39](https://github.com/ahmed-badr-0111/ZUNO/actions/runs/50076922537) succeeded: JVM unit tests, signed Release APK build, signing-secret validation, schema upload, and APK upload passed. Opt-in Android instrumentation tests were skipped.
- **Device verification completed (user-confirmed 2026-12-17):** user reports the build succeeded and the feature works well. This is user-reported device evidence, not an automated instrumentation result.
- **Final status: Completed.** The original limitation remains: an interrupted partial response is not automatically persisted; retry starts the turn again using the persisted user message.


## Continued audit review — image attachment orphan cleanup (2026-12-17)

**Finding: source-confirmed cleanup gap; implementation not started.**

Evidence reviewed on `main` after PR #13:
- `GeminiImageAttachmentStore` writes each imported image as a UUID-named `.img` file under the app-private `filesDir/chat-images` directory. The class validates and deletes only explicitly supplied references; it has no directory reconciliation or stale-file pruning method.
- `MyAiApp.kt` deletes known draft files when the user removes/discards a draft, deletes attachments after conversation deletion, and cleans up attachments removed by edit/regeneration. Backup-import failure also deletes files restored during that failed import.
- There is no startup sweep in the reviewed app initialization that compares files in `chat-images` with attachment references persisted in Room.
- A process death after an image is copied into private storage but before its metadata is committed to a message can therefore leave an unreferenced file. A selected image draft is held in Compose memory; process death drops that draft state but does not itself remove its copied file. Repeated abandoned drafts can accumulate private cache-like storage.

**Assessment:** This is a confirmed orphan-file lifecycle gap at the source level. The exact amount of storage accumulated on real devices has not been measured. It does not indicate exposure outside the app sandbox, and it is not evidence that referenced user attachments are deleted.

**Recommended minimal correction — proposal only:** After Room is ready at startup, collect all valid attachment file names referenced by persisted messages, then remove only UUID `.img` files in `chat-images` that are not referenced. Keep the operation on `Dispatchers.IO`, make deletion best-effort, and test that referenced files survive while abandoned/unreferenced files are removed. Do not prune during backup import or while a draft is being created. Consider a small age grace period if initialization can overlap any file-producing workflow.

**Status:** Confirmed by source review; storage impact not profiled; fix not implemented; no PR opened. Per the project rule, no code change is made until the proposed behavior is reviewed and approved.

## Remaining audit queue after PR #13

| Item | Current assessment | Next action |
|---|---|---|
| Image attachment orphan cleanup | **Implementation in PR #14; CI and review pending.** | Verify JVM tests and signed Release build, then request user review; do not merge without separate approval. |
| Z-05 — release shrinking disabled | Confirmed build configuration, not a functional defect by itself. | Keep unchanged unless APK size, reverse-engineering resistance, or release policy supplies a concrete requirement; compare release artifacts before any R8 change. |
| Gemini Live voice lifecycle/races | Source contains explicit stop paths for Activity backgrounding, selected-conversation changes, explicit end-call, setup/session timeout, and audio focus loss. JVM tests cover protocol parsing and bounded audio framing, but do not exercise Android audio resource races. No race is confirmed by current source-only evidence. | Continue targeted review of start/mute/stop concurrency and lifecycle behavior; require device reproduction before classifying a user-visible defect. |
| Gemini stream protocol edge cases | Parser and client have focused unit tests for visible text, thought filtering, final chunks, API errors, prompt blocking, usage metadata, and SSE completion. | Inspect untested multi-candidate/finish-reason and truncated-SSE cases; do not change behavior without an API-contract reason and regression fixture. |
| Edge-to-edge / keyboard insets | Existing `setDecorFitsSystemWindows(window, true)` is not alone proof of a layout defect. | Defer unless a supported-device layout issue is reproduced. |
| Broader privacy/performance and TTS cleanup | TTS player is released by a Compose `DisposableEffect`, removes its temporary WAV on completion/error/stop, and clears stale matching files at initialization. No specific defect confirmed in this pass. | Continue only where a concrete source path or reproducible issue warrants it. |

**Audit remains open.** PR #13 is merged and the process-death recovery item is complete; the remaining queue above is not marked complete.


**Additional confirmed deletion-order hazard (same image-storage area):**
- In the conversation-delete confirmation handler in `MyAiApp.kt`, attachment files are deleted first; only afterward does the coroutine call `localData.deleteConversation(deletingId)`, which removes the Room conversation and cascades its messages.
- If the process is killed or the database deletion fails after the image files have been removed, the conversation can remain in Room while some or all of its referenced attachment files are missing. This is the unsafe direction for a non-transactional database/filesystem operation.
- **Recommended ordering:** first commit the Room conversation deletion, then best-effort delete the collected image files. If the process dies after the Room commit, the result is only orphaned files, which the proposed startup reconciliation can safely remove; it will not leave a live conversation pointing at deleted images.
- This should be handled together with orphan-file reconciliation, with regression tests for both ordering and referenced-file preservation. No source code was changed.


## Image attachment cleanup implementation — 2026-12-17

**Status: implementation verified; CI successful and user device test confirmed; awaiting review/merge approval.**

User approved the focused correction after source review. The implementation on branch `fix/image-attachment-orphan-cleanup` is scoped to the two confirmed lifecycle hazards:

- Conversation deletion now reads and returns its message metadata while deleting the Room conversation inside a Room transaction. The UI removes image files only after that database operation succeeds. If Room deletion throws or the process stops before its commit, the files are not touched; if the process stops after commit, any remaining files are harmless orphans.
- Startup reconciliation runs only after the conversation stream has delivered its initial non-null state. It derives referenced filenames from persisted conversation messages and asks the image store to remove only unreferenced, app-generated UUID `.img` files older than a 24-hour grace period. If any stored attachment metadata cannot be decoded, that startup sweep is skipped rather than risking deletion of a referenced file. Unexpected filenames are not eligible, and cleanup is best-effort on `Dispatchers.IO`.
- The age grace period protects newly copied images whose message metadata has not yet been committed and prevents startup cleanup from racing with a current draft/import operation. This is deliberately conservative: a stale orphan younger than 24 hours remains until a later app start.
- JVM tests cover preserving referenced files, ignoring recent files and unexpected filenames, selecting an old orphan, database-before-files ordering, and skipping cleanup when the database deletion fails.
- The Android build workflow push filter includes this branch so the regular JVM tests and signed Release APK build can run. Instrumentation remains opt-in and will not be described as passed unless actually run.

**Verification:** GitHub Actions PR workflow #48 completed successfully, including JVM unit tests and signed Release APK build; opt-in Android instrumentation tests were skipped. User confirmed the Release build succeeded and the app works well on their device. No merge to `main` has been authorized or performed.


## PR #14 merge and verification update — 2026-12-17

**Status: Completed — merged into `main`.**

- PR [#14](https://github.com/ahmed-badr-0111/ZUNO/pull/14) was squash-merged after explicit user authorization.
- Merge commit: `8e88cc78c1a744acd0259f5d713d4e8cab5357175c3192bf8fd58c3aecc899cd`.
- GitHub Actions workflow [#48](https://github.com/ahmed-badr-0111/ZUNO/actions/runs/50084677029) completed successfully. JVM unit tests, signing-secret validation, signed Release APK build, Room schema upload, and APK upload all passed. Android instrumentation tests were skipped because the workflow keeps them opt-in; they are not claimed as passed.
- User confirmed the build succeeded. The user had previously confirmed the app works well on-device after this change.
- The change moves conversation deletion to a Room-first transaction and only then performs best-effort attachment-file cleanup. Startup reconciliation keeps referenced files and prunes only stale, unreferenced UUID image files older than 24 hours. Malformed metadata causes the startup sweep to be skipped safely.
- **Final status: Completed.** The PR is closed as merged; no pending merge approval remains.

### Updated remaining audit queue

| Item | Current assessment | Next action |
|---|---|---|
| Image attachment orphan cleanup | **Completed — PR #14 merged.** | No further work unless a device issue is reported. |
| Z-05 — release shrinking disabled | Confirmed build configuration, not a functional defect by itself. | Leave unchanged absent a concrete APK-size, startup, or release-hardening requirement. |
| Gemini Live voice lifecycle/races | No race confirmed yet. | Inspect start/mute/stop concurrency and callback ordering; require a reproducible defect before changing behavior. |
| Gemini stream protocol edge cases | Existing focused tests cover common stream cases. | Inspect multi-candidate/finish-reason and truncated-SSE handling; add fixtures only where the API contract demonstrates a gap. |
| Edge-to-edge / keyboard insets | No reproducible layout defect established. | Defer pending a supported-device reproduction. |
| Broader privacy/performance and TTS cleanup | No concrete defect confirmed in this pass. | Continue only where a source path or reproducible issue warrants it. |

**Audit remains open.** PR #14 is complete; the next active review targets are Gemini Live Voice concurrency and Gemini streaming protocol edge cases.



## Gemini Live Voice concurrency review — 2026-12-17

**Status: source-confirmed lifecycle race; fix not implemented.** This supersedes the earlier queue wording that no race had yet been confirmed.

### Finding LV-01 — Stop can race with audio startup

In `GeminiLiveVoiceClient.kt`, `LiveVoiceSession.startAudio()` (around line 413) sets `ready=true` and then performs several blocking/resource-acquisition operations: changes the global audio mode and speaker route, requests audio focus, creates and assigns an `AudioRecord`, creates and assigns an `AudioTrack`, starts both devices, launches capture/playback jobs, and posts `onReady()`. The stop path (around line 651) independently sets `stopped=true` and launches cleanup on the session IO scope. There is no shared mutex or repeated stopped-state check coordinating the complete startup sequence with stop/failure cleanup.

A stop/failure arriving after the initial `stopped.get()` check but while `startAudio()` is still acquiring resources can therefore let cleanup observe null/not-yet-assigned resources and finish before startup subsequently assigns or starts them. That creates a source-level possibility of audio resources or jobs being started after the session has entered its stopped state. This is a concurrency defect in lifecycle coordination; its device frequency/visible impact has not been measured.

### Finding LV-02 — Only the most recent mute transition is joined during stop

`setMuted()` launches a new coroutine for each transition and overwrites the single `muteTransitionJob` field. The mutex serializes the transitions, but does not prevent earlier queued/active jobs from existing. `stop()` and `fail()` cancel/join only the Job currently stored in that field. With rapid mute/unmute calls, an earlier transition can therefore be absent from the tracked Job when cleanup begins. The shared `recorder` and audio effects can then be stopped/released by both paths or touched after cleanup has advanced. The current tests do not exercise this interleaving.

### Existing test coverage reviewed

- `GeminiLiveVoiceClientTest.kt` covers server-message parsing, setup/audio message construction, PCM splitting, and bounded frame/queue constants.
- Those tests do not instantiate a live session or exercise concurrent `startAudio`, `setMuted`, `stop`, and `fail` operations. The finding is based on source ordering and shared mutable resource ownership, not a claimed device reproduction.

### Minimal correction proposal — not approved or implemented

1. Put the complete audio startup and teardown lifecycle behind one session-level mutex/state machine, with a final stopped check before publishing/starting each acquired resource and before launching capture/playback jobs or dispatching `onReady()`.
2. Track all mute-transition work under the same lifecycle serialization rather than retaining only the last Job; stop/fail must prevent queued transitions from starting and await any active transition before releasing shared resources.
3. Keep stop/fail idempotent and make resource ownership transfer explicit so every acquired `AudioRecord`, `AudioTrack`, effect, and audio-focus change is released/restored exactly once.
4. Add deterministic JVM-testable lifecycle coordination tests using fake resource operations; add a focused Android device stress check for Start/Stop during setup and repeated rapid Mute/Unmute/End.

No application source or test code was changed for this finding. Per the project review-first rule, implementation awaits review/approval of this proposal.

## Gemini stream protocol review — 2026-12-17

**Status: no confirmed SSE parser defect in the reviewed paths; coverage gaps recorded.**

- `GeminiStreamParser.parse()` intentionally selects candidate index 0. The request does not set `candidateCount`, so the API default of one candidate applies in the current request path; handling multiple candidates is not currently a demonstrated product requirement or defect.
- The SSE reader accumulates consecutive `data:` lines with newline separators, dispatches on blank lines, and flushes a final pending event at EOF. It rejects a stream that ends without either a candidate finish reason or the literal token [DONE], and rejects a response with no visible text. These behaviors are internally consistent with the current single-candidate text-generation request.
- Existing tests cover ordinary visible text, thought-part filtering, finish reason, API errors, prompt blocking, usage metadata, and a usage-only final chunk. There is no captured fixture for multiline JSON SSE data, [DONE] without a finish reason, or a stream truncated mid-JSON; those remain useful regression cases but are not presently classified as defects.
- **Separate consistency concern for follow-up:** `GeminiStreamParser.parse()` filters parts with `thought=true`, while `GeminiGenerateContentClient.parseCompleteResponse()` currently concatenates all text parts without that filter. Before changing it, verify whether the non-streaming `generate()` path is used with models/settings that can return thought parts; if so, add a fixture proving the intended user-visible behavior and apply the same filtering rule.

**Current next action:** Review and approve the minimal Live Voice lifecycle correction proposal before implementation. Keep the parser edge cases as test-only follow-up unless a captured API response demonstrates incorrect behavior.



**Stream/non-stream thought filtering follow-up (2026-12-17):** The previously noted consistency concern is now source-confirmed as an actionable behavior mismatch. `GeminiChatRepository.sendMessage()` calls `GeminiGenerateContentClient.generate()` on its non-streaming path (around line 56). `ModelCapabilityRegistry` marks multiple Gemini models as supporting `includeThoughts`, and request construction forwards `settings.includeThoughts=true` as `generationConfig.thinkingConfig.includeThoughts`. The streaming parser explicitly excludes parts with `thought=true`, but `parseCompleteResponse()` appends every text part without checking that flag. Therefore, when a supported model returns thought parts on this non-streaming path with the setting enabled, those parts can be included in the persisted/displayed assistant answer. This is a source-proven filtering inconsistency; a captured API fixture is still needed to verify exact response shape and lock the regression test.

**Minimal correction proposal — not implemented:** Apply the same `thought=true` exclusion in `parseCompleteResponse()` and add a complete-response fixture containing one thought part plus visible text. Preserve existing behavior for responses without the thought marker. This can be a separate, small parser correction and does not require changing the streaming path.

## Gemini Live Voice lifecycle correction — 2026-12-17

**Status: implementation on feature branch; PR #15 open; CI and device verification pending. No merge authorized.**

Implemented on `fix/gemini-live-audio-lifecycle`:

- Added `LiveVoiceAudioLifecycle`, a session-scoped coordinator with one mutex for audio startup, mute/unmute transitions, and final cleanup. The stopped flag is set synchronously, before asynchronous cleanup begins.
- Moved audio startup into the serialized lifecycle. The code checks the stopped state after resource acquisition and before starting the player/recorder, launching capture/playback jobs, and dispatching `onReady`. The main-thread callback also rechecks the stopped state when it runs.
- Removed the single `muteTransitionJob` field. Mute/unmute transitions now use the same serialized gate; queued transitions are skipped after stop/failure, and a recorder acquired during an unmute that races with stop is released before returning.
- Unified stop/failure audio resource teardown. Cleanup waits for any active lifecycle transition, stops capture, pauses playback, joins audio jobs, releases recorder/player/effects, clears queued PCM, and restores audio focus/routing.
- Added two deterministic JVM tests: stop gating while startup is in flight and serialization order between active transitions and cleanup.

**Verification:** PR [#15](https://github.com/ahmed-badr-0111/ZUNO/pull/15) is open against `main`. GitHub Actions workflow run [#50](https://github.com/ahmed-badr-0111/ZUNO/actions/runs/50088907748) was observed in progress during initial verification. Follow-up commits tightened the stop/start checkpoints and kept stop signaling non-blocking; the final branch head still requires a fresh CI result. Android device stress verification is still required for Start/Stop during setup and rapid Mute/Unmute/End. Do not mark complete or merge until CI is green, the user verifies the build/device behavior, and the user separately approves merge.

**Review caveat:** The JVM tests exercise the shared lifecycle coordinator deterministically, not Android's actual `AudioRecord`/`AudioTrack` implementations. Device verification remains necessary.


## PR #15 merge and Gemini Live Voice verification — 2026-12-17

**Status: Completed — merged into `main`; CI and user device verification confirmed.**

- PR [#15](https://github.com/ahmed-badr-0111/ZUNO/pull/15) was squash-merged after the user's explicit authorization.
- Merge commit: `2d87b56006ae0dccfc4c91fdb46cb23e8f85061cf649d0260862d4e273ba673b`.
- GitHub Actions workflow [#55](https://github.com/ahmed-badr-0111/ZUNO/actions/runs/50089569165) completed successfully. JVM unit tests, signing-secret validation, signed Release APK build, Room schema upload, and APK upload passed. Android instrumentation tests were skipped by the workflow's opt-in setting and are not claimed as passed.
- User explicitly confirmed both the build and phone testing succeeded.
- The merged change serializes Live Voice audio startup, mute/unmute transitions, and cleanup through a session lifecycle coordinator; stop/failure is marked synchronously, queued transitions are gated, and acquired audio resources are released through the shared cleanup path.
- Two deterministic JVM lifecycle coordination tests were added. They do not emulate Android AudioRecord/AudioTrack; the user's successful phone test supplies separate device-level verification.
- **Final status: Completed.** LV-01 and LV-02 are resolved in `main`; no additional work is currently queued for this finding.

**Correction to the earlier pending-status note:** The earlier PR #15 section describes the state before final CI and device verification. This section supersedes its “pending” and “do not merge” status.

## Gemini non-streaming thought-part filtering — follow-up source review (2026-12-17)

**Status: source-confirmed behavior mismatch; minimal fix not yet implemented.**

Reviewed current `main` source after PR #15:

- `GeminiGenerateContentClient.buildRequestBody()` forwards `includeThoughts=true` into `generationConfig.thinkingConfig` for models whose registry capability allows it.
- `ModelCapabilityRegistry` currently enables `supportsIncludeThoughts` for multiple Gemini chat models, including the 3.x Flash/Flash-Lite entries and the configured 2.5 Flash-Lite entry.
- The streaming path delegates each response payload to `GeminiStreamParser.parse()`; that parser excludes any part whose `thought` flag is true.
- The non-streaming `generate()` path instead calls `parseCompleteResponse()`, which currently appends every part's `text` without checking `thought`.
- Therefore, if the API returns thought-marked text parts on a supported non-streaming request with the option enabled, those parts can enter the persisted/displayed assistant answer. The inconsistency is directly established by source; the exact response fixture and regression test are still missing.

**Smallest proposed correction — review required before implementation:**

1. In `parseCompleteResponse()`, skip a part when `optBoolean("thought", false)` is true, matching the streaming parser.
2. Add a complete-response JSON fixture containing one thought-marked text part and one visible text part; assert only visible text is returned.
3. Add/retain a compatibility assertion for a response whose parts omit the `thought` property, ensuring ordinary text remains unchanged.
4. Keep the change isolated to the non-streaming parser and its unit tests; do not alter request settings, streaming behavior, or model capability declarations.

**Risk/impact:** This is a correctness/privacy-of-reasoning presentation issue, not evidence that hidden reasoning is always returned. It occurs only if the service includes thought-marked parts in the complete response and the non-streaming parser receives them. No captured production response was available during this source pass.

**Current status:** User approved the minimal correction. The parser now skips `thought=true` parts before assembling non-streaming text. Two JVM regression tests cover exclusion of thought-marked content and preservation of ordinary parts without a thought marker. The parser method is `internal` solely to make this focused behavior directly testable. The change is isolated to complete-response parsing; request construction, model capabilities, and streaming parsing are unchanged. CI and review PR are pending.

### Updated remaining audit queue

| Item | Current assessment | Next action |
|---|---|---|
| Gemini Live Voice lifecycle races (LV-01/LV-02) | **Completed — PR #15 merged; workflow #55 passed; user confirmed phone test.** | No further action unless a regression is reported. |
| Non-streaming thought-part filtering | **Implemented on `fix/gemini-nonstream-thought-filter`; two JVM regression tests added.** | Run CI, inspect results, and obtain review through PR; do not merge without separate approval. |
| Gemini SSE edge cases | No confirmed defect in current single-candidate request path. | Keep multiline SSE, truncated JSON, and [DONE]-only cases as coverage candidates; add only contract-grounded tests. |
| Z-05 — release shrinking disabled | Confirmed configuration; no demonstrated product defect. | Defer until a concrete APK-size, startup, or release-hardening requirement exists. |
| Edge-to-edge / keyboard insets | No reproducible defect established. | Defer pending a supported-device reproduction. |
| Broader privacy/performance and TTS cleanup | No specific defect confirmed in this pass. | Continue targeted source review only where a concrete risk is found. |

**Audit remains open.** The non-streaming thought-part filtering correction is implemented on its feature branch and awaits CI and PR review. Merge remains a separate approval step.


## PR #16 merge and non-streaming thought-part verification — 2026-12-17

**Status: Completed — merged into `main`; user build and device verification confirmed.**

- PR [#16](https://github.com/ahmed-badr-0111/ZUNO/pull/16) was squash-merged after the user's explicit authorization.
- Merge commit: `37b3dbf031bd4b623ce657aa30ef9c89a00a2296531face113ab11e4836b909f`.
- The implementation skips complete-response Gemini parts with `thought=true` before concatenating visible text. Parts without a `thought` marker retain the prior behavior.
- Two JVM regression tests cover thought-part exclusion and compatibility with ordinary text parts that omit the marker.
- User explicitly confirmed that the build succeeded and the app test on the phone succeeded.
- GitHub Actions workflow [#50105013705](https://github.com/ahmed-badr-0111/ZUNO/actions) — Android APK: in_progress.
- Android instrumentation tests are not claimed as passed; they remain opt-in unless a corresponding run explicitly records them as successful.
- **Final status: Completed.** The parser correction and regression tests are now in `main`.

**Correction to the earlier pending-status note:** The preceding implementation and queue sections describe the state before merge and device verification. This section supersedes their statements that PR review/merge were pending.

### Updated remaining audit queue

| Item | Current assessment | Next action |
|---|---|---|
| Non-streaming thought-part filtering | **Completed — PR #16 merged; user confirmed build and phone test.** | No further action unless a regression is reported. |
| Gemini Live Voice lifecycle races (LV-01/LV-02) | **Completed — PR #15 merged; workflow #55 passed; user confirmed phone test.** | No further action unless a regression is reported. |
| Gemini SSE edge cases | No confirmed defect in current single-candidate request path. | Keep multiline SSE, truncated JSON, and [DONE]-only cases as coverage candidates; add only contract-grounded tests. |
| Z-05 — release shrinking disabled | Confirmed configuration; no demonstrated product defect. | Defer until a concrete APK-size, startup, or release-hardening requirement exists. |
| Edge-to-edge / keyboard insets | No reproducible defect established. | Defer pending a supported-device reproduction. |
| Broader privacy/performance and TTS cleanup | No specific defect confirmed in this pass. | Continue targeted source review only where a concrete risk is found. |

**Audit remains open.** PR #16 is complete; the next active audit work remains targeted, evidence-based review of the unresolved items above.


## Post-merge CI confirmation and Gemini SSE framing review — 2026-12-17

**PR #16 CI: successful.** The post-merge Android APK workflow [#59](https://github.com/ahmed-badr-0111/ZUNO/actions/runs/50105013705) completed successfully on merge commit `37b3dbf031bd4b623ce657aa30ef9c89a00a2296531face113ab11e4836b909f`. JVM unit tests, signing-secret validation, signed Release APK build, Room schema upload, and APK upload passed. Android instrumentation tests were skipped because the workflow keeps them opt-in. The user separately confirmed that the build and phone test succeeded.

### SSE review result

**Status: no source-confirmed framing defect found in the current REST `streamGenerateContent?alt=sse` reader. Coverage gaps remain.**

Reviewed `GeminiGenerateContentClient.stream()`, `GeminiStreamParser.parse()`, and the current `GeminiStreamParserTest.kt` against Google's documented streaming response shape:

- The reader collects `data:` fields, joins multiple data lines with newline separators, dispatches on blank lines, and dispatches a final pending event at EOF.
- It ignores SSE comments and non-data fields, recognizes the terminal `[DONE]` marker, and also recognizes a candidate's non-empty `finishReason` (excluding `FINISH_REASON_UNSPECIFIED`).
- The parser selects candidate index 0, extracts visible text parts while filtering `thought=true`, and retains `usageMetadata`. A final usage-only chunk can mark completion after visible text has already been emitted.
- A stream ending without a completion marker fails; a stream that completes without any visible text also fails. Malformed/truncated JSON at EOF propagates as a stream error rather than being accepted as complete.
- Google's documented `streamGenerateContent` endpoint returns a stream of `GenerateContentResponse` objects using SSE; the documented response examples include candidate content and finish-reason fields. See [Gemini API endpoint and response overview](https://ai.google.dev/api/generate-content) and [streaming interactions documentation](https://ai.google.dev/gemini-api/docs/streaming).

**Test coverage gaps (not yet defects):**

- Current unit tests exercise JSON payload parsing but do not exercise the HTTP/SSE reader loop itself.
- There are no focused fixtures for multiple `data:` lines in one event, comments/event/id fields between data lines, EOF with a pending complete event, a `[DONE]`-only terminator after visible text, or malformed/truncated JSON at EOF.
- The reviewed module does not currently declare MockWebServer; adding transport tests should avoid introducing a broad networking test dependency if a small pure SSE framing helper can cover the framing contract deterministically.

**Decision:** Do not change the production stream reader based only on these coverage gaps. The next safe step, if approved, is a narrowly scoped extraction of the SSE event framing into a pure helper plus deterministic JVM tests for the cases above. Keep request construction, HTTP behavior, candidate selection, and UI behavior unchanged. No source code was changed during this review.

### Updated audit queue after SSE review

| Item | Current assessment | Next action |
|---|---|---|
| Gemini non-streaming thought-part filtering | **Completed — PR #16 merged; post-merge workflow #59 passed; user confirmed phone test.** | No further action unless a regression is reported. |
| Gemini SSE framing | **No confirmed defect; transport-level regression coverage is missing.** | Await approval for a small pure framing-helper/test-only change; otherwise defer. |
| Z-05 — release shrinking disabled | Confirmed configuration; no demonstrated product defect. | Defer absent a concrete size/startup/release-hardening requirement. |
| Edge-to-edge / keyboard insets | Source review required; no user-visible defect established. | Inspect root Scaffold/inset handling and supported Android 15/16 behavior; do not change layout without a reproducible overlap. |
| Broader privacy/performance and TTS cleanup | No specific defect confirmed in this pass. | Continue targeted source review only where a concrete risk is found. |

**Audit remains open.** No production code was changed in this SSE review.


## Edge-to-edge and keyboard inset source review — 2026-12-17

**Status: source-confirmed IME inset handling gap; user-visible impact still requires device verification. No code changed.**

### Findings

- `app/build.gradle.kts` targets SDK 36 and uses Material 3 Compose.
- `MainActivity.onCreate()` calls `WindowCompat.setDecorFitsSystemWindows(window, true)` and assigns black status/navigation bar colors. Android 15+ enforces edge-to-edge for apps targeting SDK 35+, and the platform documents `setDecorFitsSystemWindows` and status-bar color setters as deprecated/disabled in that environment. Those calls therefore do not establish the intended non-edge-to-edge layout on modern Android.
- The main chat screen uses a Material 3 `Scaffold` with its default `contentWindowInsets`, then applies the returned `innerPadding` to the screen `Column`. This provides the scaffold's configured system-bar insets.
- The composer is inside that content `Column`, but the reviewed `MyAiApp.kt` has no explicit `WindowInsets.ime`, `Modifier.imePadding()`, or equivalent keyboard-inset handling. Material 3's default component insets do not automatically account for IME insets; the platform documentation exposes `imePadding()` as the dedicated way to move/rescale content with the on-screen keyboard.
- The current source therefore has a credible risk that the composer or send control may be covered by the keyboard on Android 15/16 edge-to-edge devices. This is not yet classified as a reproduced UI defect because keyboard/window behavior can vary by device, navigation mode, and window soft-input configuration.

References: [Android 15 edge-to-edge behavior](https://developer.android.com/about/versions/15/behavior-changes-15), [Compose window-inset handling](https://developer.android.com/develop/ui/compose/system/insets-ui), and [Material 3 inset guidance](https://developer.android.com/develop/ui/compose/system/material-insets).

### Required verification before proposing a UI fix

On an Android 15/16 device, test both gesture and three-button navigation if available:
1. Open a new chat, focus the message composer, and open the keyboard.
2. Confirm the complete composer row and send button remain visible above the keyboard.
3. Type a multi-line draft until the composer expands; confirm the final line and send control remain reachable.
4. Repeat in a long conversation and after switching between chat and Settings.
5. Dismiss the keyboard and confirm the content returns without a persistent bottom gap.

**Decision:** Keep this as a source-confirmed inset-handling gap with device impact pending. Do not add `imePadding()` blindly: first verify whether the current device actually obscures the composer, then place the minimal inset modifier at the correct root/container without double-applying the Scaffold's system-bar padding.

### Updated audit queue

| Item | Current assessment | Next action |
|---|---|---|
| Gemini non-streaming thought-part filtering | **Completed — PR #16 merged; workflow #59 passed; user confirmed phone test.** | No further action unless a regression is reported. |
| Gemini SSE framing | No confirmed defect; transport-level regression coverage is missing. | Defer unless the user approves a pure helper plus deterministic JVM tests. |
| Edge-to-edge / keyboard insets | **Source-confirmed missing explicit IME handling; device impact pending.** | Verify composer visibility on Android 15/16 before proposing the smallest layout fix. |
| Z-05 — release shrinking disabled | Confirmed configuration; no demonstrated product defect. | Defer absent a concrete size/startup/release-hardening requirement. |
| Broader privacy/performance and TTS cleanup | No specific defect confirmed in this pass. | Continue targeted source review only where a concrete risk is found. |

**Audit remains open.** No production code was changed in this source review.


## Chat composer keyboard inset fix — 2026-12-17

**Status: implemented on `fix/chat-composer-ime-insets`; PR review and CI pending; not merged. User reproduced the issue on-device:** with the keyboard open, a small part of the composer row/send controls is obscured.

### Minimal source change

- Added Compose `consumeWindowInsets` and `imePadding` to the chat content `Column`, immediately after applying the `Scaffold` `innerPadding`.
- Explicitly consume the already-applied Scaffold padding before applying the IME inset. This prevents the system-bar padding from being counted again while allowing the chat column to resize above the keyboard.
- Kept the change scoped to the chat content container. Settings layout, `MainActivity` window configuration, message rendering, and composer behavior are unchanged.
- The existing weighted `LazyColumn` remains the flexible region, so it should yield vertical space while the composer stays reachable.

### Verification still required

- Run the repository CI and inspect the final branch diff.
- User device test on the same Android 15 Xiaomi device: open keyboard in a new chat and long chat; verify full composer row and send button are visible; expand the draft to multiple lines; dismiss keyboard and verify no persistent bottom gap.
- Also test chat/settings switching and ensure no regression in settings layout.

**Current decision:** no merge until CI succeeds, the user confirms the build/device behavior, and separately authorizes merge. Android instrumentation tests must be reported according to actual workflow results; they are not assumed to have run.

### Updated remaining audit queue

| Item | Current assessment | Next action |
|---|---|---|
| Gemini non-streaming thought-part filtering | **Completed — PR #16 merged; post-merge workflow #59 passed; user confirmed phone test.** | No further action unless a regression is reported. |
| Gemini SSE framing | No confirmed defect; transport-level regression coverage is missing. | Defer unless separately approved. |
| Edge-to-edge / keyboard insets | **User reproduced partial composer obstruction; minimal IME inset fix implemented on feature branch.** | CI, diff review, and user device verification; merge requires separate approval. |
| Z-05 — release shrinking disabled | Confirmed configuration; no demonstrated product defect. | Defer absent a concrete size/startup/release-hardening requirement. |
| Broader privacy/performance and TTS cleanup | No specific defect confirmed in this pass. | Continue targeted source review only where a concrete risk is found. |

**Audit remains open.**


### Follow-up: PR #17 reproduced a layout regression — 2026-12-17

**User device result:** the composer jumps substantially upward when it receives focus and the keyboard opens. This is a confirmed regression in the first PR #17 implementation; that implementation is not acceptable and must not be merged.

**Revised hypothesis and change on the same feature branch:** the chat content was receiving an IME inset through Compose while the window/OS was also changing the available content area. To avoid applying the keyboard movement twice, remove the chat-level `imePadding()` and `consumeWindowInsets(innerPadding)`, restore the original Scaffold content padding, and explicitly set the Activity soft-input mode to `adjustResize`. This delegates keyboard-driven window resizing to one mechanism rather than adding a second Compose padding layer.

**Verification still required:** inspect the updated diff; CI Release build/JVM tests; user device test on the same Android 15 Xiaomi phone for (1) normal focus/open keyboard, (2) multiline composer, (3) long chat, (4) keyboard dismissal/no bottom gap, and (5) chat/Settings switching. This is a hypothesis-driven correction, not a verified fix until device confirmation. Android instrumentation remains unclaimed unless CI actually runs it.

**Merge gate:** PR #17 remains unmerged. User confirmation of the new APK behavior and separate explicit merge authorization are still required.


### Second device result and revised inset placement — 2026-12-17

**User device result for the adjustResize-only revision:** the composer now stays at the bottom in both states, and the keyboard covers it. Therefore, `adjustResize` by itself did not provide a usable IME-aware content boundary on the user's Android 15 device. The second revision is also not acceptable as a fix.

**Next targeted change:** retain explicit `adjustResize` and move Compose IME handling to the outer `Scaffold` boundary (`Scaffold(modifier = Modifier.imePadding())`) instead of applying it to the inner chat `Column`. This makes the Scaffold itself lay out within the IME-adjusted area, so its weighted message list and bottom composer share the reduced height; it avoids directly padding/moving only the inner chat column. This is a testable hypothesis, not a verified fix.

**Required device verification:** confirm the composer is immediately above the keyboard, does not jump to an excessive height, remains usable with multiline drafts and long chats, and returns to the normal bottom position after keyboard dismissal. CI success alone does not establish this behavior. No merge until user confirms the new APK and separately authorizes merge.


## PR #17 merge and chat composer keyboard verification — 2026-12-17

**Status: Completed — merged into `main`; CI passed; user confirmed successful build and working on-device behavior.**

- PR [#17](https://github.com/ahmed-badr-0111/ZUNO/pull/17) was squash-merged after the user's explicit authorization.
- Merge commit: `4bd752f2f771381ab5d5c796b8bd11fe11a7bdbd75a09d1f7c6fe9b495a43d07`.
- Final implementation keeps `android:windowSoftInputMode="adjustResize"` on the Activity and applies Compose `imePadding()` to the outer `Scaffold`, rather than to the inner chat content `Column`.
- This final placement supersedes two rejected iterations: chat-column IME padding caused the composer to jump too far upward; adjustResize alone left the composer underneath the keyboard. The final Scaffold-boundary revision was confirmed by the user to build successfully and work well on the phone.
- GitHub Actions workflow [#50116173930](https://github.com/ahmed-badr-0111/ZUNO/actions/runs/50116173930) completed successfully. JVM unit tests, signing-secret validation, signed Release APK build, Room schema upload, and APK upload passed.
- Android Room/API-key security instrumentation tests were **skipped** by the workflow's opt-in condition; they are not claimed as passed.
- **Final status: Completed.** The chat composer remains usable with the keyboard according to the user's device confirmation. No additional changes are queued for this issue unless a regression is reported.

**Correction to the preceding pending-status notes:** Earlier entries describing PR #17 as unmerged or the Scaffold-level inset placement as an unverified hypothesis are historical. This section records the final implementation, successful CI, user device confirmation, and merge, and supersedes those pending states.

### Updated remaining audit queue

| Item | Current assessment | Next action |
|---|---|---|
| Chat composer keyboard insets | **Completed — PR #17 merged; workflow #62 passed; user confirmed build and phone behavior.** | No further action unless a regression is reported. |
| Gemini non-streaming thought-part filtering | **Completed — PR #16 merged; workflow #59 passed; user confirmed phone test.** | No further action unless a regression is reported. |
| Gemini Live Voice lifecycle races | **Completed — PR #15 merged; workflow #55 passed; user confirmed phone test.** | No further action unless a regression is reported. |
| Gemini SSE framing | No confirmed production defect; transport-level regression coverage is missing. | Deferred; only revisit as a separately scoped helper/test change. |
| Z-05 — release shrinking disabled | Confirmed configuration; no demonstrated product defect. | Deferred absent a concrete size/startup/release-hardening requirement. |
| Broader privacy/performance and TTS cleanup | No specific defect confirmed in the reviewed scope. | Continue targeted source review only where a concrete risk is found. |

**Audit remains open.** PR #17 is complete; unresolved items remain deferred or require further evidence before implementation.


## Gemini SSE transport review — 2026-12-17

**Status: Read-only review completed; no confirmed production defect found; transport-level test gap remains deferred. No application source was changed.**

Reviewed on `main`:
- `GeminiGenerateContentClient.stream()` and its HTTP/SSE reader.
- `GeminiStreamParser.parse()`.
- `GeminiStreamParserTest.kt`.

**Source behavior confirmed:**
- SSE events are dispatched at blank-line boundaries; repeated `data:` fields are joined with newline characters, consistent with SSE event data assembly.
- Comments and non-data fields are ignored.
- A pending data payload is dispatched at EOF.
- Gemini's `[DONE]` sentinel and candidate `finishReason` both mark the stream as complete.
- Parser extracts visible text, filters parts marked `thought`, reports API/prompt-block errors, and preserves usage metadata.
- The stream rejects EOF without a completion signal and rejects a completed response with no visible text.

**Coverage gap (not a confirmed runtime bug):**
- Existing parser unit tests cover visible/thought text, final candidate chunks, API errors, prompt blocking, and usage metadata.
- There is no deterministic test around the complete HTTP/SSE reader loop. In particular, current tests do not exercise multi-line `data:` assembly, CRLF framing, comments/metadata interleaving, EOF with a pending event, `[DONE]` after visible text, or malformed/truncated JSON through the transport loop.
- The HTTP connection is constructed directly inside the client, so a reliable loop-level test would require a narrowly scoped seam or extraction of a pure SSE framing helper.

**Assessment:** The inspected source does not justify changing stream behavior. Treat the missing transport-level regression coverage as a test-quality gap only; do not infer an API incompatibility or user-visible defect from the absence of tests.

**Decision:** Deferred pending separate approval for a helper/test-only change. No branch, application code, build configuration, or PR was created or modified.

### Updated remaining audit queue

| Item | Current assessment | Next action |
|---|---|---|
| Gemini SSE transport framing | **Read-only review completed; no confirmed defect.** Parser unit tests exist; full reader-loop regression coverage is missing. | Deferred; propose a pure helper and deterministic tests only after explicit approval. |
| Z-05 — release shrinking disabled | Confirmed configuration; no demonstrated product defect. | Deferred absent a concrete size/startup/release-hardening requirement. |
| Broader privacy/performance review | No new defect established by the SSE review. | Continue targeted source inspection; record only concrete risks. |

**Audit remains open.**


## Credential storage and generated-audio lifecycle spot check — 2026-12-17

**Status: Read-only review completed; no confirmed defect in the inspected paths. No application source was changed.**

Reviewed on `main`:
- `AndroidManifest.xml`
- `ApiKeyVault.kt` and `SecureApiAccountRepository.kt`
- API-key call sites in `MyAiApp.kt` and `GeminiChatRepository.kt`
- `GeminiTtsClient.kt`, `TtsAudioPlayer.kt`, and `GeminiAudioUnderstandingClient.kt`
- `ApiKeyVaultTest.kt`

**Positive controls confirmed in source:**
- API keys are encrypted with AES-GCM; encryption keys are generated and retained in Android Keystore.
- Encrypted key files are stored under `noBackupFilesDir`; the manifest sets `allowBackup="false"`.
- Account metadata stores a secure-key alias rather than the API key itself.
- The vault clears the caller's input `CharArray` on both success and failure. Inspected request paths clear retrieved key byte arrays in `finally` blocks.
- Existing Android instrumentation tests cover encrypted persistence, per-account key separation, tamper detection, and deletion. These tests are present; this audit pass did not execute them.
- TTS playback writes generated audio only to app cache and deletes the temporary WAV on completion, stop, error, or player release; startup also removes stale matching TTS files.
- Audio understanding attempts remote-file deletion in a `finally` block after the uploaded file is obtained.

**Limitations / not claimed:**
- This was a focused source spot check, not a complete penetration test or runtime memory-forensics exercise.
- Android instrumentation results are not inferred from the existence of test files.
- No new privacy, credential-exposure, or TTS cleanup defect was established in the inspected paths.

**Decision:** No fix proposed. Continue only if a concrete new path or reproducible issue is identified.

### Updated remaining audit queue

| Item | Current assessment | Next action |
|---|---|---|
| Gemini SSE transport framing | **Read-only review completed; no confirmed defect.** Transport-loop regression coverage remains a test-quality gap. | Deferred pending explicit approval for helper/test-only work. |
| API-key storage and inspected request call sites | **Focused source spot check completed; no defect established.** | No change; revisit only if a concrete exposure path is found. |
| TTS temporary-file lifecycle | **Focused source spot check completed; cleanup paths present.** | No change unless a reproducible leak or playback lifecycle failure is reported. |
| Z-05 — release shrinking disabled | Confirmed configuration; no demonstrated product defect. | Deferred absent a concrete APK-size, startup, or release-hardening requirement. |
| Broader privacy/performance review | Not exhaustive; no new defect established in this pass. | Keep scope targeted; do not make speculative hardening changes. |

**Audit remains open.**


## Release APK size and shrinking review — 2026-12-17

**Status: Read-only review completed. No demonstrated release-size problem; Z-05 remains deferred/not actionable on current evidence. No build configuration or application source was changed.**

Reviewed on `main` at merge commit `4bd752f2f771381ab5d5c796b8bd11fe11a7bdbd75a09d1f7c6fe9b495a43d07`:

- `app/build.gradle.kts`: release build explicitly sets `isMinifyEnabled = false`; no `isShrinkResources` setting is enabled. Release signing is configured through environment-provided keystore values.
- `app/proguard-rules.pro`: contains only a placeholder comment; no custom keep rules are currently defined.
- `.github/workflows/android-build.yml`: CI builds the signed Release APK with `:app:assembleRelease` and uploads `app/build/outputs/apk/release/app-release.apk` as `My-AI-release-apk`, retained for 14 days.
- Latest successful main workflow run: [#50118031451](https://github.com/ahmed-badr-0111/ZUNO/actions/runs/50118031451), commit `4bd752f2`. Its Release APK artifact was downloaded and inspected, rather than estimating from the ZIP size.

**Measured artifact:**
- APK file size: **13,609,377 bytes (12.98 MiB)**.
- Artifact ZIP size: **13,068,964 bytes** (not the APK size).
- APK contains four DEX files; the largest uncompressed DEX entries are approximately 30.5 MB, 12.35 MB, and 4.71 MB. This is consistent with a dependency-rich Compose application, but does not by itself establish avoidable bloat.
- The APK includes ABI-specific AndroidX graphics-path native libraries for several ABIs. No ABI-split APK comparison was performed.

**Assessment and tradeoffs:**
- The current APK is approximately 13 MiB, and no user-reported download/storage limit, measured startup regression, Play delivery constraint, or release-hardening requirement was supplied or established in this review.
- Enabling R8/minification and resource shrinking could reduce delivered size and obfuscate code, but would introduce keep-rule/reflection/serialization compatibility risks and require regression testing of Room, Compose, Gemini networking, backup/import, and audio paths. The placeholder ProGuard file is not evidence that enabling shrinking is already safe.
- No before/after build exists, so no size-reduction percentage or startup benefit is claimed. No performance conclusion can be drawn from the unminified APK alone.

**Decision:** Do not enable R8 or resource shrinking as speculative hardening. Mark Z-05 **reviewed and deferred — not currently actionable**. Reopen only if a concrete APK-size target, distribution constraint, or measured performance/security requirement emerges; then compare release variants and test the full app before adopting the change.

### Updated remaining audit queue

| Item | Current assessment | Next action |
|---|---|---|
| Gemini SSE transport framing | Read-only review completed; no confirmed production defect. Transport-loop test coverage remains missing. | Deferred pending explicit approval for helper/test-only work. |
| API-key storage and inspected request call sites | Focused source spot check completed; no defect established. | No change unless a concrete exposure path is found. |
| TTS temporary-file lifecycle | Focused source spot check completed; cleanup paths present. | No change unless a reproducible leak or playback lifecycle failure is reported. |
| Z-05 — release shrinking disabled | **Reviewed against actual Release APK; 12.98 MiB measured; no demonstrated product issue. Deferred/not actionable.** | Reopen only against a concrete size, delivery, startup, or release-hardening requirement. |
| Broader privacy/performance review | Not exhaustive; no new defect established in this pass. | Continue targeted review only where a concrete risk is found. |

**Audit remains open. No application code, Gradle configuration, workflow, branch, or pull request was changed.**
