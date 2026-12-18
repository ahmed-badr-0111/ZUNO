# ZUNO — Independent Source Audit

**Last reviewed:** 2026-12-18  
**Repository:** `ahmed-badr-0111/ZUNO`  
**Branch:** `main`  
**Audit status:** **OPEN — targeted source audit, not a complete security or performance audit**  
**Change policy:** This document records source findings and verification evidence. It does not authorize application-code changes, new branches, or pull requests. Those still require separate review and approval.

---

## 1. Executive summary

The audit combines the original independent review, implementation history through PR #32, focused privacy/release reviews, and two additional Gemini reviews of the current `main` source. The G-01–G-24 fixes were reconciled against their merged PRs and GitHub Actions evidence. Independent source passes on 2026-12-18 identified G-25–G-27 in account-pool handling, G-28 in the in-app Memory-suggestion privacy disclosure, G-29 in live-transcription audio-buffer cleanup, G-30 in strict HTTP 400 metadata pairing, G-31 in UI handling of local database failures, G-32 in composer-state cleanup after deleting the selected conversation, and G-34 in Live Transcription Retry-After propagation, G-35 in live-session request accounting, G-36 in the OkHttp certificate-blocklist update, G-37 in Live Transcription token-usage parsing, G-38 in top-level Live Transcription events, G-39 in Live Transcription GoAway handling, G-40 in stale README known-boundary text, G-41 in backup archive memory/limit enforcement, G-42 in remote audio-file deletion verification, G-43 in co-delivered Live Transcription events, G-44 in cancellation of background Memory suggestions, G-45 in pairing the correct exchange for suggestions, G-46 in Memory duplicate handling, G-47 in backup byte-array cleanup, G-48 in cancellation before recorded-audio model requests, G-49 in main-thread pooled credential I/O, G-50 in usage snapshot computation on Main, G-51 in audio-analysis token accounting, G-52 in Live Transcription finalization timing, G-53 in image-only conversation timestamp updates, G-54 in recorded-transcription token accounting, G-55 in conversation ordering index coverage, G-56 in Memory list composition scalability, G-57 in audio picker provider error handling, G-58 in recorded-audio result filename state, G-59 in TTS temporary-file write failure cleanup, G-60 in conversation selector eager composition, G-61 in Live Voice thinking-token accounting, G-62 in CI signing-secret exposure, G-63 in source-export secret scanning, G-64 in CI path-filter coverage, G-65 in GitHub Actions immutable pinning, G-66 in backup-import cancellation tracking, G-67 in post-commit backup cancellation integrity, G-68 in large conversation message loading, G-69 in Activity state restoration, and G-70 in startup orphan-image scan; these are documented as open findings below.

The two Gemini reviews produced source-confirmed findings in chat history construction, account failover, Live Voice audio routing/cleanup, and UI state handling. PRs #18–#32 resolved G-01–G-24. PR #25 added a global preference to suppress repeated privacy notices. Remaining claims are retained as **risks or test/performance follow-ups**, not presented as proven runtime failures.

### Current state at a glance

| Area | Current status |
|---|---|
| PRs #7–#32 listed in the completion register | Merged; PR workflows #76, #78, #81, #83, #85, #88, #90, #95, #98, and #100 passed for PRs #23–#32 respectively. User device confirmation is recorded for #26–#32; no device/instrumentation result is claimed for #23–#25. |
| Findings from the two Gemini reviews | G-01–G-24 resolved in PRs #18–#32; performance impact remains unprofiled. |
| Independent source passes (2026-12-18) | G-25–G-32 and G-34–G-70 newly identified; review only, no application-code changes. |
| Gemini SSE transport-loop tests | Coverage gap only; deferred pending approval |
| API-key storage and TTS temporary-file lifecycle | No new credential-exposure issue found; one narrow TTS write-failure cleanup gap is recorded as G-59 |
| Release R8/resource shrinking | Reviewed against an actual Release APK; deferred, not currently actionable |
| Broader privacy/performance review | Still open and not exhaustive |

**The review-only spot checks did not change source or release artifacts.** Subsequent approved PRs #23–#32 changed application code/tests and documentation as recorded below; no claim is made that those changes were part of the original review-only phase.

---

## 2. Review method and evidence rules

- Review the current `main` source, not an old branch or an unmerged proposal.
- A source-confirmed pattern is distinguished from its possible runtime/user-visible impact.
- Findings that need a device reproduction, captured API response, or deterministic regression test remain marked accordingly.
- Existing merged fixes are listed once in the completion register. They are not copied into the active queue.
- Do not add generic HTTP 400 failover, broad cleanup, R8, or performance changes without confirming the intended behavior and adding focused tests.
- CI results, skipped instrumentation tests, and user-confirmed device tests are reported separately. The existence of a test file is not evidence that it ran.

---

## 3. New findings from the two Gemini reviews

Initial review was against `main` on 2026-12-17; status reconciled against `main` on 2026-12-18. File paths below are repository-relative. G-01–G-04 were fixed in PRs #26–#29; G-05–G-08 in PR #30; G-20–G-24 in PR #32; G-09/G-10 in #18; G-11 in #19; G-12 in #20; G-13 in #21; G-14 in #22; G-15 in #23; and G-16 in #24.

### 3.1 Chat history and API-account failover

| ID | Priority | Finding | Source evidence and assessment |
|---|---|---|---|
| G-01 | High | **An image-only user turn could disappear from request history when its image was omitted by the conversation image budget.** | **Resolved in PR #26**: preserve the originating user turn with an omission placeholder when all its images are omitted, and attach partial-omission notes to the exact originating turn. Added JVM tests for fully omitted image-only turns, partial omission with text, and ordinary turns. Workflow #83 passed; user confirmed successful phone build and app operation. |
| G-02 | High | **Unreadable stored API credentials could abort automatic account rotation.** | **Resolved in PR #27**: both non-streaming and streaming loops now skip only `ApiKeyVault.MissingApiKeyException` and `CorruptApiKeyException`, then try the next already-eligible account. Cancellation, invalid references, database failures, and unrelated exceptions remain fatal. No API attempt/usage is recorded for an account whose key could not be read. JVM classification tests added; workflow #85 passed; user confirmed successful phone testing. |
| G-03 | Medium | **Invalid-key failover classification did not include a credential-specific HTTP 400 case.** | **Resolved in PR #28**: parses `error.details[].reason` and `error.details[].metadata.service`; HTTP 400 is retryable only when `reason = API_KEY_INVALID` and `service = generativelanguage.googleapis.com`. Generic/incomplete/malformed 400 responses and unrelated services remain non-retryable. Existing retryable statuses are unchanged. Streaming and non-streaming paths share the strict predicate, and streaming still refuses failover after output begins. JVM tests cover exact match, negative cases, existing statuses, and metadata parsing. PR workflow #88 passed; user confirmed successful phone build and app operation. No Android instrumentation test is claimed. |
| G-04 | Medium | **Synchronous API-pool, usage-tracker, and persistence work ran in the generation collector context without an explicit IO shift.** | **Resolved in PR #29**: `sendMessage()` now executes synchronous repository/persistence/bookkeeping work in `Dispatchers.IO`; upstream work in `streamMessage()`, `streamExistingMessage()`, and `retryLastMessage()` is shifted with `flowOn(Dispatchers.IO)`, preserving downstream collector context for UI state updates. A JVM regression test verifies upstream runs off the collector thread while downstream collection stays on the original thread. PR workflow #90 passed; user confirmed successful phone build and app operation. No Android instrumentation test is claimed. |

**Important failover constraint:** a failed key read should not silently turn every arbitrary local exception into an account rotation. Distinguish credential-specific failures from cancellation, database failures, and programming errors.

### 3.2 Gemini Live Voice

| ID | Priority | Finding | Source evidence and assessment |
|---|---|---|---|
| G-05 | Medium | **Live Voice forced speakerphone and did not explicitly select a Bluetooth communication route.** | **Resolved in PR #30**: removed forced speakerphone routing; on API 31+, the client selects an available Bluetooth SCO/BLE communication device using `setCommunicationDevice()`, monitors device additions/removals, preserves an already-selected wired/other external route, and clears an app-selected Bluetooth route during cleanup. User confirmed the corrected build routes voice successfully on the device. Workflow #95 passed. |
| G-06 | Medium | **Audio restoration used a stale snapshot and ran even when audio was never configured.** | **Resolved in PR #30**: capture the prior audio state immediately before setup and guard restoration with an `audioConfigured` flag, avoiding stale restoration after early connection failures. Workflow #95 passed; user confirmed the updated app works on-device. |
| G-07 | Medium | **Live Voice did not propagate `Retry-After` into the API-pool cooldown.** | **Resolved in PR #30**: parse the WebSocket failure response's `Retry-After` header and pass the parsed delay to `SmartApiPool.recordFailure()`. Workflow #95 passed; user confirmed the updated app works on-device. |
| G-08 | Low / usage accuracy | **Parsed Live Voice token usage was discarded.** | **Resolved in PR #30**: positive `usageMetadata.totalTokenCount` values are forwarded to `ModelUsageTracker` using the exact account ID and Live Voice model ID captured when the session starts. Workflow #95 passed; user confirmed the updated app works on-device. |

**Positive result retained:** PR #15's shared lifecycle coordinator still addresses the earlier start/stop/mute race findings LV-01/LV-02. The new routing/restoration/usage findings above are separate and do not reopen the completed PR #15 lifecycle fix.

### 3.3 Generation owner, conversation state, and Live Voice message editing

| ID | Priority | Finding | Source evidence and assessment |
|---|---|---|---|
| G-09 | Medium | **A cancelled generation can clear state belonging to a newer generation.** | `GenerationViewModel.startStreaming()` cancels `activeJob`, starts a replacement job, and each job's `finally` unconditionally sets `isSending=false` and `activeJob=null`. An older cancelled job can therefore finish after a newer job has been installed and clear the newer job's state. The pre-stream preparation in `startSendingDraft()` also runs before `startStreaming()` sets `isSending`. **Resolved in PR #18** (`6920062f`): added per-run ownership tokens, lazy job assignment before start, and ownership guards around stream/finalizer state writes. JVM ownership regression tests were added. The user confirmed the updated app builds and launches successfully; merge-commit CI run #66 passed. |
| G-10 | High | **Selecting a conversation from the drawer changes only the selected ID and leaves editing/draft/retry state behind.** | The drawer's `onSelect` currently sets `selectedConversationId = id` and closes the drawer. It does not clear `editingMessageId`, draft text, selected images, original-image tracking, or the generation owner's retry context. A saved partial/error retry or an active edit can consequently remain visible after changing conversations; an edit can target a message from the previous conversation. **Resolved in PR #18** (`6920062f`): conversation selection now discards temporary draft attachments safely, clears draft/edit/original-image/retry/partial/error state, and blocks drawer navigation while send preparation is in progress. The user confirmed the updated app builds and launches successfully; a dedicated device confirmation of every chat-switch/edit edge case is not recorded. |
| G-11 | Medium | **The edit-send path trusted the source message's model ID without checking chat-model capability.** | `startSendingDraft()` previously used `sourceMessage?.modelId ?: selectedModelId` and could pass the Live Voice ID `gemini-3.8-live` to `ModelCapabilityRegistry.defaultSettings()`. **Resolved in PR #19**: added `resolveChatModelId(preferredModelId, fallbackModelId)`, which preserves supported chat models and falls back to the selected chat model for unsupported/specialized IDs. JVM tests cover both fallback and preservation. PR #19 squash-merged as `4b56af9b`; PR workflow #67 passed, and the user confirmed the build succeeded and the app launched. Merge-commit workflow #68 passed; no emulator/instrumentation test is claimed. |
| G-12 | Medium | **Saving a partial response does not clear the transient streaming text.** | **Resolved in PR #20**: after persistence succeeds, transient text is cleared only if it still exactly matches the saved content; failed saves retain the text, and a newer response is not cleared. Added three JVM regression tests for success, failure, and newer-response preservation. Squash merge `4a6201f1`; PR workflow #69 passed; user confirmed the build succeeded and the app launched. No emulator/instrumentation test is claimed. |
| G-13 | Medium | **Live Voice connecting state can remain stuck on an early lifecycle return.** | **Resolved in PR #21**: on the second foreground-state check, if the app has left `STARTED` before `liveVoiceClient.start()`, reset `isLiveVoiceConnecting=false`, restore `VoiceStatus.STOPPED`, and clear the temporary conversation ID. The fix is limited to this pre-start return and does not stop an already-started session. Added two JVM tests for cleanup and the already-clean state. Squash merge `4ced88a9`; PR workflow #71 passed; user confirmed the build succeeded and the app is running. Merge-push workflow #72 passed; no emulator/instrumentation test is claimed. |
| G-14 | Medium / architecture risk | **A retained GenerationViewModel can keep older service instances after Activity recreation while the new composition constructs new instances.** | **Resolved in PR #22**: replaced instance-local synchronization with process-wide locks shared by every `SmartApiPool` instance and, separately, every `ModelUsageTracker` instance. Read/modify/write operations and snapshots now use those shared monitors; service lifecycle and `GenerationViewModel` architecture were left unchanged. Added a JVM concurrency regression test. Squash merge `3921c27a`; PR workflow #73 passed; user confirmed successful build and app operation. This addresses the identified SharedPreferences consistency race; it does not establish or claim an Activity leak. No Android instrumentation test is claimed. |

