# Software Requirements Specification (SRS)

## AUMSAPP_REMAKE — v0.2

**Date:** 2026-12-18
**Status:** Draft for v0.2

---

## 1. Purpose

Build a fast native Android app for the Amrita AUMS portal so students can check their attendance and marks and use course sites (resources and assignments) much faster than the slow WebView-based portal/app.

The app works around the slowness of the legacy portal by:
- Calling the portal endpoints directly instead of loading the full web portal in a WebView
- Rendering native Android UI
- Showing cached data instantly and refreshing in the background

## 2. Scope

### In scope for v0.2
- Android only
- Login with student AUMS credentials
- Secure encrypted auto-login
- Attendance summary grouped by semester and course
- Marks view grouped by semester, with a Marks | Grades toggle and a dedicated View Grades report for the selected semester
- Sites section (fourth bottom tab) grouped by academic term and course site
- Course Resources: browse folders and download/open PPT, PDF, and other course files into a persistent AUMS/<course code>/ folder
- Course Assignments: view assignment details and attachments, upload submission files, save drafts, and submit assignments
- Local cache for offline/fast display, including sites, resources, assignments, attachments, and profile photo
- Manual refresh (pull to refresh)
- Distribution to classmates as a signed release APK

### Out of scope for v0.2
- iOS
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
- Sign-in uses the AmriGO brand surface (ink ground, pale-teal primary, Space Grotesk display + Manrope body) and covers the default, username-focused, password-visible, signing-in, incorrect-credentials, and portal-unreachable states.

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
- Course cards do not show a blank “waiting for marks” count. Score tiles open Compare; course-detail exam rows are read-only (no tap action, no compare icon).
- Compare shows the selected exam across courses, with the exam chooser in a single horizontally scrollable row.
- Handles semesters with no data (empty state, no crash).
- A Marks | Grades toggle under the semester picker switches to a dedicated Grades view in the same visual style. It shows course code, course name, type/term meta, and grade for each published row, or a clear “Result not published” empty state when the portal has no result.

### FR-5 Local cache
- Attendance, marks, grades, Sites, and profile photo data are cached per user account and semester/site.
- Cached data is shown immediately on app open / screen switch, then refreshed in background.
- Cache is not shared between different logged-in accounts.
- Cache is cleared on logout.

### FR-6 Settings
- Show logged-in student name and roll number (from portal).
- Show the student profile photo fetched from the AUMS portal and cached per account, with a fallback icon when unavailable.
- Toggle auto-login / remember me.
- Choose where Sites downloads are saved (default `Internal storage/Download/AUMS/<course code>/`, or a folder picked in Settings under `<chosen>/<course code>/`).
- Clear cache (includes temporary previewed/picked site files, but keeps saved AUMS downloads).
- Log out.
- Show app version and "unofficial app" notice.

### FR-7 Sites
- Fourth bottom tab **Sites** shows course sites grouped by academic term; the follower-only Home/workspace entry and the `OTHER` term are hidden.
- Each site opens a course page with a pinned **Resources** / **Assignments** switcher always available (does not wait for tool discovery); **Resources** begins loading immediately in parallel with tool discovery.
- **Resources** lists folders and files from the site content directory; folders can be opened and file taps save the file to `AUMS/<course code>/` (or the chosen folder under `<course code>/`) and open it in a viewer. Repeated taps on an already-downloaded file open the saved local copy without re-downloading; files persist in shared storage across sessions, cache clears, and logout.
- **Assignments** lists assignments with status, open date, and due date; each opens a detail page with summary, instructions, additional resources, uploaded submission attachments, and any text submission area.
- Assignment submission supports choosing upload files (up to 5 files, 25 MB each), previewing/removing them, hiding saved draft attachments locally like the portal's Remove link, saving the draft with those removals and any replacement uploads on the first **Submit** tap, and confirming final submission through an in-app dialog on the second **Final Submit** tap.
- Portal error/confirmation banners are surfaced clearly, and cached data is shown immediately then refreshed.
- Sites data is isolated per account, cached locally, and cleared on logout or clear cache.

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
- Native Compose UI on the AmriGO brand surface (Material 3 components).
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
- **View Grades:** `/aums/Jsp/StudentGrade/StudentPerformanceWithSurvey.jsp?action=UMS-EVAL_STUDPERFORMSURVEY_INIT_SCREEN&isMenu=true`.
- The client GETs the init page first to establish portal screen state, then POSTs semester selection to the same URL with `Page_refIndex_hidden=1`, `htmlPageTopContainer_action=UMS-EVAL_STUDPERFORMSURVEY_CHANGESEM_SCREEN`, `htmlPageTopContainer_selectStep=<semesterId>`, `htmlPageTopContainer_status=`, `htmlPageTopContainer_notify=I`. A POST without the preceding GET returns `ErrorPageDisplay.jsp` (`Specified row (-1) is out of range.`).
- Response contains `<div id="Grades">` with a table whose columns are `Sem | Course Code | Course Name | Academic Term Period | Type | Grade`; hidden status carries messages such as `Result Not Published.` when no grade rows exist. Parsing tolerates the portal's malformed `<b>`/`<span>` markup and nested layout tables.

