# Agent Guide — AUMSAPP_REMAKE

This file tells any coding agent how to work on this project. Read it before changing code.

## Project

A fast, native Android app for the Amrita AUMS portal, built for students.

**v0.1 scope:**
- Secure login with encrypted auto-login
- Attendance summary by semester (published semesters only)
- Marks by semester (published semesters plus the next upcoming one)
- Local caching so cached data appears instantly
- Settings with portal student name/roll, auto-login toggle, clear cache, logout, version, and unofficial notice
- Signed release APK for classmate distribution

**Not in v0.1:**
- Sakai course pages, lab downloads, notifications, iOS, backend server

## Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose (Material 3)
- **Networking:** OkHttp with persistent cookie jar
- **Async:** Kotlin Coroutines + Flow
- **Local cache:** Room
- **HTML parsing:** Jsoup
- **Credential storage:** Android Keystore-backed encryption (never plain SharedPreferences)

## Architecture

```
Compose UI
   ↓ reads instantly
Room local cache  ←  Repository  ←  OkHttp API layer → AUMS portal
                          ↑
              Encrypted credentials + cookies (Android Keystore)
```

Rules:
- **Cache-first, refresh-after:** show cached data immediately, then refresh in background.
- **No WebView.** Call portal endpoints directly and render native UI.
- Fetch attendance and marks in **parallel**.
- Only call the endpoints needed. Never load the full portal home page or menus.
- Isolate all portal URLs, form actions, and HTML parsing in one API/data layer so portal changes are easy to fix.
- **Cache scoping:** Room cache is keyed by normalized username (`trim().lowercase()`). Logout clears the Room database tables, encrypted credentials/cookies, and the signed-in ViewModels (`SessionViewModelStore`); Settings > Clear cache clears only the Room cache and refreshes both tabs.
- **Semester selectors:** Attendance shows only semesters with published attendance (`course_count > 0`). Marks shows portal options through one semester after the latest published one (or the first option when none are published), using cached `componentCount`; empty next semesters can be selected and show “No marks published for this semester”. Never hardcode semester IDs or counts.
- **Session expiry:** Data APIs ask `AuthRepository.currentHttpClient()` on every call. One transparent `renewSession()` attempt handles expired sessions; explicit `reportSessionConflict()` signs out with the conflict message.
- **Settings profile:** The student name, roll number, and program/branch are parsed from the attendance summary page header and cached per account so Settings works offline. The stored password is never displayed or prefilled; enabling auto-login re-verifies the password with a fresh portal login before saving.

## Security rules (must follow)

- Never commit credentials, session cookies, tokens, or personal student data to the repo.
- Never hardcode passwords, roll numbers, or cookies in source, tests, or logs.
- Never log passwords, cookies, or raw login responses.
- Store credentials encrypted using Android Keystore. Disable backup for credential storage.
- Use HTTPS only; do not enable cleartext traffic.
- If the portal login fails, show a clear error. Do not silently retry with stored credentials forever.
- Respect the portal's single-device session behavior: reuse a valid saved session; only re-login when expired.

## Known portal flow (researched)

- **CAS login:**
  1. `GET https://aumsam.amrita.edu/cas/login?service=<index.jsp URL>` with cookie jar
  2. Parse hidden input `execution`
  3. `POST` same URL with `username`, `password`, `execution`, `_eventId=submit`, `submit=LOGIN`
  4. Follow redirect; keep cookies (`TGC`, `JSESSIONID`, `authorized_token`)
- **Attendance:**
  - Page: `/aums/Jsp/Attendance/AttendanceReportStudent.jsp?action=UMS-ATD_INIT_ATDREPORTSTUD_SCREEN&isMenu=true`
  - POST fields (form-encoded, follow redirects):
    - `Page_refIndex_hidden=1`
    - `htmlPageTopContainer_action=UMS-ATD_CHANGESEM_ATDREPORTSTUD_SCREEN` (load courses for semester) or `UMS-ATD_SHOW_ATDSUMMARY_SCREEN` (summary)
    - `htmlPageTopContainer_selectSem=<semesterId>`
    - `htmlPageTopContainer_selectCourse=0`
    - `htmlPageTopContainer_selectType=0`
    - `htmlPageTopContainer_status=`
    - `htmlPageTopContainer_notify=I`
  - Semester options observed: `590`–`597` = semesters 1–8, `857` = semester 9; `0` = Select. Only semesters with data return summary rows.
  - The summary response also carries the student header (`Roll No:`, `Name:`, `Academic Program & Branch:`), wrapped in nested layout tables; parse only leaf rows whose cells are label/value pairs.
  - A single summary POST (`UMS-ATD_SHOW_ATDSUMMARY_SCREEN`) is enough to probe whether a semester has published attendance; probe results are stored in the existing report cache, so use `course_count > 0` instead of fetching all nine semesters up front.
  - Summary table columns: `Course Code | Course Name | Type | Academic Period | Exam Type | No of Classes | Class Attended | %`
  - Each course+type is one row (`Theory` or `Practical/Clinical`); a following `Total` row repeats the combined % for that course with blank code/name/held/attended. Skip `Total` rows when building course items.
  - Values may be decimals (`6.0`, `85.71`). Portal does not show an overall percentage — compute weighted overall from attended/held if shown.
