import SwiftUI

struct ResetPasswordView: View {
    @ObservedObject var model: PasswordResetViewModel

    var body: some View {
        Form {
            Section("Choose a new password") {
                PasswordInputField(title: "New password", text: $model.password, identifier: "reset.password")
                PasswordInputField(title: "Confirm new password", text: $model.confirmation,
                                   validation: !model.confirmation.isEmpty && model.confirmation != model.password ? "Passwords must match." : nil,
                                   identifier: "reset.confirm")
            }
            Section("Password strength") {
                let checks = Validators.passwordChecks(model.password)
                ProgressView(value: Double(checks.filter(\.met).count), total: Double(checks.count))
                    .accessibilityLabel("Password requirements met")
                ForEach(checks, id: \.label) { check in
                    Label(check.label, systemImage: check.met ? "checkmark.circle.fill" : "circle")
                        .foregroundStyle(check.met ? Color.primary : Color.secondary)
                        .accessibilityLabel("\(check.label), \(check.met ? "met" : "required")")
                }
            }
            PrimaryButton(title: "Reset Password", loading: model.loading) {
                Task { await model.reset() }
            }.disabled(!model.validPassword)
        }
        .scrollDismissesKeyboard(.interactively)
        .navigationTitle("Reset password")
    }
}
