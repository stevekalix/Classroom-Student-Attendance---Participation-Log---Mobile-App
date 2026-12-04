import SwiftUI
struct RootView: View {
 @EnvironmentObject private var auth: AuthViewModel
 @Environment(\.scenePhase) private var phase
 var body: some View {
 Group {
 if auth.isLocked { BiometricLockView() }
 else if auth.teacher != nil { MainTabView() }
 else if auth.isRestoring { LoadingView() }
 else { AuthenticationNavigation() }
 }.task { await auth.restore() }.onChange(of: phase) { _, next in if next == .background { auth.lock() } }
 }
}

private struct AuthenticationNavigation: View {
    @StateObject private var recovery = PasswordResetViewModel()
    var body: some View {
        NavigationStack(path: $recovery.path) {
            LoginView()
                .navigationDestination(for: PasswordResetViewModel.Step.self) { step in
                    switch step {
                    case .email: ForgotPasswordView(model: recovery)
                    case .verify: OTPVerificationView(model: recovery)
                    case .reset: ResetPasswordView(model: recovery)
                    }
                }
        }
        .environmentObject(recovery)
        .alert("Password reset successfully.", isPresented: $recovery.completed) { Button("OK") {} }
        .alert("Password recovery", isPresented: Binding(get: { recovery.error != nil }, set: { if !$0 { recovery.error = nil } })) {
            Button("OK") { recovery.error = nil }
        } message: { Text(recovery.error ?? "") }
    }
}