### 3.4 Settings feedback, labels, TTS accounting, and file operations

| ID | Priority | Finding | Source evidence and assessment |
|---|---|---|---|
| G-15 | Medium / UX | **Settings and account-dialog failures were not shown beside the operation that failed.** | **Resolved in PR #23**: model-settings save errors now appear in Settings; add-account and API-key update errors appear in their dialogs; dialogs remain open after failure and close only after success. API-key input clearing behavior is preserved. JVM state-transition tests added; workflow #76 passed. No device/instrumentation test is claimed. |
| G-16 | Low / copy accuracy | **The audio-analysis privacy dialog named a model different from the active client model.** | **Resolved in PR #24**: disclosure now reads `GeminiAudioUnderstandingClient.MODEL_ID` directly; stale quota snapshot figures were removed while retaining the Free Tier data-use warning and remote-file deletion notice. JVM regression test added; workflow #78 passed. No device/instrumentation test is claimed. |
| G-17 | Low / usage accuracy | **TTS request accounting occurred before the client validated the 6,000-character limit.** | **Resolved in PR #31**: shared TTS text validation now runs before pooled account selection/request accounting, so blank or oversized text is rejected locally without incrementing the API request count. Added boundary tests for blank, exact-limit, and over-limit input. Workflow #98 passed; user confirmed successful phone build and app operation. Android instrumentation tests were skipped. |
| G-18 | Medium / responsiveness | **Synchronous image-file deletion ran from several UI callback paths.** | **Resolved in PR #31**: image-store deletion is now suspendable and the filesystem loop runs on `Dispatchers.IO`; Compose callbacks launch cleanup without blocking the UI, while suspend workflows can await cleanup. Canonical-directory validation is retained and regression coverage was added. Workflow #98 passed; user confirmed successful phone build and app operation. Android instrumentation tests were skipped. |
| G-19 | Medium / cleanup reliability | **Backup-import failure cleanup was not protected from coroutine cancellation.** | **Resolved in PR #31**: cleanup of restored images now runs in a `NonCancellable` context, best-effort on cancellation and ordinary import failure; cancellation is rethrown and is not converted into a normal import error. Added a regression test verifying cleanup completes and cancellation remains observable. Workflow #98 passed; user confirmed successful phone build and app operation. Android instrumentation tests were skipped. |

### 3.5 Performance follow-ups (source-confirmed patterns; implemented, impact not profiled)

| ID | Priority | Finding | Assessment |
|---|---|---|---|
| G-20 | Low / performance | **Usage refresh timer runs every second regardless of whether Settings is visible.** | `usageRefreshAt` is updated in an always-running `LaunchedEffect(selectedAccountId, selectedModelId)`; this recomputes the usage snapshot and triggers recomposition while the user is in chat. **Resolved in PR #32**: the one-second refresh loop now runs only while Settings is visible. Workflow #100 passed; user confirmed successful phone build and operation. |
| G-21 | Low / performance | **Markdown parsing is repeated on recomposition.** | `MarkdownMessage()` calls `ChatMarkdownParser.parse(markdown)` without memoizing the result. **Resolved in PR #32**: parsed Markdown blocks are memoized by exact Markdown content using `remember(markdown)`. Workflow #100 passed; user confirmed successful phone build and operation. |
| G-22 | Low / performance | **Auto-scroll animation is keyed to every streaming-text change.** | `LaunchedEffect(messages.size, streamingText)` calls `animateScrollToItem()`; streaming text changes with tokens, so this can repeatedly launch animations. **Resolved in PR #32**: streaming scroll changes are coalesced at 120 ms and use immediate scrolling during generation; animated scrolling is retained after streaming ends. Workflow #100 passed; user confirmed successful phone build and operation. |
| G-23 | Low / performance | **The message list performs a prefix scan for each composed item.** | `messages.take(index).lastOrNull { it.role == "user" }` copies/scans the prefix for each non-user row. This can become quadratic if many rows are composed; **Resolved in PR #32**: a remembered O(n) previous-user-message index replaces repeated prefix scans. Added JVM tests for prior-user mapping. Workflow #100 passed; user confirmed successful phone build and operation. |
| G-24 | Low / performance | **Generated conversation titles are reconsidered on every conversations-flow emission.** | `LaunchedEffect(conversations)` invokes `ensureGeneratedConversationTitles()`. Message updates can emit a new conversation list and retrigger the work. **Resolved in PR #32**: only conversations with the default title are selected and passed to the repository method; non-eligible IDs are not revisited. Added JVM eligibility tests. Workflow #100 passed; user confirmed successful phone build and operation. |

---


### 3.6 Independent source pass — API account pool (2026-12-18)

This pass reviewed the current `main` source after PR #32, focusing on account-key lifecycle and the non-chat Gemini request paths. The findings below are source-confirmed behavior gaps; no application code, branch, or PR was created.

| ID | Priority | Finding | Source evidence and assessment |
|---|---|---|---|
| G-25 | Medium | **Unreadable stored API keys still abort account rotation in pooled audio/TTS requests.** | `runPooledApiRequest()` reads each account key before entering its `try/catch`. A `MissingApiKeyException` or `CorruptApiKeyException` therefore escapes immediately instead of skipping to the next eligible account. The helper is used by recorded transcription, audio analysis, and TTS. This leaves the G-02 recovery behavior limited to `GeminiChatRepository`; the auxiliary pooled paths do not share it. The chat path also skips the unreadable key only for the current attempt and does not mark the account unavailable, so a round-robin cycle can select it again on later requests. In addition, `ApiKeyVault.read()` performs Android Keystore lookup before its decrypt/read `try/catch`; provider or key-access exceptions from that lookup are not normalized to `MissingApiKeyException`/`CorruptApiKeyException`, so the recoverable-key predicate may rethrow them and still abort rotation. |
| G-26 | Medium | **Live transcription and Live Voice stop at the first eligible account when its stored key cannot be read.** | Both startup effects select only `candidates(...).firstOrNull()`, then call `readApiKey()` once. A missing/corrupt key is caught by the outer UI error handler, but the remaining eligible accounts are not tried. This is distinct from the streaming chat failover loops and from the pooled helper in G-25. |
| G-27 | Low / reliability | **The strict HTTP 400 `API_KEY_INVALID` chat failover does not quarantine the invalid account in the pool.** | `isSafeGeminiFailover()` correctly permits chat retry only for the exact Google `API_KEY_INVALID` reason/service pair. However, `SmartApiPool.recordFailure()` assigns account-wide state only to HTTP 401; HTTP 400 is stored in model scope, and `apiPoolBlockedUntil()` returns no cooldown for 400. The invalid-key account therefore remains eligible on later requests. The auxiliary `runPooledApiRequest()` path excludes HTTP 400 from retry statuses and its transcription/audio-analysis/TTS error types do not preserve the structured invalid-key reason/service pair; the Live WebSocket failure callbacks likewise pass only the HTTP status. Those paths therefore cannot classify or quarantine an HTTP 400 invalid-key response either. `clearInvalidApiKeyBlock()` also clears only the 401 account lock. Generic HTTP 400 must remain non-retryable and must not be treated as an invalid credential. |
| G-28 | Medium / privacy transparency | **Enabling Memory suggestions does not clearly disclose the additional Google request in the in-app control.** | `MemoryManagerPanel.kt` describes suggestions as identifying stable facts after a completed reply and says nothing is saved without approval, but does not say that the latest user message and assistant reply are sent to Google or that this creates an additional Gemini API request. `MyAiApp.kt` initializes `memorySuggestionsEnabled` with a default of `true` while `memoryEnabled` defaults to `false`; therefore, when a user turns Memory on for the first time, suggestions are already enabled unless they manually switch them off. `MemorySuggestionGenerator.suggest()` constructs the additional request using the selected model; `GenerationViewModel.startStreaming()` invokes it after a successful response when both flags are true, then stores only pending suggestions for user approval. The README does disclose the external transmission and additional request, but the in-app Memory toggle is the immediate consent surface. This is a disclosure/consent clarity gap, not evidence that memories are saved without approval. |

**Review boundary:** these are static source findings, not reproduced network/device failures. No tests were run as part of this read-only pass. Recommended next step is a focused proposal with tests for the three paths; implementation still requires separate approval.

### 3.7 Independent source pass — Memory privacy disclosure (2026-12-18)

This pass compared the in-app Memory settings text with the actual suggestion request path and the README's privacy description. The finding is limited to user-facing disclosure; pending suggestions still require explicit acceptance before becoming active memories.

| G-28 | Medium / privacy transparency | **Enabling Memory suggestions does not clearly disclose the additional Google request in the in-app control.** | `MemoryManagerPanel.kt` describes suggestions as identifying stable facts after a completed reply and says nothing is saved without approval, but does not say that the latest user message and assistant reply are sent to Google or that this creates an additional Gemini API request. `MemorySuggestionGenerator.suggest()` constructs that request using the selected model; `GenerationViewModel.startStreaming()` invokes it after a successful response when Memory and suggestions are enabled, then stores only pending suggestions for user approval. The README does disclose the external transmission and additional request, but the in-app switch is the immediate consent surface. This is a disclosure/consent clarity gap, not evidence that memories are saved without approval. |


### 3.8 Independent source pass — Live transcription buffer cleanup (2026-12-18)

This pass compared the microphone capture cleanup in Live Transcription with the corresponding Live Voice capture loop. The finding is limited to the lifetime of the reusable in-memory PCM array; no persistent audio recording was found in this path.

