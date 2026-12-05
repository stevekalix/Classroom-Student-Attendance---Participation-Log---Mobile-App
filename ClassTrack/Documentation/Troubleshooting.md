# Troubleshooting

- **JWT_SECRET unresolved / weak key:** set a random environment value of at least 32 UTF-8 bytes before starting. Do not paste it into source or logs.
- **Access denied / unknown database:** check DB_URL, DB_USERNAME and DB_PASSWORD. With `dev`, start local MySQL and create `classtrack_db`; the default user is root but a password must be supplied. With `cloud`/`prod`, local MySQL is unnecessary: use the [Aiven JDBC URL and diagnostic](../Backend/AIVEN.md), and check service status and IP allowlisting.
- **Port 8080 already used:** set PORT and update the iOS API base URL together.
- **Java version mismatch:** set JAVA_HOME to JDK 21 and verify `mvnw -version`.
- **Maven memory error:** set `MAVEN_OPTS=-Xmx256m -XX:ActiveProcessorCount=2`; test with `-DargLine="-Xmx256m -XX:ActiveProcessorCount=2"`. The verification machine initially ran out of native memory with default JVM sizing.
- **Maven cannot access cache:** check writable home/cache configuration. Initial dependencies require network access to Maven Central.
- **Tests cannot find Docker:** start Docker, or configure a freshly created isolated MySQL `classtrack_test_*` database as described in Testing.md. Never point tests at `classtrack_db`.
- **401 on Swagger:** documentation is authenticated, including its assets. Attach a bearer header to every request or use Postman.
- **401 in app:** the token expired or the signing key changed. Sign in again. JWT defaults to one hour; biometrics cannot extend its lifetime.
- **iPhone cannot reach API:** localhost is the phone. Use the backend's reachable LAN host, allow local network permission, use the same network, and check Windows firewall. ATS may require HTTPS or a named `.local` host depending on OS version; exceptions belong only in Debug plist.
- **Biometrics unavailable:** configure a passcode and biometric enrollment; Simulator requires enrollment through Features. A changed biometric enrollment invalidates the Keychain item; use manual login, then re-enable biometrics.
- **Roll ID conflict after deletion:** archival keeps the record and reserves the roll ID. View inactive students using filters.
- **Unmarked count seems high:** attendance is stored per day. Changing the date does not carry forward yesterday's marks. A new empty date starts unmarked.
- **Xcode signing error:** select your development team and unique bundle ID, or run an iPhone simulator.
- **Xcode project on Windows:** Windows cannot compile SwiftUI or use iOS SDKs. Copy the whole Frontend directory to a Mac and run its shared scheme.
- **Release build exits with URL assertion:** configure a real HTTPS API URL in Release.xcconfig.


## Password recovery

- A 503 on a code request means that SMTP credentials or the authorized sender are missing. Set the mail variables in the backend process or Compose configuration and restart it.
- For a generic acknowledgement without email, check the registered address, spam folder, relay permissions, STARTTLS support, port 587 and server warnings. With Gmail, check the app password and sender identity. Acknowledgement occurs before SMTP delivery.
- A resent code invalidates the previous challenge, including any unused reset token. Enter the most recently issued code within five minutes. After five rejected guesses, request a fresh code when the cooldown ends.
- A 401 on another device after reset means its session was revoked. Sign in with the new password and re-enable biometric unlock if desired.


## ClassTrack 2.0

- **Production refuses local storage:** configure `STORAGE_PROVIDER=s3`, bucket, signing region and credentials. AppSail container files are not the production attachment store.
- **AppSail does not listen:** `X_ZOHO_CATALYST_LISTEN_PORT` takes precedence over `PORT`; do not override the platform-assigned port. Check Java 21 runtime, startup command, external DB access and required environment variables.
- **MySQL TLS fails:** Aiven defaults to `DB_SSL_MODE=REQUIRED`. For `VERIFY_IDENTITY`, use the certificate's DNS name and a truststore containing the issuer CA. Set the mode through `DB_SSL_MODE`; datasource properties override URL options. Cloud/prod reject modes that permit plaintext.
- **Legacy daily and new session results differ:** `GET /attendance?date=...` and `/dashboard` retain legacy semantics. The new date-range endpoints include actual sessions and preserved daily marks. A legacy mark has no subject, so a subject filter excludes it.
- **No Data / Incomplete:** unmarked sessions never count as absent. No usable marked attendance produces NO_DATA; no scored activities produces NO_DATA; missing either score produces INCOMPLETE overall performance.
- **Approved leave did not alter the old mark:** this is intentional. The raw history stays unchanged; the chosen leave policy changes only calculation credit/denominator. Review `calculationSessions` and `leavePolicy` in the response.
- **Student is absent from a session roster:** check membership start/end dates and the selected classroom/date. Membership ends are exclusive. Archive/restore opens/closes intervals rather than rewriting old ones.
- **Cannot restore student:** roll numbers remain reserved. Restore the archived classroom first if the student still references it. Use the classroom archive filter to find it.
- **Upload rejected:** check filename, allowed extension, matching MIME/signature,20MB limit and10-file count. Renaming an executable to PDF does not make it valid. OOXML archives containing macros or dangerous entries are rejected. Both mark values must be supplied together when saving an activity.
- **Failed upload left an object:** the journal cleanup retries unreferenced objects after one hour. Do not manually delete bucket objects that still have metadata references. File-deletion retries do not expose public URLs.
- **Files disappeared in local Docker:** retain the `attachment-data` volume. Retain `mysql-data` as well. Production requires external persistent object storage.
- **PDF shows question marks:** set `REPORT_FONT_PATH` to a Unicode TrueType font covering the students' languages, readable by the runtime user. The built-in PDF font has limited glyph coverage.
- **Camera crashes or is unavailable:** both generated Info.plists must contain `NSCameraUsageDescription`; inspect the target's selected plist and grant access in iOS Settings. Camera capture is hidden on unsupported simulators.
- **New Swift screens do not compile on a Mac:** run the iOS CI job / Xcode and retain its diagnostics. Only syntax checks were available during Windows implementation; no native-build success is claimed.
- **Test database rejected:** `TEST_DB_URL` must target a `classtrack_test_*` schema. Never weaken this guard to point at real classroom records. The migration test additionally needs permission for a temporary migration schema.