### 6.4 Sites (Sakai) endpoints
- After CAS login, `GET /portal/login` establishes the portal/Sakai session and redirects to `/portal`.
- Sites page: `GET /portal` (or the portal sites page) parsed by `.fav-sites-term` blocks containing `h3.favorites-term-header` and `.favoriteSiteList .fav-sites-entry` links (`title` attribute and `/portal/site/{siteId}`); term groups are ordered newest-first by starting year, with Summer → Even → Odd inside a year (even semester before odd).
- Site tools: `GET /portal/site/{siteId}`; tool menu anchors `#toolMenu a.Mrphs-toolsNav__menuitem--link` provide the `Resources` and `Assignments` tool URLs (`/portal/site/{siteId}/tool/{uuid}`). Sakai omits the current tool from the menu; the inline `menuMessage` script (`pageTitle`/`pageLink`) recovers it when the portal redirects to the last opened tool.
- Resources listing: `GET /access/content/group/{siteId}/` directory index (`.directoryIndex ul li a[href]`); folders are navigable and files are downloadable from the resolved URL. Opening a site starts on Assignments; Resources loads on demand when selected.
- Assignments list: `GET` the Assignments tool URL with `sakai_action=doView_student` (resets Sakai's remembered detail view to the list; a bare tool URL can return a previously opened assignment); table rows contain Attachments, Assignment Title, Status, Open Date, Due Date; draft details use `assignmentReference=/assignment/a/...&sakai_action=doView_submission`, submitted details use `submissionId=/assignment/s/...&sakai_action=doView_grade`.
- Assignment detail: `GET` the assignment detail URL (redirects through CAS to `/portal/site/{siteId}/tool/{uuid}?panel=Main`); parse `.itemSummary` (HTML rows or `table.itemSummary`), instructions, `Additional resources for assignment`, `#attachmentspanel`/`Submitted Attachments`, optional `Assignment.view_submission_text`, and `#addSubmissionForm` hidden fields and `sakai_csrf_token`.
- Submission (Sakai dispatch): first **Submit** saves a draft via multipart POST with `option=save` after uploading pending files (`sakai_action=doAttachUpload`, file part `upload`, hidden fields) and applying any staged saved-attachment removals; once armed, tapping **Final Submit** opens an in-app confirmation dialog, then accepting renders the Sakai confirmation page (`option=confirm`, `.sak-banner-warn`) and POSTs the confirmation form with `option=post`. `sakai_action=doAttachUpload` uploads without final submission.
- Attachment removal: saved draft attachments expose Sakai's Remove control (`ASN.doStudentViewSubmissionAction('addSubmissionForm', 'removeAttachment', '<id>', ...)`); the app extracts the attachment id from the row. Tapping Remove hides that row in the current editing session like the portal's Remove link and disarms final confirmation. The next **Submit** uploads pending files, POSTs the current form with `option=removeAttachment` and `currentAttachment=<id>` for each hidden attachment (which only updates Sakai's tool session), then POSTs `option=save` with the current draft text to persist the removal, and refreshes the detail. Because Sakai rejects saving an attachment-only draft with zero attachments (`youmust1` / "You must attach at least one document before submission"), saving with no replacement or remaining attachment is rejected with a clear in-app message. Pending files chosen before the draft is saved can also be removed locally with the X button.
- Error banners `.sak-banner-error` / `.alertMessage` are surfaced; known placeholder/modal banners are ignored.
- Files opened from Resources/Assignments are saved by `SiteDownloadStore` under `Internal storage/Download/AUMS/<course code>/` via MediaStore on Android 10+ (or app external storage on Android 8/9), or under a persisted SAF tree folder chosen in Settings with `<course code>/` appended. The app checks that folder for the same filename before any portal download and opens the existing file instead. Picked-attachment previews remain temporary files under app cache `sites_files/` shared via `FileProvider`.

### 6.5 Dependencies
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

## 10. Acceptance Criteria for v0.2

- User can log in with valid AUMS credentials and see their name/roll number.
- Wrong credentials show a clear error.
- Auto-login works after app restart until user logs out.
- Attendance for available semesters matches portal values.
- Marks for available semesters matches portal values.
- Grades view matches portal values or shows the empty state when results are not published.
- Cached attendance/marks appear quickly after reopening the app without network.
- Turning off network shows cached data with an offline/error hint.
- Logout clears credentials, cookies, and cached data.
- Sites shows course sites grouped by term and hides Home/OTHER.
- Resources lists and opens downloadable course files, saving them in AUMS/<course code>/ (or the Settings-chosen folder) and reopening existing downloads without another fetch.
- Assignments list, detail, draft save, two-step Submit confirmation, and upload flow work through the portal endpoints.
- Sites cache is account-scoped and cleared on logout/clear cache; saved AUMS downloads remain as user files in shared storage.
- Signed release APK installs and runs on a normal Android phone.

## 11. Future Roadmap (not v0.2)

- Later: Timetable, fee details
- Later: Notifications when attendance drops or new lab sheet appears
- Later: iOS (if needed) / Kotlin Multiplatform shared core
- Later: Optional opt-in sync backend without storing passwords (design carefully)
