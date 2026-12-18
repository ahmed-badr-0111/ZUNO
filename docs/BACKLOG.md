# ZUNO Backlog (Active Only)

Rules:
- One line per item. No essays, no boilerplate disclaimers.
- Delete items once their PR is merged (git log & PRs are the archive).
- Max 3-5 related items per batch PR (same bucket). High-risk items go solo.

## P1 — Crash / Data Loss / Security
<!-- - [ ] [ci-security] Short title — `path/File.kt` -->

## P2 — Broken UX / State / Main-Thread / Accuracy
- [ ] [pool-usage] Require HTTP 400 API-key reason and service to come from the same Google error detail before failover — `GeminiGenerateContentClient.kt`, `GeminiApiFailoverPolicyTest.kt`

## P3 — Meaningful Perf / Docs / Hardening
- [ ] [ci-security] Align documented release alias variable with Gradle/CI (`ANDROID_KEY_ALIAS`) — `AGENTS.md`
- [ ] [data-backup] Clear image-byte buffers on all-chat export success and failure — `app/src/main/java/com/ahmedbadr/myai/MyAiApp.kt`
