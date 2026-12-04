
import SwiftUI

struct LoginView: View {

    @EnvironmentObject private var auth: AuthViewModel

    @State private var email = ""
    @State private var password = ""
    @EnvironmentObject private var recovery: PasswordResetViewModel

    var body: some View {

        ScrollView {

            VStack(alignment: .leading, spacing: 24) {

                // MARK: - Logo

                Image(systemName: "graduationcap.fill")
                    .font(.system(size: 52))
                    .foregroundStyle(AppColors.primary)
                    .padding(.top, 40)

                Text("ClassTrack")
                    .font(AppTypography.title)

                Text("Every student. Every day.")
                    .font(.title3)
                    .foregroundStyle(.secondary)

                // MARK: - Login Fields

                VStack(spacing: 16) {

                    TextField("Email", text: $email)
                        .textContentType(.username)
                        .keyboardType(.emailAddress)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .accessibilityIdentifier("login.email")

                    PasswordInputField(title: "Password", text: $password, contentType: .password, identifier: "login.password")
                    NavigationLink("Forgot Password?", value: PasswordResetViewModel.Step.email)
                        .frame(maxWidth: .infinity, alignment: .trailing)
                }
                .textFieldStyle(.roundedBorder)

                // MARK: - Error Message

                if let error = auth.error {

                    ErrorView(message: error)
                }

                // MARK: - Login Button

                PrimaryButton(
                    title: "Sign in",
                    loading: auth.isLoading
                ) {

                    Task {

                        await auth.authenticate(
                            email: email.trimmingCharacters(
                                in: .whitespaces
                            ),
                            password: password
                        )
                    }
                }
                .accessibilityIdentifier("login.submit")

                // MARK: - Biometric Authentication

                if auth.biometricEnabled &&
                    auth.biometricsAvailable {

                    Button("Unlock with Face ID / Touch ID") {

                        Task {
                            await auth.unlock()
                        }
                    }
                }

                // MARK: - Registration

                NavigationLink("Create a teacher account") {

                    RegisterView()
                }

                // MARK: - Privacy Message

                Text("Your classroom records stay private to your account.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
            .padding(28)
        }
        .scrollDismissesKeyboard(.interactively)
        .onChange(of: recovery.completed) { _, completed in
            if completed { password = ""; auth.error = nil }
        }
        .background(AppColors.background)
        .navigationTitle("")
    }
}
