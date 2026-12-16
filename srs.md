# Software Requirements Specification (SRS)

## AUMSAPP_REMAKE — v0.1

**Date:** 2026-12-16
**Status:** Draft for v0.1

---

## 1. Purpose

Build a fast native Android app for the Amrita AUMS portal so students can check their attendance and marks much faster than the slow WebView-based portal/app.

The app works around the slowness of the legacy portal by:
- Calling the portal endpoints directly instead of loading the full web portal in a WebView
- Rendering native Android UI
- Showing cached data instantly and refreshing in the background

## 2. Scope

### In scope for v0.1
- Android only
- Login with student AUMS credentials
- Secure encrypted auto-login
- Attendance summary grouped by semester and course
- Marks view grouped by semester
- Local cache for offline/fast display
- Manual refresh (pull to refresh)
- Distribution to classmates as a signed APK

### Out of scope for v0.1
- iOS
- Sakai / course materials / lab downloads
- Notifications
- Backend/proxy server
- Fee details, timetable, profile editing, etc.
- Publishing to Play Store

## 3. Users

- Primary: the developer and classmates (Amrita students using AUMS)
- Each student logs in with their own credentials
- Credentials remain on the user's device only

## 4. Functional Requirements

### FR-1 Login
- User can enter username and password.
- App authenticates through the AUMS CAS login flow.
- App saves credentials encrypted on-device for auto-login (user can opt out via "Remember me" toggle).
- App shows clear error messages for wrong credentials, network failure, portal change, and session conflicts.

### FR-2 Session management
- App stores session cookies and reuses them while valid.
- If session expires, app re-authenticates using saved credentials.
- If the portal reports another active session/device conflict, app shows a clear message.
- User can log out, which clears credentials, cookies, and cached student data.

### FR-3 Attendance
- User can select a semester (defaults to the latest semester that has data).
- App shows each course with:
  - Course code
  - Course name
  - Class type (Theory / Practical)
  - Classes held
  - Classes attended
  - Attendance percentage
- Shows overall attendance percentage.
- Color coding: red below 75%, orange 75–80%, green above 80%.
- Shows "last updated" time and supports pull-to-refresh.

### FR-4 Marks
- User can select a semester.
- App shows the semester mark report returned by the portal: exam components (e.g. Assignment, Class test I, Midterm evaluation) crossed with registered courses.
- Numeric marks are shown per course; blank cells and `NP` (Not Published) are handled clearly.
- Handles semesters with no data (empty state, no crash).

### FR-5 Local cache
- Attendance and marks are cached per user account and semester.
- Cached data is shown immediately on app open / screen switch, then refreshed in background.
- Cache is not shared between different logged-in accounts.
- Cache is cleared on logout.

### FR-6 Settings
- Show logged-in student name and roll number (from portal).
- Toggle auto-login / remember me.
- Clear cache.
- Log out.
- Show app version and "unofficial app" notice.

## 5. Non-Functional Requirements

### NFR-1 Performance
- Cached screens visible in under 1 second after app open.
- Fresh attendance/marks sync should complete in roughly 1–3 seconds when portal responds normally (server latency dominated).
- Attendance and marks fetched in parallel where needed.
- App cold start should be minimal: no WebView, lazy initialization, R8/minification enabled in release.

### NFR-2 Security & privacy
- HTTPS only; cleartext traffic disabled.
- Credentials encrypted with Android Keystore-backed keys.
- Credential storage excluded from backup.
- No credentials, cookies, or personal data logged or committed to the repository.
- No third-party server receives student credentials.
- Clear all local user data on logout.

### NFR-3 Reliability
- Graceful handling of:
  - Expired session
  - Portal downtime / timeout
  - Changed portal HTML or form actions
  - Empty semesters
  - Offline mode (show cached data with offline indicator)
- Errors should be actionable, not crash the app.

### NFR-4 Usability
- Simple Material 3 UI.
- Clear loading states, error states, and refresh controls.
- No dead ends: every error screen has retry or back option.

### NFR-5 Maintainability
- Portal endpoints and parsing isolated in a data/API layer.
- Repository layer separates network and cache.
- Code structured so new features (timetable, labs, notifications) can be added later.

## 6. External Interfaces

### 6.1 AUMS CAS login
- `GET /cas/login?service=...` to obtain form and `execution` token
- `POST /cas/login?service=...` with `username`, `password`, `execution`, `_eventId=submit`, `submit=LOGIN`
- Follow redirect and store cookies

