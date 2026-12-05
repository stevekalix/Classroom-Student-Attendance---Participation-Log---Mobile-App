import XCTest
final class ClassTrackUITests: XCTestCase {
 private func liveApp() throws -> XCUIApplication {
  let env = ProcessInfo.processInfo.environment
  guard let email = env["CLASSTRACK_UI_EMAIL"], let password = env["CLASSTRACK_UI_PASSWORD"] else { throw XCTSkip("Provide an isolated live backend account through CLASSTRACK_UI_EMAIL and CLASSTRACK_UI_PASSWORD.") }
  let app = XCUIApplication(); app.launchArguments = ["-ui-testing"]; app.launch()
  let field = app.textFields["login.email"]; XCTAssertTrue(field.waitForExistence(timeout: 10)); field.tap(); field.typeText(email)
  let secret = app.secureTextFields["login.password"]; secret.tap(); secret.typeText(password); app.buttons["login.submit"].tap()
  XCTAssertTrue(app.tabBars.buttons["Classrooms"].waitForExistence(timeout: 15))
  return app
 }

 func testStudent360DateRangeAndNewNavigationAgainstLiveBackend() throws {
  let env = ProcessInfo.processInfo.environment
  guard let name = env["CLASSTRACK_UI_STUDENT_NAME"], let roll = env["CLASSTRACK_UI_STUDENT_ROLL"] else { throw XCTSkip("Provide a disposable student's name and roll number for the Student 360 UI acceptance test.") }
  let app = try liveApp()
  app.tabBars.buttons["Classrooms"].tap(); XCTAssertTrue(app.navigationBars["Classrooms"].exists)
  app.tabBars.buttons["Students"].tap(); let search = app.searchFields.firstMatch; search.tap(); search.typeText(roll)
  let student = app.staticTexts[name].firstMatch; XCTAssertTrue(student.waitForExistence(timeout: 10)); student.tap()
  XCTAssertTrue(app.staticTexts["Personal information"].waitForExistence(timeout: 10))
  app.swipeUp(); XCTAssertTrue(app.datePickers.firstMatch.waitForExistence(timeout: 5))
  app.tabBars.buttons["Attendance"].tap(); XCTAssertTrue(app.buttons["Load session"].waitForExistence(timeout: 5))
  app.tabBars.buttons["More"].tap(); app.buttons["Participation logs"].tap()
  app.buttons["Add"].tap(); XCTAssertTrue(app.navigationBars["Add record"].waitForExistence(timeout: 5))
  XCTAssertFalse(app.buttons["Save record"].isEnabled)
  app.buttons["Cancel"].tap()
 }

 func testDocumentPickerPreviewLeaveAndReportAgainstLiveBackend() throws {
  let env = ProcessInfo.processInfo.environment
  guard let activity = env["CLASSTRACK_UI_PARTICIPATION_TITLE"], let attachment = env["CLASSTRACK_UI_ATTACHMENT_NAME"], let leave = env["CLASSTRACK_UI_LEAVE_REASON"] else { throw XCTSkip("Provide a disposable activity with an attachment and a pending leave request in the current month.") }
  let app = try liveApp(); app.tabBars.buttons["More"].tap(); app.buttons["Participation logs"].tap()
  let activityRow = app.staticTexts[activity].firstMatch; XCTAssertTrue(activityRow.waitForExistence(timeout: 10)); activityRow.tap()
  let files = app.buttons["Choose documents"]; if !files.isHittable { app.swipeUp() }; files.tap()
  let cancel = app.buttons["Cancel"].firstMatch; XCTAssertTrue(cancel.waitForExistence(timeout: 5)); cancel.tap()
  let file = app.buttons.containing(.staticText, identifier: attachment).firstMatch
  XCTAssertTrue(file.waitForExistence(timeout: 5)); file.tap()
  let done = app.buttons["Done"].firstMatch; XCTAssertTrue(done.waitForExistence(timeout: 15)); done.tap()
  app.navigationBars.buttons.firstMatch.tap(); app.navigationBars.buttons.firstMatch.tap()
  app.buttons["Leave management"].tap(); let leaveRow = app.staticTexts[leave].firstMatch; XCTAssertTrue(leaveRow.waitForExistence(timeout: 10)); leaveRow.tap()
  app.buttons["Approve leave"].tap(); XCTAssertTrue(app.staticTexts["APPROVED"].waitForExistence(timeout: 10))
  app.navigationBars.buttons.firstMatch.tap(); app.navigationBars.buttons.firstMatch.tap()
  app.buttons["Reports"].tap(); let generate = app.buttons["Generate report"]; if !generate.isHittable { app.swipeUp() }; generate.tap()
  XCTAssertTrue(app.buttons["Done"].firstMatch.waitForExistence(timeout: 20)); app.buttons["Done"].firstMatch.tap()
  XCTAssertTrue(app.buttons["Save or share report"].exists)
 }
 func testAuthenticationNavigation() {
 let app = XCUIApplication(); app.launchArguments = ["-ui-testing"]; app.launch()
 let email = app.textFields["login.email"]
 XCTAssertTrue(email.waitForExistence(timeout: 10))
 XCTAssertFalse(app.tabBars.firstMatch.exists)
 app.buttons["Create a teacher account"].tap()
 XCTAssertTrue(app.navigationBars["Join ClassTrack"].waitForExistence(timeout: 5))
 app.navigationBars.buttons.element(boundBy: 0).tap()
 XCTAssertTrue(email.waitForExistence(timeout: 5))
 app.buttons["login.submit"].tap()
 XCTAssertTrue(app.staticTexts["Enter a valid email address and password."].waitForExistence(timeout: 5))
 }
}

