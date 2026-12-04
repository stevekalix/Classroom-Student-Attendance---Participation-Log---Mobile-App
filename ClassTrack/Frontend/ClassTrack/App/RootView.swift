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
    @State private var notice: Notice?
    private struct Notice: Identifiable {
        let id = UUID()
        let title: String
        let message: String?
    }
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
        .onChange(of: recovery.completed) { _, completed in
            if completed { notice = Notice(title: "Password reset successfully.", message: nil) }
        }
        .onChange(of: recovery.error) { _, error in
            if let error { notice = Notice(title: "Password recovery", message: error) }
        }
        .alert(item: $notice) { notice in
            Alert(title: Text(notice.title), message: notice.message.map { Text($0) },
                  dismissButton: .default(Text("OK")) {
                      recovery.completed = false
                      recovery.error = nil
                  })
        }
    }
}
