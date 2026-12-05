# ClassTrack iPhone app

Open [ClassTrack.xcodeproj](ClassTrack.xcodeproj) in **Xcode 16+ on macOS**. Select the shared `ClassTrack` scheme and an iPhone running iOS 17 or later. The app targets iPhone only and supports portrait only. No package installation is needed: SwiftUI, Charts, Security, LocalAuthentication and Foundation are Apple SDK frameworks.

## API configuration

[Debug.xcconfig](Config/Debug.xcconfig) defaults to `http://127.0.0.1:8080/api/v1`. The `/$()/` syntax prevents xcconfig from treating `//` as a comment. For a backend on a Windows PC or another machine, set its LAN address/hostname:

```xcconfig
API_BASE_URL = http:/$()/192.168.1.20:8080/api/v1
```

The iPhone and server must be on the same network, with the server firewall allowing TCP 8080 on the private network. Localhost on an iPhone refers to the phone, not the computer. Localhost on a simulator refers to its Mac, not a Windows backend.

Debug Info.plist contains a local-network permission description, `NSAllowsLocalNetworking` and a narrowly scoped `localhost` HTTP exception. Depending on the iOS version, numeric LAN IPs may need HTTPS or a `.local` hostname for ATS. Prefer HTTPS or the server's Bonjour `.local` name; if a named development host requires an exception, add that exact hostname to **Info-Debug.plist only**. Never add a global `NSAllowsArbitraryLoads` exception. Validate on the target device.

[Release.xcconfig](Config/Release.xcconfig) requires a real HTTPS API domain; replace `api.example.com` before distribution. Release Info.plist contains no development ATS exceptions. The client rejects a non-HTTPS release URL.

For physical devices, select your development team in Signing & Capabilities and use your own unique bundle identifier. Automatic signing is enabled but no team is hardcoded.

## Architecture

`View â†’ @MainActor ObservableObject ViewModel â†’ service protocol â†’ APIClient â†’ Spring Boot`.

Each feature has Views, ViewModels and Models folders. Global wire models use Int64 identifiers, ISO `yyyy-MM-dd` calendar dates, and the backend enum strings. Server Instant timestamps are retained as ISO strings, including fractional seconds. API envelopes, HTTP errors, cancellation, timeouts, 401 expiry and empty 204 responses are handled centrally. All persistent classroom data comes from the backend. Only appearance and the biometric preference live in UserDefaults.

The shared authentication object controls the root route. Mutations post a `recordsChanged` notification, which reloads dashboard/roster/detail views. The roster supports debounced search, combined filters, pagination and retry. Attendance edits remain local until Save. Up to 500 changed marks are saved atomically. Existing marks cannot be cleared to Unmarked; they can be changed to Present, Absent or Late.

## Biometrics

Manual login stores a JWT in Keychain with device-only accessibility. Enabling biometrics first evaluates LocalAuthentication and replaces the item with `biometryCurrentSet` access control and `WhenPasscodeSetThisDeviceOnly`. No unprotected token copy remains in Keychain. On unlock, an authenticated LAContext retrieves the item and `/auth/me` validates the session. Backgrounding clears the in-memory token and locks the UI when biometrics are enabled. Expired tokens require manual login. Changed enrollment invalidates the protected item; use manual login and enable biometrics again. Cancellation does not bypass the lock. Biometric templates never leave the device.

## Tests

Use **Product â†’ Test** or:

```sh
xcodebuild -project ClassTrack.xcodeproj -scheme ClassTrack \
  -destination 'platform=iOS Simulator,name=iPhone 16' test
```

Choose a simulator name actually installed on your Mac (`xcrun simctl list devices available`). Unit tests cover validation, Codable contracts, Int64 IDs, attendance calculations, combined filter queries, ViewModel loading/error recovery, unauthorized handling and 204 responses. UI tests verify the login/registration navigation and protected-tab boundary. The DEBUG-only `-ui-testing` argument skips restoring an existing session without changing production behavior.

Manual acceptance: register; add/edit/search/filter/archive students; mark a past date; change a previous mark; inspect charts/history; create/edit/delete each note category; enable biometrics; background/foreground; cancel authentication; simulate changed enrollment; expire the JWT; switch light/dark mode and large text sizes; disconnect the network and retry.

For the simulator and backend verification record, see [Testing](../Documentation/Testing.md).

## Attendance history corrections

Open a student's attendance history and tap a status badge to choose a corrected status. Confirm the change to send PATCH /attendance/{id}; the student and date remain unchanged. Failed saves keep the previously saved status and show the server error. Successful saves notify the dashboard and student summary to refresh. Invalid login credentials display the server message without invoking the session-expiration flow.

Two additional XCTest cases cover history-edit success/failure and invalid-credential error handling. These tests run in the ClassTrackTests target.


## Password recovery

From sign-in, choose **Forgot Password?**. The app displays the generic send acknowledgement and a masked address, accepts six digits by keyboard, paste or one-time-code AutoFill, and enables resend after 60 seconds. On verification, the reset screen checks password strength and confirmation. The eye controls on login, registration and reset manage each field independently. A successful change returns to sign-in and displays confirmation.

The app keeps the short-lived reset token only in the flow ViewModel. Back navigation clears sensitive inputs. API failures allow retry and server-side limits also apply after the app restarts. The backend owns mail delivery. [SMTP setup](../Backend/README.md#password-recovery-and-smtp)


## ClassTrack 2.0 screens

The main tabs are Dashboard, Classrooms, Students, Attendance and More. More links to participation, feedback, leave, reports, analytics, profile and scoring preferences. Student selection opens Student 360 with a shared date range, backend scores, charts, paginated histories, private photo, feedback, leave and exports. The existing daily attendance and notes flows remain accessible for older records.

Create a classroom and subject, add or assign students, then open Attendance. Choose classroom, subject, date and period and tap **Load session**. Only explicitly changed marks are saved. Bulk changes are limited to 500 marks in one atomic request; failed saves retain unsaved UI state. Transfers retain original attendance and membership intervals.

Participation and leave detail screens accept PhotosPicker, camera and Files selections, show file metadata and progress, and retain failed selections for retry. Quick Look previews downloaded originals, and ShareLink saves/shares them. Private previews are stored with complete file protection in temporary directories and cleaned up when their screen closes. The picker uses the default 20 MB client limit; if the server limit is increased, the client limit must also be adjusted. Server-side validation is authoritative.

Scoring preferences configure the attendance minimum, maximum marks, approved-leave treatment, weights and semester dates. Profile supports teacher name changes; email remains the verified sign-in identifier. Password changes invalidate existing sessions. The existing Keychain, biometric lock, appearance and recovery behavior is preserved.

New sources are explicitly registered in the existing Xcode project. The API remains configurable through Debug/Release xcconfig files. Both Info.plists include `NSCameraUsageDescription`. No extra third-party iOS package is required.

### Current verification

The 2.0 changes were implemented on Windows. New Swift syntax and Xcode source registrations were checked; native iOS compilation, XCTest and device/camera/Quick Look interactions have **not** been executed for this revision. Use the macOS GitHub Actions job or the `xcodebuild` command above before distributing. The old simulator verification record is not evidence that these new screens passed.

Added XCTest coverage checks date/scope queries, scored and unscored participation decoding, attachment metadata, numeric chart group IDs, pagination recovery, unmarked session state, authenticated file expiry, leave decisions and report queries. System picker and camera interactions require simulator/device acceptance checks listed in [Testing](../Documentation/Testing.md).