extension ClassTrackUITests {
    func testForgotPasswordNavigationAndInlineValidation() {
        let app = XCUIApplication()
        app.launchArguments = ["-ui-testing"]
        app.launch()
        app.buttons["Forgot Password?"].tap()
        let email = app.textFields["recovery.email"]
        XCTAssertTrue(email.waitForExistence(timeout: 5))
        let send = app.buttons["Send Verification Code"]
        XCTAssertFalse(send.isEnabled)
        email.tap()
        email.typeText("teacher")
        XCTAssertTrue(app.staticTexts["Enter a valid email address."].exists)
        email.typeText("@example.test")
        XCTAssertTrue(send.isEnabled)
        app.navigationBars.buttons.firstMatch.tap()
        XCTAssertTrue(app.buttons["login.submit"].waitForExistence(timeout: 5))
    }

    func testVisibilityPreservesEntryAndConfirmationIsIndependent() {
        let app = XCUIApplication()
        app.launchArguments = ["-ui-testing"]
        app.launch()
        let field = app.secureTextFields["login.password"]
        field.tap()
        field.typeText("Visible123!")
        app.buttons["login.password.visibility"].tap()
        XCTAssertEqual(app.textFields["login.password"].value as? String, "Visible123!")
        app.buttons["login.password.visibility"].tap()
        XCTAssertTrue(field.exists)
        app.buttons["Create a teacher account"].tap()
        app.buttons["register.password.visibility"].tap()
        XCTAssertTrue(app.textFields["register.password"].exists)
        XCTAssertTrue(app.secureTextFields["register.confirm"].exists)
        app.buttons["register.confirm.visibility"].tap()
        XCTAssertTrue(app.textFields["register.confirm"].exists)
        app.buttons["register.password.visibility"].tap()
        XCTAssertTrue(app.secureTextFields["register.password"].exists)
        XCTAssertTrue(app.textFields["register.confirm"].exists)
    }
}

extension ClassTrackUITests {
    // Run with an isolated backend and a local SMTP capture. No test routes or credentials in the app.
    func testRecoveryThroughLocalMailbox() throws {
        let env = ProcessInfo.processInfo.environment
        guard let address = env["CLASSTRACK_UI_RECOVERY_EMAIL"], let capture = env["CLASSTRACK_UI_MAIL_FILE"] else {
            throw XCTSkip("Set the disposable teacher address and local SMTP capture path to run the full recovery flow.")
        }
        let app = XCUIApplication()
        app.launchArguments = ["-ui-testing"]
        app.launch()
        app.buttons["Forgot Password?"].tap()
        let email = app.textFields["recovery.email"]
        email.tap()
        email.typeText(address)
        app.buttons["Send Verification Code"].tap()
        XCTAssertTrue(app.navigationBars["Verify email"].waitForExistence(timeout: 10))
        XCTAssertFalse(app.buttons["Verify Code"].isEnabled)

        let pattern = try NSRegularExpression(pattern: #"verification code is ([0-9]{6})"#)
        var code: String?
        let arrived = NSPredicate { _, _ in
            guard let body = try? String(contentsOfFile: capture, encoding: .utf8),
                  body.contains(address),
                  let match = pattern.firstMatch(in: body, range: NSRange(body.startIndex..., in: body)),
                  let range = Range(match.range(at: 1), in: body) else { return false }
            code = String(body[range])
            return true
        }
        let delivery = XCTNSPredicateExpectation(predicate: arrived, object: nil)
        XCTAssertEqual(XCTWaiter.wait(for: [delivery], timeout: 12), .completed)
        let first = app.textFields["Code digit 1 of 6"]
        first.tap()
        app.typeText(try XCTUnwrap(code))
        app.buttons["Verify Code"].tap()
        XCTAssertTrue(app.navigationBars["Reset password"].waitForExistence(timeout: 8))
        let password = "Aa9!" + UUID().uuidString.prefix(8)
        let field = app.secureTextFields["reset.password"]
        field.tap()
        field.typeText(password)
        let confirm = app.secureTextFields["reset.confirm"]
        confirm.tap()
        confirm.typeText(password)
        app.buttons["Reset Password"].tap()
        XCTAssertTrue(app.alerts["Password reset successfully."].waitForExistence(timeout: 10))
        app.alerts.buttons["OK"].tap()
        XCTAssertTrue(app.buttons["login.submit"].waitForExistence(timeout: 5))
    }
}
