<div align="center">

<img src="assets/AmriGO_AUMS_Portal_Banner.png" alt="AmriGO: AUMS portal, natively" width="100%">

# AmriGO

**A fast, native Android app for the Amrita AUMS portal, built for students.**

Attendance, marks, grades and course work, without the WebView.

[![Release](https://img.shields.io/github/v/release/Sehil2006/AmriGO)](https://github.com/Sehil2006/AmriGO/releases)
[![Downloads](https://img.shields.io/github/downloads/Sehil2006/AmriGO/total)](https://github.com/Sehil2006/AmriGO/releases)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)

### [⬇️ Download the latest APK](https://github.com/Sehil2006/AmriGO/releases/latest)

</div>

> [!IMPORTANT]
> **Unofficial app.** AmriGO is not affiliated with or endorsed by Amrita Vishwa
> Vidyapeetham. It uses no official Amrita branding or logo.

> [!WARNING]
> **Testing phase, Amritapuri only.** AmriGO is currently in testing. It only
> supports the AUMS portal for Amritapuri campus students for now.

## ✨ Features

- 🔐 **Secure auto-login**, encrypted with Android Keystore (AES-256-GCM)
- 📅 **Attendance** for published semesters, with a per-course breakdown
- 📝 **Marks and Grades** by semester, including the portal's View Grades report
- 🌐 **Sites** grouped by academic term and course site
- 📂 **Resources**: browse folders, preview and download files to
  `Download/AUMS/<course code>/` or a folder you choose
- 📤 **Assignments**: view details and attachments, submit text or files
- ⚡ **Instant loading** from the local cache, refreshed in the background
- 📴 **Offline startup**: stay signed in and see your cached data without a network

## 🆕 Recent Updates

### v0.7.1.7
- Releases are now signed with a release key (no longer debug builds), fixing the "potentially dangerous / not verified" install warning
- Optimized release APK: ~2.3 MB instead of ~16 MB debug builds, saving storage
- Note: uninstall any older debug build once before installing this signed release

### v0.7.1.6
- Removed the "Published by AUMS" line from the CGPA box
- CGPA and SGPA boxes now share an even, balanced size
- Screenshots and screen recording are now enabled in the app

### v0.7.1.5
- CGPA and SGPA boxes now align the official/expected badge to the right
- Courses and credits moved out of the SGPA box to a single line under the semester title, with no repeated course count

### v0.7.1.4
- Redesigned the CGPA and SGPA boxes on **Grades** so they no longer look cramped when shown side by side
- Labels, score values and course/credit details now stack cleanly with roomier padding and larger text

### v0.7.1.3
- Yellow dot on a course card in **Sites** when the course has an incomplete (drafted or not submitted) assignment
- Course name shown in smaller text under the course code, taken from the AUMS Attendance page and falling back to the Grades page
- Course name also shown under the course heading on the course page

### v0.7.1.2
- Links inside assignment instructions, such as "Questions here", are now clickable
- AUMS content files open in the in-app viewer; other links open in the browser
- Instruction links are cached so they keep working offline

## 📱 Screens

| Screen | What you see |
|---|---|
| 🏠 **Home** | Overview, attendance ring, pending assignments |
| 📅 **Attendance** | Semester pills, severity ring, course cards |
| 📊 **Marks & Grades** | Marks / Grades toggle, compare, credits editor |
| 🌐 **Sites** | Terms, course sites, resources, assignments |

<p align="center">
  <img src="assets/screenshots/home.jpg" width="19%" alt="Home">
  <img src="assets/screenshots/home_1.jpg" width="19%" alt="Home offline">
  <img src="assets/screenshots/attendance.jpg" width="19%" alt="Attendance">
  <img src="assets/screenshots/marks.png" width="19%" alt="Marks and Grades">
  <img src="assets/screenshots/sites.png" width="19%" alt="Sites">
</p>

## 🚀 Get Started

1. Download the APK from [Releases](https://github.com/Sehil2006/AmriGO/releases/latest).
2. Install it on a phone running Android 8.0 or newer.
3. Sign in with your AUMS student account.

Current version: `0.7.1.7`. If your installed version has no in-app updater,
install the latest APK manually once. Later releases appear in the app.

## 🔒 Privacy and Security

- HTTPS-only portal links
- Credentials and cookies encrypted using the Android Keystore
- Logout clears the cache and saved credentials
- No backend server and no secrets in the repository

## 🧩 How It Works

```mermaid
flowchart LR
    UI[Compose UI] <--> R[Repository]
    R <--> C[(Room cache)]
    R <--> API[OkHttp API layer]
    API <--> P[AUMS portal]
    K[Android Keystore] -. credentials + cookies .-> API
```

Cached data appears first, then refreshes. All portal URLs and HTML parsing stay
in `data/`, so portal changes are easy to fix.

**Built with:** Kotlin, Jetpack Compose (Material 3), OkHttp, Coroutines + Flow,
Room (v10), Jsoup.

**Not in scope:** notifications, iOS, timetable, fee details.

## 🛠️ For Developers

<details>
<summary><b>Build from source</b></summary>

Toolchain: JDK 21, Android SDK (platform `android-37.1`, build-tools `36.0.0`),
Gradle 9.9.4, AGP 9.5.3, Kotlin/Compose plugin 2.4.21, KSP 2.3.15.

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk
export ANDROID_HOME="$HOME/Android/Sdk"

./gradlew testDebugUnitTest assembleDebug lintDebug
./gradlew assembleRelease
```

`local.properties` holds `sdk.dir`. Release signing uses `keystore.properties`
and `keystore/aums-blink-release.jks`. All are gitignored and must never be
committed. Without the signing files, the release APK is unsigned.

In-app updates are configured in `local.properties`:

```properties
updateRepo=Sehil2006/AmriGO
updateToken=<read-only token>
```

`app/build.gradle.kts` adds these to `BuildConfig`. The updater only sees GitHub
releases that include an `.apk` asset.

</details>

<details>
<summary><b>Project layout</b></summary>

```text
app/
├── schemas/                      Room schemas (v1–v8)
└── src/main/
    ├── java/dev/aums/blink/
    │   ├── MainActivity.kt       Entry point, Compose root
    │   ├── BlinkApplication.kt   App-wide DB, auth, caches, factories
    │   ├── ui/                   Theme, auth gate, shell, tabs, settings
    │   └── data/
    │       ├── auth/             Login
    │       ├── secure/           Encryption, saved logins, cookies
    │       ├── attendance/       Attendance
    │       ├── marks/            Marks
    │       ├── grades/           Grade report and calculator
    │       ├── sites/            Sites, resources, assignments
    │       ├── home/             Home feed
    │       ├── profile/          Student profile and photo
    │       ├── settings/         Settings
    │       ├── update/           In-app updates
    │       └── cache/            Room database
    └── res/                      Resources, fonts, theme
gradle/libs.versions.toml         Dependency versions
```

</details>

## 📚 Docs

- [`agent.md`](agent.md): architecture, portal flow notes, coding rules
- [`logbook.md`](logbook.md): development log
- [`FONT_LICENSES.md`](FONT_LICENSES.md): bundled font licences

## 📄 Licence

Bundled fonts use the SIL Open Font License 1.1. See
[`FONT_LICENSES.md`](FONT_LICENSES.md). Material Symbols glyph paths are
Apache-2.0.