| G-29 | Low / privacy hygiene | **Audio capture and recorded-audio upload buffers are not consistently cleared after use.** | `GeminiLiveTranscriptionClient.startCapture()` allocates a reusable `ByteArray(chunkBytes)` for microphone PCM but has no `finally` that overwrites it; the parallel Live Voice capture loop does call `buffer.fill(0)` in `finally`. In addition, `GeminiTranscriptionClient.upload()` and `GeminiAudioUnderstandingClient.upload()` each allocate a reusable audio `ByteArray(DEFAULT_BUFFER_SIZE)` and do not clear it after the upload loop or on exceptions. `GeminiImageAttachmentStore.saveFromUri()` clears its image-copy buffer only after a successful read/write loop, not from `finally`, so an input/output failure can also leave the last image chunk in the buffer. These arrays can remain eligible for garbage collection with their last media chunk in memory. This does not establish disk persistence or data exfiltration; it is a limited in-memory cleanup gap. |


### 3.9 Independent source pass — strict API error metadata pairing (2026-12-18)

This pass checked the parser feeding the strict HTTP 400 policy, not just the final Boolean predicate. The concern is limited to responses with multiple detail entries and does not imply that generic HTTP 400 responses are currently retried.

| G-30 | Low / reliability | **HTTP 400 invalid-key classification can combine `reason` and `service` from different error-detail entries.** | `GeminiGenerateContentClient.parseApiErrorMetadata()` independently keeps the first non-empty `reason` and first non-empty `metadata.service` while iterating `error.details[]`; it does not require both values to belong to the same detail object. `GeminiApiFailoverPolicyTest.extractsReasonAndServiceAcrossMultipleDetailEntries()` explicitly accepts a response where `API_KEY_INVALID` and `generativelanguage.googleapis.com` appear in separate entries. The downstream predicate then sees the exact pair and permits failover even though no single detail asserted that pair. This weakens the strict HTTP 400 classification added in G-03. |


### 3.10 Independent source pass — local database operation error handling (2026-12-18)

This pass compared user-triggered Room operations in Settings and conversation deletion with adjacent operations that already surface failures. The finding concerns exception handling at the UI boundary; no database corruption or failure was reproduced.

| G-31 | Medium / reliability | **Several user-triggered Room operations are launched without handling database exceptions.** | In `MyAiApp.kt`, memory delete, accept/reject suggestion, and clear-all callbacks call `localData.deleteMemory()`, `acceptMemorySuggestion()`, or `deleteAllMemories()` inside `scope.launch` without a surrounding `try/catch`; the conversation-delete dialog similarly calls `deletePersistedRecordThenCleanup()` and then reads the conversation list without handling failures. The Add-to-chat actions for recorded transcription, audio analysis, and live-transcription results also call `createConversation()`/`appendMessage()` from `scope.launch` without surfacing database failures. Nearby add/update-memory and rename operations do catch failures and expose status text. Room operations can fail (for example, storage/database errors); these uncaught coroutine exceptions can reach the main-thread exception handler instead of being shown as an operation error. |


### 3.11 Independent source pass — composer state after conversation deletion (2026-12-18)

This pass compared the selected-conversation deletion path with the already-corrected conversation-switch/new-chat cleanup paths. The finding applies only when the deleted conversation is currently selected; no runtime reproduction was performed.

| G-32 | Medium / UX and data integrity | **Deleting the selected conversation does not clear its draft, attachments, edit target, or retry context.** | The drawer's `onDelete` callback only records the target ID and opens the confirmation dialog. After `localData.deleteConversation()` succeeds, the delete handler changes `selectedConversationId` to another conversation but does not discard the current `draft`, `selectedImages`, `editingMessageId`, `editingOriginalImageNames`, or `generationOwner` retry context. This differs from the normal `onSelect` and `onNewChat` paths, which explicitly clear these states. If the deleted conversation was selected, unsent text/images can remain in the composer for the next conversation; an edit can retain an ID for a message that no longer exists, and retry state can point at the deleted conversation. |


### 3.12 Independent source pass — Live Transcription Retry-After propagation (2026-12-18)

This pass compared the Live Transcription WebSocket failure callback with the Live Voice and recorded-audio request paths. The finding concerns only failures where the WebSocket handshake response includes a Retry-After header.

| G-34 | Low / rate-limit reliability | **Live Transcription WebSocket failures do not propagate the server's `Retry-After` value to Smart API Pool.** | `GeminiLiveTranscriptionClient` receives the failed handshake `Response` in `onFailure()` and reads `response?.code`, but does not parse `response.header("Retry-After")`; its callback contract carries only the HTTP status. `MyAiApp.kt` records the failure using `smartApiPool.recordFailure(accountId, modelId, httpStatus)` without a delay, so HTTP 429 uses the pool's default 60-second cooldown even when Google supplies a different value. The Live Voice client and recorded-audio/TTS clients already parse and pass Retry-After. |


### 3.13 Independent source pass — live-session request accounting (2026-12-18)

This pass compared the live-session accounting callbacks with the REST request accounting paths. The finding is limited to local counter accuracy; the exact Google quota treatment of rejected handshakes is not established here.

| G-35 | Low / usage accuracy | **Live Transcription and Live Voice count requests only after the session reaches `onReady`.** | In `MyAiApp.kt`, both live-session startup paths call `smartApiPool.recordAttempt()` before `client.start()`, but `usageTracker.recordRequest()` is called only inside each client's `onReady()` callback. A WebSocket handshake rejected with HTTP 401/429/503, or a server session accepted before local audio initialization fails, is therefore absent from the local request counter. Other REST request paths record usage immediately before the actual model request. This can understate app-originated live-session attempts in the quota dashboard; no claim is made that every rejected handshake consumes Google's quota. |


### 3.14 Independent source pass — OkHttp TLS certificate blocklist update (2026-12-18)

This pass compared the pinned dependency version with the upstream 4.x changelog and the public certificate-compromise notice. The issue is scoped to AOSP/JVM environments that have not received an equivalent platform trust-store block; Android devices with Google Play Services received an automatic update according to the upstream changelog.

| G-36 | Low / dependency security | **The app pins OkHttp 4.12.0 and misses the 4.12.1 compromised-intermediate-certificate blocklist update.** | `app/build.gradle.kts` directly pins `com.squareup.okhttp3:okhttp:4.12.0`, and both Live WebSocket clients use OkHttp's default TLS client while authenticating with the API key in the WebSocket URL. OkHttp's 4.x changelog states that 4.12.1 (2026-10-22) blocks eight compromised eMudhra intermediate certificates and specifically notes that the update is not necessary on Android devices with Google Play Services because Google issued an automatic update, but protects JVM and AOSP devices. Mozilla's security-policy notice confirms the affected intermediate private keys could issue fraudulent HTTPS certificates. This is a dependency hardening gap for devices without the Google trust-store update, not a claim that the user's current Xiaomi device is exposed. Sources: https://lysine.dev/okhttp/changelogs/changelog_4x/ ; https://groups.google.com/a/mozilla.org/g/dev-security-policy/c/0R3XLJL6FuE/m/0XofdebrAAAJ |


### 3.15 Independent source pass — Live Transcription usage metadata (2026-12-18)

This pass compared the two local Live API parsers with Google's current BidiGenerateContent server-message schema. The finding is limited to local usage visibility; no claim is made about a specific billing amount or quota behavior.

| G-37 | Low / usage visibility | **Live Transcription ignores the Live API `usageMetadata` server message.** | `GeminiLiveTranscriptionClient.parseServerMessage()` handles setup, transcription text, and errors, then returns `ServerEvent.Other` for a top-level `usageMetadata` message. Its `Callbacks` interface has no token-usage callback, and `MyAiApp.kt` therefore cannot call `usageTracker.recordTokenUsage()` for Live Transcription. The Live Voice parser already reads `usageMetadata.totalTokenCount`. Google's current Gemini Live API reference documents `usageMetadata` as a supported server message and exposes `totalTokenCount`; the Live Transcription model uses the same BidiGenerateContent WebSocket protocol. The local token-usage panel can consequently remain without token data for this model. Source: https://ai.google.dev/api/live |


### 3.16 Independent source pass — top-level Live Transcription messages (2026-12-18)

This pass compared the Live Transcription parser with the documented server-message union and the parallel Live Voice parser. The finding is limited to the documented top-level event shape; nested `serverContent` transcription events are already handled.

| G-38 | Medium / transcription reliability | **Live Transcription drops top-level `inputTranscription` server messages.** | `GeminiLiveTranscriptionClient.parseServerMessage()` only reads `inputTranscription` and `interimInputTranscription` from `root.serverContent`. If the server sends the documented top-level `inputTranscription` field on `BidiGenerateContentServerMessage`, the parser returns `ServerEvent.Other` and the text is never delivered to `onFinal()`. The parallel `GeminiLiveVoiceClient.parseServerMessage()` explicitly handles both nested and top-level transcription fields. Google's Live API reference lists `inputTranscription` as a supported top-level server-message field. Source: https://ai.google.dev/api/live |


### 3.17 Independent source pass — Live Transcription GoAway handling (2026-12-18)

This pass compared server-initiated session-ending behavior in Live Transcription and Live Voice. The finding concerns graceful termination and UI status, not loss of already delivered transcript text.

| G-39 | Low / session lifecycle | **Live Transcription ignores the Live API `goAway` server message.** | `GeminiLiveTranscriptionClient.parseServerMessage()` does not inspect the top-level `goAway` field, and `LiveTranscriptionSession` has no graceful session-ending callback/path. If Google sends `goAway` before closing the WebSocket, the client ignores the notice; the subsequent `onClosed()` treats the server-initiated close as an error because `stopped` is still false. The parallel Live Voice parser handles `goAway`, notifies the UI, and stops cleanly. Google's Live API reference documents `goAway` as a server message indicating the connection will soon be terminated. Source: https://ai.google.dev/api/live |


### 3.18 Independent source pass — stale README known-boundary text (2026-12-18)

This pass compared README known-boundary claims with the resolved findings and merged implementation history. No application behavior is implicated; the mismatch is documentation-only.

| G-40 | Low / documentation accuracy | **README still describes the resolved G-16 audio-analysis disclosure mismatch as an active known issue.** | The README's Known boundaries section says the current audio-analysis privacy dialog names Gemini 3.8 Flash and has stale quota wording. This was corrected in PR #24: the disclosure now reads `GeminiAudioUnderstandingClient.MODEL_ID` directly and the stale quota snapshot figures were removed; G-16 is recorded as resolved in this audit. The README statement is therefore stale and contradicts the current source/audit history. |


### 3.19 Independent source pass — backup archive memory and limit enforcement (2026-12-18)

This pass compared archive encode/decode memory behavior with the documented 40 MB archive and 32 MB aggregate-image limits. No out-of-memory crash was reproduced; the finding is a source-confirmed risk under large imports/exports.

| G-41 | Medium / backup reliability | **Backup archive size and total-image limits are enforced too late and asymmetrically.** | `ChatBackupArchive.encode()` builds the full manifest, writes the complete ZIP into `ByteArrayOutputStream`, calls `toByteArray()`, and only then checks the 40 MB archive limit. Both export callers enforce the 32 MB aggregate-image limit incrementally before reading each additional image. However, the export path still holds the image-byte map while the ZIP buffer and returned array are allocated, and the 40 MB archive limit is checked only after the complete ZIP and returned `ByteArray` have been built. `decode()` requires a complete archive `ByteArray`, buffers every ZIP entry in memory, parses the full manifest into a `JSONObject`, and enforces the 40 MB uncompressed limit, but does not enforce the documented 32 MB total-image limit (only per-image 8 MB and total archive size). Large or adversarial-but-valid archives can therefore create substantial memory amplification on a phone, and import can accept more than the documented aggregate image cap. |


### 3.20 Independent source pass — remote audio-file deletion verification (2026-12-18)

This pass checked the cleanup outcome in both recorded-audio workflows. The finding is limited to missing status verification and diagnostics; Google-side automatic retention behavior is not relied upon here.

