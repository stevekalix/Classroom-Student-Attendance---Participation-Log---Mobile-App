import SwiftUI

struct ForgotPasswordView: View {
    @ObservedObject var model: PasswordResetViewModel
    @FocusState private var editing: Bool

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                Image(systemName: "lock.rotation").font(.largeTitle).foregroundStyle(AppColors.primary)
                Text("Forgot Password?").font(AppTypography.title)
                Text("Enter your registered email address. We’ll email you a six-digit code to reset your password.")
                    .foregroundStyle(.secondary)
                TextField("Registered email address", text: $model.email)
                    .keyboardType(.emailAddress).textContentType(.emailAddress)
                    .textInputAutocapitalization(.never).autocorrectionDisabled().textFieldStyle(.roundedBorder)
                    .focused($editing).submitLabel(.done).onSubmit { editing = false }
                    .accessibilityIdentifier("recovery.email")
                if !model.email.isEmpty && !Validators.email(model.address) {
                    Text("Enter a valid email address.").font(.footnote).foregroundStyle(.red)
                }
                PrimaryButton(title: "Send Verification Code", loading: model.loading) {
                    editing = false
                    Task { await model.send() }
                }.disabled(!Validators.email(model.address))
            }.padding(28)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(AppColors.background)
        .navigationBarTitleDisplayMode(.inline)
    }
}