- **Marks:**
  - Page: `/aums/Jsp/Marks/ViewPublishedMark.jsp?action=UMS-EVAL_STUDMARKVIEW_INIT_SCREEN&isMenu=true`
  - Semester select: `htmlPageTopContainer_selectStep`; options observed `590` = sem 1, `591` = sem 2 (only semesters registered for the account; `0` = Select).
  - POST to the same URL with:
    - `Page_refIndex_hidden=1`
    - `htmlPageTopContainer_action=UMS-EVAL_STUDMARKVIEW_SELSEM_SCREEN`
    - `htmlPageTopContainer_selectStep=<semesterId>`
    - `htmlPageTopContainer_status=`
    - `htmlPageTopContainer_notify=I`
  - Mark report table: header row `Exam Name | Academic Period | Exam Type | <course code>...`; following rows are exam components (e.g. Assignment, Class test I, Midterm evaluation) with period, type (`Regular`), then one value per course. Cells may be empty, numeric (`10.0`), or `NP` (Not Published). A semester with no data returns the page/header with no mark rows and the `NP: Not Published` legend.
  - A single POST with `htmlPageTopContainer_action=UMS-EVAL_STUDMARKVIEW_SELSEM_SCREEN` works as a probe without the init GET; its result sets `componentCount` for selector visibility.
  - Semester visibility: compute from cached portal option order and `componentCount > 0`, e.g. Sem 1 published, Sem 2 & 3 not → show Sem 1 and Sem 2, hide Sem 3; nothing published → show only the first option. Attendance never uses this rule.
  - Separate View Grades page exists at `/aums/Jsp/StudentGrade/StudentPerformanceWithSurvey.jsp?action=UMS-EVAL_STUDPERFORMSURVEY_INIT_SCREEN&isMenu=true`; not part of v0.1 unless scope changes.
- **Sakai:** out of scope for v0.1.

## Do / Don't

- **Do** keep functions small and parsing code testable.
- **Do** handle empty semesters, expired sessions, network errors, and portal markup changes gracefully.
- **Do** keep UI responsive with loading, error, and offline-cache states.
- **Don't** add a backend that stores student passwords.
- **Don't** use the official Amrita logo or imply this is an official app.
- **Don't** add extra features outside the current phase without updating the plan.

## Conventions

- **App name:** `AUMS Blink` (neutral, unofficial — no official Amrita branding)
- **Package / applicationId:** `dev.aums.blink`
- Kotlin style: standard Kotlin conventions, 4-space indentation.
- Naming: `AttendanceRepository`, `MarksRepository`, `AuthRepository`, `PortalApi`, etc.
- Keep portal HTML selectors/actions in named constants.
- One commit/change should do one clear thing.

## Logbook

Update `logbook.md` after meaningful work. Append a new dated entry only — do not rewrite old entries.

Format:

```md
## YYYY-MM-DD
- Planned:
- Problem / Error:
- Tried:
- Solved:
- Next:
```

## Project layout

- `app/src/main/java/dev/aums/blink/MainActivity.kt` — entry point, Compose root, and session-scoped ViewModel store wiring
- `app/src/main/java/dev/aums/blink/BlinkApplication.kt` — owns the app-wide DB, auth repository, caches, and shared attendance/marks API/repository factories
- `app/src/main/java/dev/aums/blink/ui/` — Compose theme, auth gate, login screen, attendance/marks/settings screens, app shell, and `SessionViewModelStore`
- `app/src/main/java/dev/aums/blink/data/auth/` — CAS endpoints, login HTML parser, auth client, repository, ViewModel
- `app/src/main/java/dev/aums/blink/data/secure/` — Android Keystore encryption, saved credentials, encrypted cookie jar
- `app/src/main/java/dev/aums/blink/data/attendance/` — attendance endpoints, HTML parser, OkHttp API, cache-first repository, ViewModel
- `app/src/main/java/dev/aums/blink/data/marks/` — marks endpoints, matrix HTML parser, OkHttp API, cache-first repository, ViewModel
- `app/src/main/java/dev/aums/blink/data/profile/` — cached `StudentProfile` model used by Settings
- `app/src/main/java/dev/aums/blink/data/settings/` — `SettingsViewModel` for profile, auto-login toggle, and clear-cache actions
- `app/src/main/java/dev/aums/blink/data/cache/` — Room database (v3), attendance/marks/profile entities and DAOs, cache mapping, migrations
- `app/schemas/` — exported Room schemas v1–v3 (committed for future migrations)
- `app/src/main/res/` — manifest resources, adaptive icon, theme, backup rules
- `gradle/libs.versions.toml` — all dependency and plugin versions
- v0.1 implementation is complete; remaining work is distribution only (share the signed release APK with classmates; keep the local signing keystore for future updates)

## Build / Run / Test

Local toolchain used during development:
- JDK 21 (`/usr/lib/jvm/java-21-openjdk`)
- Android SDK at `~/Android/Sdk` (platform `android-37.1` for `compileSdk = 37`, `compileSdkMinor = 1`; build-tools `36.0.0`)
- `local.properties` has `sdk.dir` and is gitignored — never commit it
- Gradle wrapper 9.9.4, AGP 9.5.3, Kotlin/Compose plugin 2.4.21, KSP 2.3.15

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk
export ANDROID_HOME="$HOME/Android/Sdk"
./gradlew testDebugUnitTest assembleDebug lintDebug
./gradlew assembleRelease
```

Release signing (local only, never commit):
- `keystore.properties` at repo root (`storeFile=keystore/aums-blink-release.jks`, `storePassword`, `keyAlias`, `keyPassword`)
- `keystore/aums-blink-release.jks` (PKCS12, RSA 4096)
- Both match `.gitignore` (`keystore.properties`, `*.jks`). Back up the keystore and passwords safely; every future update for installed classmates must be signed with the same key.
- Without `keystore.properties`, `app/build.gradle.kts` still configures `release` (R8 + resource shrinking) but leaves it unsigned. With the local file, `assembleRelease` produces the signed `app/build/outputs/apk/release/app-release.apk` (currently ~1.7 MB). Verify with `"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk`.
- Release builds enable R8 minification and resource shrinking; debug builds use the default debug key. Debug and release installs cannot replace each other, so uninstall one before installing the other.