| G-42 | Low / privacy cleanup assurance | **Recorded-audio remote-file deletion responses are not verified or surfaced.** | Both `GeminiTranscriptionClient.deleteRemoteFile()` and `GeminiAudioUnderstandingClient.deleteRemoteFile()` call `connection.responseCode` but never validate the returned status. Their callers wrap cleanup in `runCatching`, so transport exceptions are also swallowed. A 403/500 response can therefore leave the temporary Google Files API object undeleted without any indication to the user or diagnostic log. The README correctly describes this as a best-effort deletion request; this finding is about confirming/reporting the result, not claiming the app promises guaranteed deletion. |


### 3.21 Independent source pass — co-delivered Live Transcription events (2026-12-18)

This pass checked how the transcription parser handles multiple documented optional fields in one server message. The finding applies only when both fields are present together; separate interim/final messages are already handled.

| G-43 | Low / transcription reliability | **Live Transcription drops a final transcript when interim and final fields occur in the same `serverContent` message.** | `GeminiLiveTranscriptionClient.parseServerMessage()` checks `interimInputTranscription` first and immediately returns `ServerEvent.Interim`; it only checks `inputTranscription` afterward. A valid server message containing both fields therefore loses the final transcript in that message. The current unit tests cover each field separately but do not cover the combined case. Google's Live API schema defines both as optional `BidiGenerateContentServerContent` properties, and the parallel Live Voice parser accumulates multiple events from one server message. Source: https://ai.google.dev/api/live |


### 3.22 Independent source pass — Memory-suggestion cancellation (2026-12-18)

This pass traced the post-reply suggestion coroutine through the Settings toggles and clear-all callback. The finding concerns a race while background extraction is pending or running; it does not mean suggestions are saved as active memories without approval.

| G-44 | Medium / privacy and memory-control integrity | **Background Memory-suggestion work is not cancelled when Memory/suggestions are disabled or all memories are cleared.** | `GenerationViewModel.startStreaming()` captures `memoryEnabled` and `memorySuggestionsEnabled` at generation start, then launches the post-reply suggestion task as a separate `generationScope.launch` without retaining its `Job`. The parent generation job can set `isSending=false` and unlock Settings while this independent task is still reading history, reading the API key, sending the exchange to Gemini, or inserting pending suggestions. If the user then disables Memory/suggestions or clears memories, the already-running task does not recheck current preferences and is not cancelled. Conversation deletion also does not cancel suggestion work associated with that conversation. Thus the task can still transmit the exchange and/or recreate pending suggestions after the user disables the feature, clears memories, or deletes the source conversation. |


### 3.23 Independent source pass — exact Memory-suggestion exchange pairing (2026-12-18)

This pass traced which user message is paired with the completed assistant reply after the background task is launched. The finding is a race under rapid consecutive messages; no runtime reproduction was performed.

| G-45 | Low / memory data integrity | **The background Memory-suggestion task re-reads the latest user message after the reply instead of capturing the exact completed exchange.** | In `GenerationViewModel.startStreaming()`, the task captures `completedReply` from the finished run, but later calls `localData.observeMessages(context.conversationId).first()` and selects `exchange.lastOrNull { it.role == "user" }`. Because the suggestion task runs independently of the generation job, the user can send another message in the same conversation before this read completes. The task can then pair that newer user message with the previous assistant reply and send the mismatched pair to Gemini for extraction. Pending suggestions still require user approval, but the generated suggestions may be unrelated to the actual completed turn. |


### 3.24 Independent source pass — Memory duplicate handling (2026-12-18)

This pass compared the Memory DAO query with the manual/suggestion insertion paths. The finding concerns duplicate/status semantics and concurrent inserts; no duplicate row was reproduced at runtime.

| G-46 | Low / memory data consistency | **Manual Memory addition is silently blocked by a matching pending suggestion, and duplicate checking is not atomic.** | `MemoryDao.countActiveByContent()` is implemented as `SELECT COUNT(*) FROM memories WHERE content = :content`, so it counts pending rows as well as active rows despite its name. `LocalDataRepository.addMemory()` returns without changing status when any matching row exists. A manual add of content already present only as a pending suggestion therefore does not create/promote an active memory and gives no feedback. The count and insert are also separate DAO calls, not a transaction or unique constraint, so concurrent manual/suggestion inserts can both pass the count and create duplicates. |


### 3.25 Independent source pass — backup byte-array cleanup (2026-12-18)

This pass compared the all-conversation export/import cleanup with the single-conversation export path, which already uses `finally`. The finding concerns byte arrays remaining eligible for garbage collection without explicit zeroing after failure/cancellation.

| G-47 | Low / privacy hygiene | **Backup export/import byte arrays are not cleared on all success, failure, and cancellation paths.** | In `MyAiApp.kt`, export-all keeps image bytes in `imageBytes` but has no `finally` that clears the map; its `archive` is cleared only after the destination write succeeds. The single-conversation export path correctly clears both in `finally`. During import, the raw archive `ByteArray` is cleared only after `ChatBackupArchive.decode(raw)` succeeds; if decode throws, the raw bytes remain until garbage collection. After decode, `backup.images` are cleared in a later `finally`, but failures while building `metadataByName` occur before that cleanup block. This is an in-memory data-remanence gap, not disk persistence. |


### 3.26 Independent source pass — recorded-audio cancellation boundary (2026-12-18)

This pass traced cancellation checks across both recorded-audio workflows. The finding applies to cancellation after the upload completes but before the second model request begins; no runtime cancellation race was reproduced.

| G-48 | Medium / cancellation and privacy | **Recorded-audio clients do not re-check coroutine cancellation after upload and before the model request.** | `GeminiTranscriptionClient.transcribe()` and `GeminiAudioUnderstandingClient.analyze()` both call `upload()` and then immediately invoke the transcription/analysis request synchronously. The upload loops call `currentCoroutineContext().ensureActive()` while reading the input, but neither caller checks cancellation after `upload()` returns and before sending the second request. If the coroutine is cancelled at that boundary, the already-uploaded audio may still be sent for transcription/analysis; cleanup runs only after that request completes. |


### 3.27 Independent source pass — pooled audio/TTS main-thread I/O (2026-12-18)

This pass traced the Compose coroutine dispatcher into `runPooledApiRequest()` and the synchronous key-vault/content-resolver operations before the clients' IO context. No ANR was reproduced; the issue is source-confirmed dispatcher placement.

| G-49 | Medium / UI responsiveness | **Auxiliary pooled audio/TTS requests perform credential and setup I/O on the main thread.** | `runPooledApiRequest()` calls `accountRepository.readApiKey(account.id)` before entering any `withContext(Dispatchers.IO)` block. Its callers for recorded transcription, audio analysis, and TTS are launched from Compose `rememberCoroutineScope` (Main). The Live Transcription and Live Voice startup effects also call `accountRepository.readApiKey(sessionAccount.id)` directly from `lifecycleOwner.lifecycleScope.launch` on Main, and the background Memory-suggestion coroutine reads its API key and records the request on `generationScope` (Main). `ApiKeyVault.read()` synchronously loads Android Keystore state and reads/decrypts the AtomicFile; the `OpenDocument` callback also calls `readAudioMetadata()` (including `ContentResolver.query()`/`getType()`) on Main, recorded-audio lambdas open the selected `ContentResolver` stream before the client switches to IO, TTS invokes `onRequest()`/usage tracking before `synthesize()` switches to IO, then `TtsAudioPlayer.play()` synchronously creates and writes the temporary WAV file on the caller (Main) thread. This creates main-thread disk/Keystore/content-provider and SharedPreferences work across auxiliary audio/live/Memory/TTS playback paths and can cause jank or an ANR on slow storage/providers. Chat repository key reads already run on IO. |


### 3.28 Independent source pass — usage snapshot main-thread computation (2026-12-18)

This pass traced the one-second Settings refresh into the synchronous usage snapshot implementation. The finding is a source-based performance risk; no measured jank or ANR was reproduced.

| G-50 | Low / UI performance | **The Settings usage snapshot reparses the full 48-hour event history on the main thread every second.** | `LaunchedEffect(showSettings, selectedAccountId, selectedModelId)` updates `usageRefreshAt` every 1,000 ms whenever the Settings state is open. It does not observe Activity lifecycle, so the loop can continue while the app is backgrounded if Settings remains composed. `selectedUsageSnapshot` is recomputed synchronously in composition via `usageTracker.snapshot()`, which reads/parses the SharedPreferences JSON, iterates every request/token event, and creates a Pacific-time `Calendar` for each event. In the same Settings composition, the API Pool Health nested `accounts × monitoredModels` loop calls both `smartApiPool.snapshot()` and `usageTracker.snapshot()` for every row, without memoization; the one-second `usageRefreshAt` state therefore triggers repeated full-history parses for the selected model and every monitored model/account. As the retained event history grows, this repeated main-thread work can cause Settings jank and unnecessary background battery use. No device profiling or measured frame drop is claimed. |


### 3.29 Independent source pass — audio-analysis token accounting (2026-12-18)

This pass compared the GenerateContent response parser used by audio analysis with the streaming chat parser that records usage metadata. The finding concerns local token visibility; no external billing amount is inferred.

| G-51 | Low / usage accuracy | **Audio analysis discards `GenerateContentResponse.usageMetadata`.** | `GeminiAudioUnderstandingClient.requestAnalysis()` reads the full GenerateContent response body but returns only `extractText(response)`. It does not parse `usageMetadata.totalTokenCount` or expose a token-usage callback, and the `runPooledApiRequest()` caller records only the request count. GenerateContent responses provide usage metadata, so audio-analysis token consumption is absent from the local per-account/model token totals even when Google returns it. |


### 3.30 Independent source pass — Live Transcription finalization timing (2026-12-18)

This pass traced the stop sequence after the user ends microphone capture. The finding is a source-based race under delayed server processing; no packet-delay reproduction was performed.

| G-52 | Medium / transcription reliability | **Live Transcription closes the WebSocket 700 ms after `audioStreamEnd` without waiting for final transcription.** | `LiveTranscriptionSession.stop()` sends the audio-stream-end message, then launches cleanup with a fixed `delay(700)` before closing the socket and cancelling the session scope. It does not wait for a final `inputTranscription` event, `turnComplete`, or a server-side completion signal. If the final transcript takes longer than 700 ms to arrive after the last audio chunk, the client can close the connection before delivering the final words. |


### 3.31 Independent source pass — image-only conversation timestamp update (2026-12-18)

This pass compared the default-title branch in `appendMessage()` with the normal timestamp-update branch. The finding affects ordering only when title generation returns null and no later assistant message updates the timestamp.

| G-53 | Low / conversation ordering | **A user message that cannot generate a default title does not update the conversation timestamp.** | `LocalDataRepository.appendMessage()` branches on `role == "user" && conversation.title == DEFAULT_CONVERSATION_TITLE`; inside that branch it calls `generatedConversationTitle(content)?.let { renameIfDefault(...) }` but does not call `updateTimestamp()` when title generation returns null. Image-only messages and blank/whitespace text with attachments produce no title. If the request fails or is cancelled before an assistant message is appended, the conversation's `updatedAt` remains stale and it may not move to the top of the recent-conversation list despite the newly saved user message. |


### 3.32 Independent source pass — recorded-transcription token accounting (2026-12-18)

This pass compared the Interactions API response handling in recorded transcription with Google's current response schema. The finding is conditional on usage metadata being returned by the selected transcription model; no external billing amount is inferred.

