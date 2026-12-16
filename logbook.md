## 2026-12-16
- Planned: Finish Phase 0 — map the remaining portal endpoints (View Marks) and confirm attendance response markup, then document findings.
- Problem / Error: Marks endpoint was unmapped; attendance table includes `Total` rows and mixed Theory/Practical rows; semester IDs differ between portals (attendance `590`–`597` + `857`, marks only `590`/`591` for this account).
- Tried: Reused the CAS session cookies; probed View Marks with POST action `UMS-EVAL_STUDMARKVIEW_SELSEM_SCREEN` for semesters `590`/`591`; probed attendance `CHANGESEM` and `SHOW_ATDSUMMARY` for `590`/`591`; inspected raw table HTML and select options.
- Solved: Documented CAS, attendance, and marks endpoints plus response structures and edge cases in `agent.md` and `srs.md`. Marks returns a matrix of exam components × courses with numeric, blank, or `NP` cells; a no-data semester returns no mark rows. Attendance returns course+type rows each followed by a `Total` row; portal shows no overall percentage.
- Next: Start Phase 1 — create the Android project skeleton (Kotlin + Jetpack Compose + Material 3, OkHttp, Coroutines/Flow, Room, Jsoup, Android Keystore storage), then Phase 2 auth.

## 2026-12-16
- Planned: Phase 1 — create the Android project skeleton for AUMS Blink (`dev.aums.blink`) with Compose, Material 3, and the planned dependency stack; initialize git and commit.
- Problem / Error: Machine had no Android SDK or Gradle. First build hit a transient TLS `bad_record_mac` downloading `bundletool`; a concurrent compile held the Gradle configuration-cache lock; `checkDebugAarMetadata` failed because Compose 1.13.1 requires compileSdk 37.1 while the project was on 37.0.
- Tried: Installed local Android SDK (cmdline-tools, platform-tools, `platforms;android-37.0` and `platforms;android-37.1`, `build-tools;36.0.0`) and Gradle 9.9.4 under the home directory; used JDK 21; retried the dependency download; bumped `compileSdk = 37`, `compileSdkMinor = 1`.
- Solved: `assembleDebug` builds a 14 MB debug APK and wrapper `testDebugUnitTest` passes. Pinned AGP 9.5.3, Kotlin/Compose plugin 2.4.21, KSP 2.3.15, Compose BOM 2026.12.00, Room 2.8.5, OkHttp 5.5.1, Jsoup 1.24.1, Coroutines 1.11.0. Added Material 3 shell with Attendance / Marks / Settings placeholder tabs, ink-and-paper + vermilion theme, adaptive launcher icon, HTTPS-only, backups disabled. Documented toolchain in `agent.md`.
- Next: Commit Phase 1 locally; then Phase 2 — auth (CAS login client, Android Keystore-backed credential storage, cookie/session persistence, auto-login, logout).