### 6.2 Attendance endpoints
- Init page: `/aums/Jsp/Attendance/AttendanceReportStudent.jsp?action=UMS-ATD_INIT_ATDREPORTSTUD_SCREEN&isMenu=true`
- Semester change action: `UMS-ATD_CHANGESEM_ATDREPORTSTUD_SCREEN`
- Summary action: `UMS-ATD_SHOW_ATDSUMMARY_SCREEN`
- All form POSTs include `Page_refIndex_hidden=1`, `htmlPageTopContainer_action`, `htmlPageTopContainer_selectSem`, `htmlPageTopContainer_selectCourse=0`, `htmlPageTopContainer_selectType=0`, `htmlPageTopContainer_status=`, `htmlPageTopContainer_notify=I`; follow redirects.
- Semester IDs observed: `590`–`597` = semesters 1–8, `857` = semester 9 (`0` = Select).
- Summary response table columns: Course Code, Course Name, Type (`Theory` / `Practical/Clinical`), Academic Period, Exam Type, No of Classes, Class Attended, %. Each course+type row is followed by a `Total` row for that course (skip when building course list). Only semesters with data return rows.

### 6.3 Marks endpoints
- Init page: `/aums/Jsp/Marks/ViewPublishedMark.jsp?action=UMS-EVAL_STUDMARKVIEW_INIT_SCREEN&isMenu=true`
- Semester change action: `UMS-EVAL_STUDMARKVIEW_SELSEM_SCREEN`, POST to the same URL with `Page_refIndex_hidden=1`, `htmlPageTopContainer_action=UMS-EVAL_STUDMARKVIEW_SELSEM_SCREEN`, `htmlPageTopContainer_selectStep=<semesterId>`, `htmlPageTopContainer_status=`, `htmlPageTopContainer_notify=I`; follow redirects.
- Semester IDs observed: `590` = semester 1, `591` = semester 2 (only registered semesters appear; `0` = Select).
- Response is a mark report table: header row `Exam Name | Academic Period | Exam Type | <course code>...`; following rows are exam components with values per course that may be numeric, blank, or `NP` (Not Published). A semester with no data returns no mark rows.
- A separate View Grades page (`/aums/Jsp/StudentGrade/StudentPerformanceWithSurvey.jsp?action=UMS-EVAL_STUDPERFORMSURVEY_INIT_SCREEN&isMenu=true`) exists but is outside v0.1 scope.

### 6.4 Dependencies
- Network: HTTPS to `aumsam.amrita.edu`
- Device: Android phone with internet access

## 7. Constraints

- Portal is unofficial/undocumented; endpoints can change without notice.
- No official API key or OAuth flow known.
- Auto-login requires storing the password on-device (encrypted) because CAS has no refresh token flow.
- Portal appears to allow one active device/session at a time; app must handle session conflicts.
- Must not impersonate official Amrita app or use official branding.

## 8. Assumptions

- Users have valid AUMS accounts.
- The legacy portal responds to direct HTTP requests as tested.
- The student's account has access to attendance and marks for the selected semesters.
- Classmates installing the APK understand it is an unofficial app and enter their own credentials only in the app.

## 9. Risks

| Risk | Impact | Mitigation |
|---|---|---|
| Portal markup/actions change | Features break | Isolate parsing; show clear error; release quick fix |
| Single-device session conflict | Login fails or other device logged out | Reuse saved session; handle conflict message |
| Stored password compromise | Account security | Keystore encryption, no backups, no logs, logout clears data |
| Legal/ToS concerns for campus distribution | App may be asked to stop | Personal/classmate distribution, neutral branding, no server, no official claims |
| Slow portal server | Refresh still slow | Cache-first UI; parallel requests; clear loading indicators |

## 10. Acceptance Criteria for v0.1

- User can log in with valid AUMS credentials and see their name/roll number.
- Wrong credentials show a clear error.
- Auto-login works after app restart until user logs out.
- Attendance for available semesters matches portal values.
- Marks for available semesters matches portal values.
- Cached attendance/marks appear quickly after reopening the app without network.
- Turning off network shows cached data with an offline/error hint.
- Logout clears credentials, cookies, and cached data.
- Signed release APK installs and runs on a normal Android phone.

## 11. Future Roadmap (not v0.1)

- v0.2: Timetable, fee details, Sakai course/lab downloads
- Later: Notifications when attendance drops or new lab sheet appears
- Later: iOS (if needed) / Kotlin Multiplatform shared core
- Later: Optional opt-in sync backend without storing passwords (design carefully)