| G-54 | Low / usage accuracy | **Recorded audio transcription discards Interactions API usage totals.** | `GeminiTranscriptionClient.createTranscription()` reads the complete Interactions API response but `extractTranscript()` returns only transcript text; `GeminiTtsClient.synthesize()` likewise extracts audio from the Interactions response without exposing its `usage` object. Neither client has a token-usage callback, and their pooled callers record only the request. Google's current Gemini API Interactions documentation shows synchronous responses include `usage.total_tokens` (and input/output breakdowns). When the transcription or TTS model returns this metadata, it is discarded and the local token-usage totals undercount both recorded-transcription and TTS usage. Source: https://ai.google.dev/gemini-api/docs/get-started |


### 3.48 Independent source pass — startup orphan-image scan (2026-12-18)

This pass traced the startup `LaunchedEffect` through `snapshotConversations()` and the message DAO. The finding is a source-confirmed N+1/full-row query pattern; no large-database timing was measured.

| G-70 | Medium / startup performance | **Startup orphan-image cleanup loads every message through an N+1 conversation snapshot.** | `LaunchedEffect(conversations != null)` calls `localData.snapshotConversations()` to build the set of referenced image names. `snapshotConversations()` fetches all conversations, then performs a separate `messageDao.getForConversation(id)` query for each conversation and materializes complete `MessageEntity` rows/content. The caller then flattens every message and decodes attachment metadata on the Main coroutine, although cleanup needs only attachment JSON/file names. With thousands of conversations this causes thousands of sequential Room queries and loads the full message history on every app start. No large-database startup benchmark was run. |

### 3.47 Independent source pass — Activity state restoration (2026-12-18)

This pass compared the Activity manifest/lifecycle with the state holders in `MyAiApp` and the GenerationViewModel factory. The finding is source-confirmed for configuration recreation; no device-rotation reproduction was run.

| G-69 | Medium / UI state integrity | **Important composer and media state is lost or mismatched across Activity recreation.** | `MainActivity` has no orientation/configuration handling, so rotation recreates the Activity. In `MyAiApp`, `draft` uses `rememberSaveable`, but `selectedImages`, `editingMessageId`, `editingOriginalImageNames`, `selectedAudioFile`, `transcriptionResult`, `audioAnalysisResult`, `liveTranscript`, and related state use plain `remember`; they are lost on recreation. `GenerationViewModel` is constructed without a `SavedStateHandle`, and `selectedConversationId` resets to null on a fresh ViewModel while the saveable draft may be restored. Thus rotating can drop selected image attachments or unsaved audio/live transcription results; an edit draft can return without its edit ID and be sent as a new message; after process recreation a restored draft can be sent into a newly created conversation instead of its original context. Live sessions are stopped on `ON_STOP`, but their uncommitted transcription text is also plain Compose state and is lost. |

### 3.46 Independent source pass — large conversation message loading (2026-12-18)

This pass compared the message DAO query, the Compose list, the history index, and the backup message-count limit. The finding is a source-based scalability concern; no large-history profiling was performed.

| G-68 | Low / conversation scalability | **A conversation's complete message history is loaded into memory without paging.** | `MessageDao.observeForConversation()` returns the full message list for a conversation, and `MessageList` passes the complete list to `LazyColumn` while `remember(messages)` builds a `MessageHistoryIndex` over the entire history. `LazyColumn` limits composed rows, but it does not limit the Room result list or the additional O(n) index. The backup format permits up to 100,000 messages, including all in one conversation, so importing a large history can create substantial memory pressure and slow recomposition/initial display. No 100,000-message profiling was run. |

### 3.45 Independent source pass — post-commit backup cancellation integrity (2026-12-18)

This pass traced the Room transaction boundary against the outer `withContext` cancellation boundary and the NonCancellable image cleanup. The finding is a source-confirmed commit/cleanup race; no runtime reproduction was performed.

| G-67 | Medium / backup data integrity | **Cancellation after the Room import commits can delete images referenced by the committed conversations.** | The import path restores image files, then executes `withContext(Dispatchers.IO) { localData.importConversations(backup) }`. `importConversations()` commits its Room transaction before the outer `withContext` returns to Main. If cancellation occurs after the transaction commits but before the dispatcher resumes the caller, `withContext` can throw `CancellationException`; the catch treats this as a failed import and calls `cleanupAfterBackupImportFailure`, which deletes all restored images, but it does not roll back the already committed Room rows. The imported messages can therefore retain attachment metadata pointing to deleted files. No cancellation-at-commit reproduction was run. |

### 3.44 Independent source pass — backup-import cancellation tracking (2026-12-18)

This pass traced the import loop's file creation, `withContext` return, list registration, and NonCancellable cleanup. The finding is a narrow cancellation race; no runtime reproduction was performed.

| G-66 | Low / import cleanup reliability | **Cancellation between backup-image restore and list registration can leave an untracked orphan image.** | In `MyAiApp.kt`, import uses `restoredImages += withContext(Dispatchers.IO) { imageStore.restoreBackupImage(...) }`. `restoreBackupImage()` writes the file synchronously and returns its metadata, but the list append happens only after `withContext` dispatches back to Main. If the parent coroutine is cancelled after the IO block creates/returns the file but before the result is delivered to Main, `withContext` can throw `CancellationException` and the file is never added to `restoredImages`; the NonCancellable cleanup then deletes only the previously tracked files. The orphan is left for the age-based startup cleanup. No cancellation race was reproduced. |

### 3.43 Independent source pass — GitHub Actions immutable pinning (2026-12-18)

This pass inspected all `uses:` references in the two repository workflows. The finding is a supply-chain hardening recommendation; no compromised action was observed.

| G-65 | Low / CI supply-chain hardening | **GitHub Actions dependencies are referenced by mutable version tags rather than immutable commit SHAs.** | `.github/workflows/android-build.yml` and `.github/workflows/zuno-source-export.yml` use actions such as `actions/checkout`, `actions/setup-java`, `android-actions/setup-android`, `gradle/actions/setup-gradle`, `reactivecircus/android-emulator-runner`, and `actions/upload-artifact` via major-version tags (`@v3`, `@v4`, `@v7`, etc.). A tag can move to a different commit without a source change in this repository, so the exact action code used by a later build is not immutable. No compromised action or malicious tag was observed; this is a supply-chain hardening gap. |

### 3.42 Independent source pass — Android CI path-filter coverage (2026-12-18)

This pass compared workflow path filters with the repository's Gradle catalog/wrapper and test script locations. The finding is a source-confirmed trigger gap; no missed build failure was observed.

| G-64 | Low / CI coverage | **The Android workflow path filters omit Gradle catalog/wrapper and test-script changes.** | Both `pull_request.paths` and `push.paths` in `.github/workflows/android-build.yml` include `app/**`, root `*.gradle.kts`, `gradle.properties`, and the workflow itself, but omit `gradle/**` and `scripts/**`. Changes limited to `gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties`, or `scripts/run-room-tests.sh` therefore do not trigger the normal Android build workflow. This can leave dependency, wrapper, or test-runner changes without the expected CI verification. |

### 3.41 Independent source pass — source-export secret scanner coverage (2026-12-18)

This pass reviewed the export workflow's allowed file types and all configured secret patterns. The finding is a scanner coverage gap; no actual secret leak was observed.

| G-63 | Medium / source-export privacy | **The source-export secret scanner misses common unquoted and compound secret assignments.** | `.github/workflows/zuno-source-export.yml` scans text files with a narrow regex that requires quoted values for `api_key`, `client_secret`, `password`, and `access_token`. It does not reliably match unquoted YAML/properties assignments, and word boundaries prevent compound names such as `ANDROID_KEYSTORE_PASSWORD`/`KEYSTORE_PASSWORD` from matching the standalone `password` token; `ANDROID_KEYSTORE_BASE64` is not covered at all. If one of these secrets is accidentally committed to an allowed text file, the source export can include it and upload the artifact despite the guard. No current committed secret was identified; this is a scanner coverage gap. |

### 3.40 Independent source pass — CI signing-secret exposure (2026-12-18)

This pass inspected the workflow triggers, secret-bearing steps, and signed Release build. The finding is a workflow configuration risk; no secret exposure or compromise was observed.

| G-62 | Medium / CI secret security | **The Android workflow exposes release-signing secrets to PR and non-protected branch builds.** | `.github/workflows/android-build.yml` runs on `pull_request` to `main`, `workflow_dispatch`, and pushes to `feature/**` plus several non-main branches. Every run proceeds to `Validate signing secrets` with `ANDROID_KEYSTORE_BASE64`, store password, alias, and key password in the step environment, then builds a signed Release APK with the keystore path/password available. `permissions: contents: read` limits the GitHub token but does not protect these repository secrets from workflow/Gradle code executed by a same-repository PR or matching branch. A malicious or compromised build script/action on one of those refs could read/exfiltrate the keystore and signing credentials. Fork PRs normally do not receive repository secrets, but same-repository PRs and branch pushes do. |

### 3.39 Independent source pass — Live Voice thinking-token accounting (2026-12-18)

This pass compared the Live Voice parser's usage fields with Google's current staff clarification for Gemini 3.8 Live. The finding is conditional on `thoughtsTokenCount` being returned; no external bill total is inferred.

| G-61 | Low / usage accuracy | **Live Voice token tracking ignores billable `thoughtsTokenCount`.** | `GeminiLiveVoiceClient.parseServerMessage()` emits `TokenUsage` using only `usageMetadata.totalTokenCount`; it ignores `usageMetadata.thoughtsTokenCount`. The app's Live Voice model is Gemini 3.8 Live. Google's staff clarification for this model states that `thoughtsTokenCount` is billed in addition to `totalTokenCount` at the text-output rate. When Google returns a positive thoughts count, the local usage total therefore understates billable token usage. Source: https://discuss.ai.google.dev/t/gemini-3-8-live-missing-billable-token-details-and-pre-generation-spending-bounds/188765 |

### 3.38 Independent source pass — conversation selector eager composition (2026-12-18)

This pass compared the secondary dropdown with the lazy main drawer and checked the maximum imported conversation count. The finding is a source-based scalability concern; no large-history profiling was run.

| G-60 | Low / UI scalability | **The main conversation drawer rebuilds its filtered history list on every recomposition.** | `ChatHistoryDrawerContent` computes `conversations.filter { ... }` directly in the composable without `remember`/`derivedStateOf`. The rows themselves use a `LazyColumn`, but the filter still scans and allocates a new list across the full conversation history on each recomposition, including unrelated parent state changes. With large imported histories (the archive limit is 10,000 conversations), repeated O(n) filtering can add avoidable UI work. The separately defined `ChatConversationHistorySelector` is currently unused and is not counted as an active finding. No large-history UI profiling was performed. |

### 3.37 Independent source pass — TTS temporary-file write failure cleanup (2026-12-18)

This pass inspected the error path between temp-file creation and `currentFile` assignment. The finding is a limited cache-cleanup gap; no disk-full reproduction was performed.

| G-59 | Low / temporary-file cleanup | **A TTS temp file can remain in cache if `writeBytes()` fails after file creation.** | `TtsAudioPlayer.play()` creates the `zuno_tts_` temp file and writes the WAV bytes inside one `runCatching { File.createTempFile(...).apply { writeBytes(wavBytes) } }` expression. If file creation succeeds but `writeBytes()` throws, the `File` reference is not returned/assigned to `currentFile`, so the error path cannot delete the partial file. It is removed by the next `TtsAudioPlayer` startup stale-file sweep or the OS cache cleaner, but not immediately while the app remains running. |

### 3.36 Independent source pass — recorded-audio result filename state (2026-12-18)

This pass compared the file-selection state reset with the filename used when composing the analysis result. The finding affects result labeling; the uploaded URI remains the newly selected file.

