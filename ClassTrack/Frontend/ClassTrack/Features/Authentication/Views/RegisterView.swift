
import SwiftUI

struct RegisterView: View {

    @EnvironmentObject private var auth: AuthViewModel

    @State private var name = ""
    @State private var email = ""
    @State private var password = ""
    @State private var confirmation = ""

    var body: some View {

        Form {

            // MARK: - Teacher Profile

            Section("Teacher profile") {

                TextField("Full name", text: $name)
                    .textContentType(.name)

                TextField("Email", text: $email)
                    .textContentType(.emailAddress)
                    .keyboardType(.emailAddress)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
            }

            // MARK: - Password

            Section("Secure your account") {

                PasswordInputField(title: "Password", text: $password, identifier: "register.password")
                PasswordInputField(title: "Confirm password", text: $confirmation,
                                   validation: !confirmation.isEmpty && confirmation != password ? "Passwords must match." : nil,
                                   identifier: "register.confirm")
                Text(Validators.passwordHint)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }

            // MARK: - Error Handling

            if let error = auth.error {

                ErrorView(message: error)
            }

            // MARK: - Registration Button

            PrimaryButton(
                title: "Create account",
                loading: auth.isLoading
            ) {

                Task {

                    await auth.authenticate(
                        name: name,
                        email: email,
                        password: password,
                        confirmation: confirmation,
                        register: true
                    )
                }
            }
        }
        .navigationTitle("Join ClassTrack")
    }
}
