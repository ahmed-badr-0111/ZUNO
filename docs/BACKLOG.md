# ZUNO Backlog (Active Only)

Rules:
- One line per item. No essays, no boilerplate disclaimers.
- Delete items once their PR is merged (git log & PRs are the archive).
- Max 3-5 related items per batch PR (same bucket). High-risk items go solo.

## P1 — Crash / Data Loss / Security
<!-- - [ ] [ci-security] Short title — `path/File.kt` -->

## P2 — Broken UX / State / Main-Thread / Accuracy

## P3 — Meaningful Perf / Docs / Hardening
- [ ] [ci-security] Add Debug-build and critical UI-flow coverage to CI; keep emulator instrumentation opt-in — `.github/workflows/android-build.yml`
- [ ] [ci-security] Verify required checks and branch rules are configured as intended — GitHub repository settings
- [ ] [ui-perf-docs] Organize flat root Kotlin files into feature subpackages, consolidate over-split tiny files, and remove verified unused code (solo PR, no new splits, zero behavior change) — app/src/main/java/com/ahmedbadr/myai/