| G-58 | Low / audio-result integrity | **Audio analysis can label a new file's result with the previous file's transcription name.** | The `audioPicker` callback assigns a new `selectedAudioFile` and clears `transcriptionResult`, but does not clear `transcriptionFileName`, `audioAnalysisResult`, or `audioAnalysisError`. `confirmAudioAnalysisPrivacy()` stores only the result text; the later Add-to-chat action constructs its content using the current `transcriptionFileName ?: selectedAudioFile?.name` and the current `audioInstruction`, rather than metadata captured when analysis started. If file A was transcribed/analyzed, then file B is selected and analyzed without first transcribing B, the old filename/result can remain and be labelled as B or A incorrectly; changing the instruction before Add-to-chat can also attach a different instruction to the old result. |

### 3.35 Independent source pass — audio picker provider error handling (2026-12-18)

This pass traced the `OpenDocument` callback through `readAudioMetadata()`. The finding is a source-confirmed missing error boundary; no faulty provider reproduction was performed.

| G-57 | Low / file-picker reliability | **Audio metadata lookup does not handle ContentResolver/provider exceptions.** | The `OpenDocument` result callback calls `readAudioMetadata(context, uri)` directly without `runCatching`/`try-catch`. `readAudioMetadata()` invokes `ContentResolver.query()` and `getType()` and assumes they either return normally or return null. A document provider can throw (for example, `SecurityException`, `IllegalArgumentException`, or an I/O/provider exception); that exception escapes the Activity Result callback on Main instead of showing the existing “Unable to read this audio file” message. |

### 3.34 Independent source pass — Memory list composition scalability (2026-12-18)

This pass inspected the Memory settings list implementation and its lack of a count limit. The finding is a source-based scalability concern; no large-list profiling was run.

| G-56 | Low / UI scalability | **MemoryManagerPanel eagerly composes every pending and saved memory card.** | `MemoryManagerPanel.kt` filters `memories` into pending/saved lists and renders each with `forEach` inside regular `Column` containers. There is no `LazyColumn`, paging, or explicit maximum memory count in the UI/DAO. As users accumulate many accepted suggestions or manual memories, opening Settings can compose and lay out every card at once. No large-memory-count profiling was performed. |

### 3.33 Independent source pass — conversation ordering index (2026-12-18)

This pass compared the primary conversation-list DAO query with the Room entity indexes. The finding is a source-based scalability concern; no large-dataset benchmark was run.

| G-55 | Low / database performance | **The conversations table has no index for the `updatedAt` ordering used by the main conversation-list query.** | `ConversationDao.observeAll()` orders by `isArchived ASC, updatedAt DESC`, and `ConversationDao.getAll()` orders by `updatedAt DESC`, but `ConversationEntity` declares no indexes. SQLite must scan and sort the table for the main conversation-list query and the backup snapshot query rather than using ordering indexes. The backup format allows up to 10,000 conversations, so the cost can become visible for large local histories. No query-plan benchmark or frame-time measurement was performed. |

## 4. Claims retained as risks or requiring additional verification

These are not silently promoted to confirmed runtime defects:

1. **G-01 history-role failure — resolved in PR #26:** regression tests cover fully omitted image-only turns, partial omission with accompanying text, and ordinary turns. Workflow #83 passed; user confirmed phone build and operation. No separate captured production API transcript is recorded.
2. **G-09 generation overlap:** the ownership guard and JVM regression coverage were added in PR #18. The test suite models an older run's finalizer after a newer run takes ownership; broader coroutine scheduling stress coverage remains a possible future enhancement, not an active fix request.
3. **G-14 service-instance recreation:** the shared-preference mutation race is addressed by PR #22's process-wide locks and JVM concurrency regression test. A broader end-to-end recreation/UI observation test remains optional follow-up; no Activity leak has been established.
4. **G-17 TTS accounting — resolved in PR #31:** TTS text is validated before pooled request accounting, and regression tests cover blank, exact-limit, and over-limit inputs. Workflow #98 passed; user confirmed phone build and app operation. Android instrumentation tests were skipped.
5. **G-20–G-24 performance:** these are source-level optimization opportunities. Profile a long conversation and active stream before assigning user-visible severity or making broad rendering changes.
6. **G-15 settings errors — resolved in PR #23:** operation-specific feedback is now shown in Settings and account dialogs; JVM state-transition tests and workflow #76 passed. No device/instrumentation verification is claimed.
7. **G-19 backup cleanup — resolved in PR #31:** the import failure path now performs best-effort restored-image cleanup in a `NonCancellable` context and rethrows cancellation. A JVM regression test verifies cleanup completion and preserved cancellation; workflow #98 passed. The user confirmed the phone build and app operation. Android instrumentation tests were skipped.

---

## 5. Previously reviewed findings and completed work

This register is the single source of truth for completed audit items. Do not re-add these as open work unless a new regression is demonstrated.

| Item | Final status | Merge / verification evidence |
|---|---|---|
| Z-02 — Live Transcription newline separator | **Completed** | PR [#7](https://github.com/ahmed-badr-0111/ZUNO/pull/7), merge `5f0b758d`. |
| Z-03 — HTTP 401 account recovery after key replacement | **Completed** | PR [#7](https://github.com/ahmed-badr-0111/ZUNO/pull/7), merge `5f0b758d`; JVM tests and user-confirmed device checks recorded. |
| Z-06 — image thumbnail downsampling | **Completed** | PR [#7](https://github.com/ahmed-badr-0111/ZUNO/pull/7), merge `5f0b758d`. |
| Image attachment lifecycle during message editing | **Completed** | PR [#8](https://github.com/ahmed-badr-0111/ZUNO/pull/8), merge `5d62624f`; JVM lifecycle tests added. |
| Conversation-wide Gemini image context budget | **Completed** | PR [#9](https://github.com/ahmed-badr-0111/ZUNO/pull/9), merge `91bd4d74`; newest-first selection with a four-image / 12 MB request budget. Historical image files remain stored. G-01 above is a distinct role-preservation edge case to test. |
| Generation surviving Activity recreation | **Completed** | PR [#11](https://github.com/ahmed-badr-0111/ZUNO/pull/11), merge `66f0ed8d`; CI #33 passed and user confirmed rotation, continued generation, stop, partial save, and retry. |
| Per-message generation settings in backup archives | **Completed** | PR [#12](https://github.com/ahmed-badr-0111/ZUNO/pull/12), merge `35e808f1`; CI #36 passed and user confirmed build/device tests. API accounts, keys, and per-model settings remain excluded. |
| Interrupted-generation recovery after process death | **Completed** | PR [#13](https://github.com/ahmed-badr-0111/ZUNO/pull/13), merge `297593f8`; CI #39 passed and user confirmed device behavior. The app keeps the fresh-launch behavior and exposes retry when the saved conversation is reopened. |
| Orphaned image cleanup and safe conversation deletion order | **Completed** | PR [#14](https://github.com/ahmed-badr-0111/ZUNO/pull/14), merge `8e88cc78`; CI #48 passed and user confirmed build/device behavior. Startup cleanup only removes eligible unreferenced UUID image files older than 24 hours; malformed metadata skips cleanup. |
| Live Voice start/mute/stop lifecycle races (LV-01/LV-02) | **Completed** | PR [#15](https://github.com/ahmed-badr-0111/ZUNO/pull/15), merge `2d87b560`; workflow #55 passed and user confirmed phone test. Android instrumentation was skipped. |
| Non-streaming Gemini thought-part filtering | **Completed** | PR [#16](https://github.com/ahmed-badr-0111/ZUNO/pull/16), merge `37b3dbf0`; workflow #59 passed and user confirmed phone test. |
| Chat composer keyboard/IME behavior | **Completed** | PR [#17](https://github.com/ahmed-badr-0111/ZUNO/pull/17), merge `4bd752f2`; workflow #50116173930 passed and user confirmed final build/device behavior. Final fix retains `adjustResize` and applies `imePadding()` to the outer Scaffold. Two rejected intermediate layouts are historical only. |
| Generation ownership and conversation-switch state cleanup (G-09/G-10) | **Completed** | PR [#18](https://github.com/ahmed-badr-0111/ZUNO/pull/18), squash merge `6920062f`; user confirmed successful build and app launch. JVM ownership regression tests were added. Merge-commit CI run #66 was **queued** when its audit entry was written; no emulator/instrumentation test is claimed. |
| Safe chat-model fallback when editing a Live Voice transcript (G-11) | **Completed** | PR [#19](https://github.com/ahmed-badr-0111/ZUNO/pull/19), squash merge `4b56af9b`; PR workflow #67 passed and user confirmed successful build/app launch. Merge-commit workflow #68 was queued at the prior audit update; no emulator/instrumentation test is claimed. |
| Clear saved partial-response streaming bubble (G-12) | **Completed** | PR [#20](https://github.com/ahmed-badr-0111/ZUNO/pull/20), squash merge `4a6201f1`; PR workflow #69 passed and user confirmed successful build/app launch. Three JVM regression tests were added; no emulator/instrumentation test is claimed. |
| Reset Live Voice pre-start state on foreground exit (G-13) | **Completed** | PR [#21](https://github.com/ahmed-badr-0111/ZUNO/pull/21), squash merge `4ced88a9`; PR workflow #71 passed and user confirmed successful build/app launch. Two JVM regression tests were added; no emulator/instrumentation test is claimed. |
| Shared service synchronization for retained/new instances (G-14) | **Completed** | PR [#22](https://github.com/ahmed-badr-0111/ZUNO/pull/22), squash merge `3921c27a`; PR workflow #73 passed and user confirmed successful build/app operation. Added a JVM concurrency regression test. No Android instrumentation test is claimed. |
| Settings and account-dialog error feedback (G-15) | **Completed** | PR [#23](https://github.com/ahmed-badr-0111/ZUNO/pull/23), merge `cd81c2c6`; workflow #76 passed. JVM state-transition tests added. No device/instrumentation test is claimed. |
| Audio-analysis privacy model disclosure (G-16) | **Completed** | PR [#24](https://github.com/ahmed-badr-0111/ZUNO/pull/24), merge `5b118dfb`; workflow #78 passed. Disclosure is sourced from the client's model constant; no device/instrumentation test is claimed. |
| Global preference to suppress repeated privacy notices | **Completed** | PR [#25](https://github.com/ahmed-badr-0111/ZUNO/pull/25), merge `c653ba15b0bb3b813d389c1bd58d52ef76026ff2388daa5c6c3f1f609dba54d6`; workflow #81 passed. Preference covers six privacy-sensitive flows; tests cover save-on-Continue and cancellation semantics. No device/instrumentation test is claimed. |
| Preserve image-only user turns in Gemini history (G-01) | **Completed** | PR [#26](https://github.com/ahmed-badr-0111/ZUNO/pull/26), merge `6db33de8c7cf89b4b1a8ca04c9944842432e805c27135923f9fec92b8748a9f1`; workflow #83 passed; user confirmed successful phone build and app operation. JVM tests cover fully omitted and partially omitted image turns. |
| Skip missing/corrupt credentials during Gemini account rotation (G-02) | **Completed** | PR [#27](https://github.com/ahmed-badr-0111/ZUNO/pull/27), squash merge `d2410fb5cf414e7d262245f9f1365d246b04c854b14eba8dfefd408e4d876a2a`; workflow #85 passed; user confirmed successful phone test. JVM tests distinguish credential-specific failures from cancellation and unrelated exceptions. No Android instrumentation test is claimed. |
| Strict Gemini HTTP 400 invalid-key failover (G-03) | **Completed** | PR [#28](https://github.com/ahmed-badr-0111/ZUNO/pull/28), squash merge `bc7e052512e5e231f703a76aa7e24ece28c49e3b9d0999e8f22b603ae9182ec5`; workflow #88 passed; user confirmed successful phone build and app operation. HTTP 400 failover requires exact `API_KEY_INVALID` reason and `generativelanguage.googleapis.com` service; generic 400 remains non-retryable. JVM regression tests added. Android instrumentation tests were skipped. |
| Move Gemini chat persistence and pool bookkeeping off Main (G-04) | **Completed** | PR [#29](https://github.com/ahmed-badr-0111/ZUNO/pull/29), squash merge `5900ead04883f09d9a48eb7dc763d716a3b65ad657fcdd747a5f996682bb111a`; workflow #90 passed; user confirmed successful phone build and app operation. JVM dispatcher regression test added; Android instrumentation tests were not claimed. |
| Live Voice routing, audio restoration, Retry-After, and usage tracking (G-05–G-08) | **Completed** | PR [#30](https://github.com/ahmed-badr-0111/ZUNO/pull/30), squash merge `32b19c4a8a465cc6a2f499205bd4ef6700c66ddcf7bb1dce5463db67e7242bb8`; workflow #95 passed, including JVM unit tests and signed Release APK build/upload. User confirmed the updated app works on-device after the Bluetooth routing correction. Android instrumentation tests were skipped and are not claimed. |
| TTS accounting, IO image deletion, and cancellation-safe backup cleanup (G-17–G-19) | **Completed** | PR [#31](https://github.com/ahmed-badr-0111/ZUNO/pull/31), squash merge `3d3768bcfe76c7586fb2b70f75ff444039e563deb609d1cb22ef802c62f866f9`; workflow #98 passed (JVM tests and signed Release APK build/upload). User confirmed successful phone build and app operation. Android instrumentation tests were skipped and are not claimed. |

### Verification caveats

- PR #32 workflow #100 passed, including the configured JVM checks and signed Release APK build/upload. The user confirmed the phone build succeeded and the app worked. Android instrumentation tests were skipped and are not claimed. Performance profiling comparisons were not run.

- Android instrumentation tests are opt-in in the CI workflow. Where the recorded PR workflow skipped them, they are **not** described as passed.
- User-confirmed device tests are separate from automated CI results.
- For PR #18, the user confirmed the build succeeded and the app launched successfully. GitHub Actions merge-commit run #66 subsequently completed successfully. No emulator or Android instrumentation test is claimed.
- For PR #20, GitHub Actions PR workflow #69 and merge-commit workflow #70 passed, and the user confirmed the build succeeded and the app launched successfully. No emulator or Android instrumentation test is claimed.
- PR #22 merge-push workflow #74 passed; no Android instrumentation test is claimed.
- PR #23 workflow #76 passed; no device or Android instrumentation test is claimed.
- PR #24 workflow #78 passed; no device or Android instrumentation test is claimed.
- PR #25 workflow #81 passed; no device or Android instrumentation test is claimed.
- PR #26 workflow #83 passed, and the user confirmed successful phone build and app operation; no Android instrumentation test is claimed.
- PR #27 workflow #85 passed, and the user confirmed successful phone build and functional test; no Android instrumentation test is claimed.
- PR #28 workflow #88 passed, and the user confirmed successful phone build and app operation; JVM tests passed and Android instrumentation tests were skipped.
- PR #29 workflow #90 passed, and the user confirmed successful phone build and app operation; JVM dispatcher regression test passed; Android instrumentation tests were not claimed.
- PR #30 workflow #95 passed, including JVM unit tests and signed Release APK build/upload. The user confirmed the updated app works on-device after the Bluetooth routing correction. Android instrumentation tests were skipped and are not claimed.
- PR #17's final keyboard placement is the accepted fix; do not reopen its rejected intermediate implementations.

---

## 6. Other focused reviews — no defect established in inspected scope

### 6.1 Gemini SSE transport framing

**Result:** no confirmed production framing defect. The reader assembles consecutive `data:` fields, dispatches at blank-line boundaries, ignores comments/non-data fields, flushes a pending event at EOF, and recognizes Gemini completion markers. Existing parser tests cover visible/thought text, finish reasons, API errors, prompt blocking, and usage metadata.

**Gap:** the complete HTTP/SSE reader loop lacks deterministic regression tests for multiline data, CRLF framing, comments/metadata interleaving, EOF with a pending event, `[DONE]` after visible text, and malformed/truncated JSON.

**Decision:** deferred as a test-quality gap only. Do not change production stream behavior without a captured API-contract failure. A small pure framing helper and deterministic tests require separate approval.

### 6.2 API-key storage and generated-audio lifecycle

Focused source review covered `AndroidManifest.xml`, `ApiKeyVault.kt`, `SecureApiAccountRepository.kt`, inspected API-key call sites, `GeminiTtsClient.kt`, `TtsAudioPlayer.kt`, `GeminiAudioUnderstandingClient.kt`, and `ApiKeyVaultTest.kt`.

**Positive controls confirmed:**
- API keys are encrypted with AES-GCM; encryption keys are retained in Android Keystore.
- Encrypted key files are stored under `noBackupFilesDir`; the manifest sets `allowBackup="false"`.
- Room account metadata stores a secure-key alias rather than the API key.
- The vault clears caller-supplied `CharArray` values on success/failure; inspected request paths clear retrieved key byte arrays in `finally`.
- Existing instrumentation tests cover encrypted persistence, per-account separation, tamper detection, and deletion. Their existence does not mean they ran during this audit.
- TTS WAV output is kept in app cache; cleanup paths exist for completion, stop, errors after `currentFile` assignment, player release, and startup stale-file cleanup. G-59 records the narrower failure between temp-file creation and successful write/assignment.
- Audio understanding attempts remote-file deletion in a `finally` path after upload.

**Limitations:** this is a focused source spot check, not a penetration test or runtime memory-forensics exercise. No new credential-exposure issue was established in those inspected paths. The narrow TTS temp-file write-failure cleanup gap is recorded as G-59; G-17 is a separate request-accounting concern.

### 6.3 Release APK size and R8/resource shrinking

**Result:** reviewed the actual Release artifact from successful main workflow [#50118031451](https://github.com/ahmed-badr-0111/ZUNO/actions/runs/50118031451), built at commit `4bd752f2`.

- Measured APK: **13,609,377 bytes (12.98 MiB)**.
- Artifact ZIP: 13,068,964 bytes; this is not the APK size.
- Release config has `isMinifyEnabled = false`; resource shrinking is not enabled.
- `app/proguard-rules.pro` contains only a placeholder comment.
- Four DEX files are present; several ABI-specific AndroidX graphics-path native libraries are included. No ABI-split comparison was performed.

**Decision:** Z-05 is **reviewed and deferred — not currently actionable**. No user-reported size limit, measured startup regression, delivery constraint, or hardening requirement was established. Do not enable R8/resource shrinking speculatively; first define a target, compare variants, and test reflection/serialization, Room, Compose, Gemini, backup/import, and audio behavior.

---

### 6.4 Room schema migration upgrade-test coverage

**Result:** a test-coverage gap is present; no migration failure is established.

- `MyAiDatabase` defines migrations `MIGRATION_1_2` and `MIGRATION_2_3` and currently uses schema version 3.
- The current `MyAiDatabaseTest` creates/reopens a database using the latest schema. It does not construct a version-1 or version-2 database and run the migration chain.
- No committed Room schema snapshots or `MigrationTestHelper` upgrade tests appear in the current source tree. CI may export generated schema artifacts, but artifact upload is not a migration regression test. The README's Test coverage section currently says instrumentation tests cover Room migrations; that statement overstates the tests present in `MyAiDatabaseTest.kt` and should be corrected or made true by adding migration tests.

**Decision:** deferred test-only gap, not counted as an active production defect. Before the next database schema change, retain versioned schema snapshots and add upgrade tests for 1→2→3, including preservation of conversations/messages and creation of the memories table.

## 7. Active audit queue

Only unresolved work appears here. Completed items above are excluded.

| Item | Current assessment | Next step |
|---|---|---|
| G-25 — unreadable keys in pooled audio/TTS requests | Source-confirmed; G-02 credential-read recovery is not shared by this helper. | Normalize account-specific Keystore read failures into a recoverable credential error, add credential-specific skip/fallback handling, and test missing/corrupt/Keystore-failure cases across transcription, audio analysis, and TTS. |
| G-26 — unreadable keys in Live transcription/Voice startup | Source-confirmed; only the first eligible account is read. | Add safe pre-connection account fallback and tests; do not retry after a live session has begun. |
| G-27 — HTTP 400 API_KEY_INVALID pool state | Source-confirmed; chat may retry exact invalid-key 400, while auxiliary/live paths do not classify it; no path applies account-level quarantine. | Carry the strict invalid-key classification through chat, pooled audio/TTS, and Live WebSocket error paths into account-level pool state; clear it only after credential replacement. Preserve generic 400 non-retry behavior. |
| G-28 — Memory-suggestion privacy disclosure | Source-confirmed in-app disclosure gap; README already documents the additional Google request. Suggestions remain pending until user approval. | Default Memory suggestions to off or require a clearly worded separate opt-in that states the latest exchange is sent to Google and uses an additional Gemini request; retain the pending-suggestion approval gate. |
| G-29 — audio capture/upload buffer cleanup | Source-confirmed low-priority in-memory cleanup gaps in Live Transcription and both recorded-audio upload loops; Live Voice clears its capture buffer. | Add guaranteed buffer zeroing in `finally` blocks for microphone, audio-upload, and image-copy buffers; add focused cleanup regression tests; do not claim these were saved recordings. |
| G-30 — strict HTTP 400 metadata pairing | Source-confirmed parser/test gap; reason and service can be combined across separate details. | Require the invalid-key reason and Google service to be present in the same trusted ErrorInfo detail; replace the cross-detail positive test with a negative regression case. |
| G-31 — UI handling of local database failures | Source-confirmed unhandled exceptions in memory actions, conversation deletion, and Add-to-chat persistence callbacks; no runtime crash reproduced. | Catch operation failures at the UI boundary, preserve state on failure, and show an error status; add focused failure-path tests. |
| G-32 — composer cleanup after selected-conversation deletion | Source-confirmed stale UI state; normal selection/new-chat paths clear these fields, but deletion does not. | After successful deletion of the selected conversation, discard its draft images and clear draft/edit/original-image/retry/partial/error state before selecting the next conversation; test deletion of selected vs. non-selected chats. |
| G-34 — Live Transcription Retry-After propagation | Source-confirmed missing header propagation on WebSocket handshake failure; HTTP 429 falls back to 60 seconds. | Parse Retry-After in the Live Transcription WebSocket failure path, carry it through the callback, and pass it to `SmartApiPool.recordFailure`; add numeric/date-header tests. |
| G-35 — live-session request accounting | Source-confirmed local counter undercount on failed/pre-audio live-session attempts; external quota treatment is not asserted. | Record one request attempt after a readable key is obtained and immediately before starting each live client; remove the `onReady`-only count and test success/failure attempts without double counting. |
| G-36 — OkHttp certificate blocklist update | Source-confirmed dependency version gap; severity limited because Google Play Services already applies an automatic platform update on supported Android devices. | Upgrade the pinned OkHttp dependency to 4.12.1 or a compatible patched release after checking compile/runtime compatibility; retain standard TLS validation and test Live WebSocket connectivity. |
| G-37 — Live Transcription usage metadata | Source-confirmed parser/callback omission; Google's Live API schema defines usageMetadata with totalTokenCount, and Live Voice already consumes it. | Parse usageMetadata in the transcription client, add a token-usage callback, and record it against the session's account/model; add parser and callback tests. |
| G-38 — top-level Live Transcription events | Source-confirmed parser omission against Google's documented BidiGenerateContent server-message union; nested events remain supported. | Parse top-level `inputTranscription` (and preserve nested handling), with tests for both message shapes and languageCode. |
| G-39 — Live Transcription GoAway handling | Source-confirmed missing lifecycle handling; Live Voice already processes GoAway and stops cleanly. | Parse GoAway, surface a session-ending status, and run the normal stop/cleanup path before the server closes; test idempotent close handling. |
| G-40 — stale README known-boundary text | Source-confirmed documentation drift; G-16 was fixed and merged in PR #24, but README still describes it as open. | Remove or rewrite the stale Known boundaries sentence to match the resolved G-16 implementation. |
| G-41 — backup archive memory/limit enforcement | Source-confirmed full-buffer processing and import/export aggregate-image limit mismatch; no OOM reproduced. | Enforce the 40 MB archive limit while streaming; avoid duplicate full archive buffers where practical; keep the existing incremental 32 MB export check and enforce the same aggregate-image cap during import; make import enforce the same 32 MB image total and test near-limit/over-limit archives. |
| G-42 — remote audio-file deletion verification | Source-confirmed missing HTTP status check and swallowed cleanup errors in both recorded-audio clients. | Check deletion response status, treat already-deleted/not-found appropriately, and record/surface cleanup-not-confirmed without masking the primary transcription/analysis result; test 2xx, 404, 403, and 5xx. |
| G-43 — co-delivered Live Transcription events | Source-confirmed early return in parser; documented interim/final fields are not accumulated together and the final event can be dropped. | Return/dispatch all recognized events from one server message; add a test containing both interim and final fields and assert both callbacks fire. |
| G-44 — Memory-suggestion cancellation | Source-confirmed untracked background job; disabling preferences or clearing memories does not cancel/recheck it. | Do not launch suggestions from stale captured flags; track the suggestion `Job` per conversation, cancel it when Memory/suggestions are disabled, memories are cleared, or its source conversation is deleted, and recheck preferences/source existence before network send and before inserting pending results; test the cancellation/clear/delete race. |
| G-45 — exact Memory-suggestion exchange pairing | Source-confirmed asynchronous re-read of the latest user message after capturing the prior reply; rapid next turn can mismatch the pair. | Capture the exact user message/turn identity together with the completed reply before launching the background task; test a new message arriving before the suggestion task reads history. |
| G-46 — Memory duplicate handling | Source-confirmed all-status duplicate check and non-atomic count/insert; pending rows can block manual activation and concurrent adds can duplicate. | Define pending-vs-active dedup semantics, promote an existing pending row for an explicit manual add or show a clear result, and make duplicate prevention transactional/unique; test pending/manual and concurrent inserts. |
| G-47 — backup byte-array cleanup | Source-confirmed cleanup asymmetry between export-all, single-conversation export, and import failure paths. | Move raw archive, image-byte map, and archive-buffer zeroing into `finally` blocks for every path, including cancellation and decode/write failure; add focused cleanup tests. |
| G-48 — recorded-audio cancellation boundary | Source-confirmed missing `ensureActive()` after upload and before the transcription/analysis request; no race reproduced. | Re-check coroutine activity immediately after upload and before `onTranscriptionRequest`/`onModelRequest`; ensure remote-file cleanup still runs on cancellation; add cancellation-at-boundary tests. |
| G-49 — pooled audio/TTS main-thread I/O | Source-confirmed synchronous Keystore/file/content-resolver work before the clients' IO dispatcher; no ANR reproduced. | Move key reads in pooled, Live startup, and Memory-suggestion paths, URI metadata queries/stream opening, request bookkeeping, pooled request setup, and temporary TTS WAV file writes to `Dispatchers.IO`; keep UI-state updates on Main and test dispatcher placement. |
| G-50 — usage snapshot main-thread computation | Source-confirmed one-second synchronous JSON/Calendar scan on Main; no frame drop measured. | Compute usage/pool snapshots off Main or maintain an incremental observable summary keyed by account/model; avoid reparsing all retained events in each row every second; tie refresh to the Activity STARTED lifecycle; profile Settings with a large synthetic event history. |
| G-51 — audio-analysis token accounting | Source-confirmed GenerateContent usageMetadata is discarded by the audio-analysis client; request count is recorded but token count is not. | Parse `usageMetadata.totalTokenCount`, expose it from `GeminiAudioUnderstandingClient`, and record it for the actual account/model; add response and tracker tests. |
| G-52 — Live Transcription finalization timing | Source-confirmed fixed 700 ms close delay with no final-transcript/turn-complete wait; no packet-delay reproduction. | After audioStreamEnd, wait for final transcript/turn completion or a documented bounded timeout before closing; preserve a fallback timeout and test delayed final events. |
| G-53 — image-only conversation timestamp update | Source-confirmed title-generation null path skips updatedAt; ordering impact requires failed/cancelled response. | Always update the conversation timestamp when appending a user message, independently of whether a title can be generated; add an image-only/blank-content regression test. |
| G-54 — recorded-transcription token accounting | Source-confirmed Interactions API `usage.total_tokens` is discarded by the transcription client; conditional on the model returning usage. | Parse Interactions `usage` totals, expose them from `GeminiTranscriptionClient` and `GeminiTtsClient`, and record them against the actual account/model; add response and tracker tests. |
| G-55 — conversation ordering index | Source-confirmed missing `updatedAt` index on the table sorted by the main conversation-list query; no benchmark run. | Add a composite Room index matching `isArchived ASC, updatedAt DESC` and an `updatedAt DESC` index for `getAll()`, verify the migration/schema snapshot, and compare query plans/scroll performance with a large conversation set. |
| G-56 — Memory list composition scalability | Source-confirmed eager `forEach` composition of all pending/saved memory cards; no large-list profiling. | Use a lazy list or bounded/paged memory list, preserve pending-first ordering, and profile Settings with a large synthetic memory set. |
| G-57 — audio picker provider error handling | Source-confirmed uncaught ContentResolver/provider exceptions in the OpenDocument callback; no faulty provider reproduction. | Wrap metadata lookup in a safe error boundary, return a typed failure, and display the existing file-read error without crashing; test null metadata and provider-thrown exceptions. |
| G-58 — recorded-audio result filename state | Source-confirmed stale `transcriptionFileName` can override the currently selected file's name in audio-analysis result labeling. | Store the file name and instruction alongside each analysis result, clear stale analysis/transcription metadata on new selection, and build Add-to-chat content from that captured snapshot; test A → analyze → select B → analyze/add and instruction edits. |
| G-59 — TTS temporary-file write failure cleanup | Source-confirmed partial cache file can remain if `writeBytes()` throws after creation; startup cleanup eventually removes it. | Keep the created `File` reference outside the write expression and delete it immediately on write failure; add a failing-write cleanup test. |
| G-60 — conversation selector eager composition | Source-confirmed `forEach` composition of all dropdown rows, while the main drawer is lazy; no large-history profiling. | Memoize title filtering with `remember(conversations, searchQuery)` or a derived state; keep the row list lazy and profile with 10,000 conversations. |
| G-61 — Live Voice thinking-token accounting | Source-confirmed parser reads `totalTokenCount` but ignores `thoughtsTokenCount`; Google says thoughts are billed in addition for Gemini 3.8 Live. | Parse `thoughtsTokenCount` and include it in a separate billable-token field or clearly labeled combined total; add parser/tracker tests for absent and positive thoughts counts. |
| G-62 — CI signing-secret exposure | Source-confirmed signing secrets are injected into signed builds triggered by PRs and non-protected branch pushes; no exposure observed. | Run PR checks without signing secrets and build unsigned artifacts; restrict signing to protected `main` or a protected GitHub Environment with required approval, and keep secrets out of PR-controlled workflows. |
| G-63 — source-export secret scanner coverage | Source-confirmed regex misses unquoted values and compound Android signing-secret names; no current leak observed. | Replace/augment the regex with a maintained secret scanner and explicit Android signing patterns; scan staged export content before artifact creation and add unquoted/compound-secret regression fixtures. |
| G-64 — Android CI path-filter coverage | Source-confirmed Gradle catalog/wrapper and scripts paths are omitted from push/PR filters; no missed build failure observed. | Include `gradle/**`, `scripts/**`, wrapper scripts, and any build-logic paths in both filters; add a workflow trigger test or verify by a test-only path change. |
| G-65 — GitHub Actions immutable pinning | Source-confirmed workflow actions use mutable major-version tags; no compromised action observed. | Pin each action to a reviewed full commit SHA, retain a comment with the corresponding version, and enable Dependabot updates for GitHub Actions. |
| G-66 — backup-import cancellation tracking | Source-confirmed `withContext` result can be discarded after file creation but before list append; no cancellation race reproduced. | Register each restored file in the cleanup collection within the same IO block as file creation, or use a cleanup token/path callback that cannot be lost on dispatcher return; add a cancellation-at-return regression test. |
| G-67 — post-commit backup cancellation integrity | Source-confirmed cancellation after Room commit can enter cleanup and delete referenced images; no commit-window reproduction. | Track the database commit boundary and only delete restored files before commit; after commit, preserve files even if UI cancellation occurs. Add a cancellation-after-commit test that verifies attachment files remain readable. |
| G-68 — large conversation message loading | Source-confirmed full Room message list and O(n) history index; no 100,000-message profiling. | Introduce bounded/paged message loading or an explicit supported per-conversation history cap; make retry-context lookup operate on the loaded window and profile large imports. |
| G-69 — Activity state restoration | Source-confirmed transient media/edit state uses `remember`, while draft uses `rememberSaveable` and selected conversation is not saved; no rotation reproduction. | Move composer/edit/media/transcription state into a ViewModel with `SavedStateHandle` or saveable state; persist the conversation/edit context with the draft, and preserve live transcript text when stopping for configuration changes. Add rotation/process-restoration tests. |
| G-70 — startup orphan-image scan | Source-confirmed startup cleanup invokes N+1 full-message snapshot queries and parses attachment metadata on Main; no large-database timing. | Add a DAO query returning only attachment metadata/file names in one query, parse on `Dispatchers.Default/IO`, and avoid materializing message content for orphan cleanup; profile startup with a large history. |
| Gemini SSE transport-loop tests | No production defect confirmed; test coverage gap only. | Deferred until separately approved as helper/test-only work. |
| Broader privacy/performance review | Not exhaustive; no additional defect established in the focused checks above. | Continue targeted review only where a concrete risk surface exists. |
| Z-05 — R8/resource shrinking | Reviewed against actual 12.98 MiB APK; no demonstrated product issue. | Deferred. Reopen only for a concrete size/delivery/startup/security requirement. |
| Room migration upgrade tests | Deferred test-only coverage gap; no migration failure confirmed. | Before the next schema change, add versioned Room schema snapshots and MigrationTestHelper coverage for 1→2→3. Excluded from the actionable finding count. |

---

## 8. Change and approval policy

1. Source findings are documented before implementation.
2. Present a minimal proposal and its regression-test plan for review.
3. Do not create a branch, edit application code, alter Gradle/workflows, or open a PR without the user's explicit approval.
4. Do not merge any PR without separate explicit approval.
5. Update this file after each material review, implementation, merge, CI result, or user-confirmed device test.
6. Mark an item completed only when the change is merged into `main`; record CI and device verification independently.
7. Keep deferred and unverified items visible, but never count completed items as remaining work.

**Audit remains OPEN.** G-01–G-24 are resolved in merged PRs #18–#32. Independent source passes identified G-25–G-32 and G-34–G-70; none are implemented. Performance impact has not been comparatively profiled, and the broader audit is not complete.

**Remaining actionable audit findings: 45** — G-25–G-32 and G-34–G-70. Deferred items (Gemini SSE test-only gap and Z-05/R8) and the broad, undefined future review are excluded from this count.
