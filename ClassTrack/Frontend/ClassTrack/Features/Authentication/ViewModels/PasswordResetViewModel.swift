import Foundation
import Combine

@MainActor final class PasswordResetViewModel: ObservableObject {
    enum Step: Hashable { case email, verify, reset }
    static let sentMessage = "If an account exists with this email address, a verification code has been sent."
    @Published var path: [Step] = [] {
        didSet {
            guard path != oldValue else { return }
            operation = UUID()
            loading = false
            error = nil
            password = ""
            confirmation = ""
            if path.last != .reset { token = nil }
            digits = Array(repeating: "", count: 6)
            if path.isEmpty { email = ""; resendAfter = .distantPast }
        }
    }
    @Published var email = ""
    @Published var digits = Array(repeating: "", count: 6)
    @Published var password = ""
    @Published var confirmation = ""
    @Published var completed = false
    @Published private(set) var loading = false
    @Published var error: String?
    @Published private(set) var resendAfter = Date.distantPast
    private var token: String?
    private var operation = UUID()
    private let service: any PasswordResetServiceProtocol

    init(service: (any PasswordResetServiceProtocol)? = nil) { self.service = service ?? AuthService() }

    var address: String { email.trimmingCharacters(in: .whitespacesAndNewlines) }
    var maskedEmail: String {
        let parts = address.split(separator: "@", maxSplits: 1)
        guard parts.count == 2 else { return "" }
        return "\(parts[0].prefix(1))•••@\(parts[1])"
    }
    var validCode: Bool { digits.count == 6 && digits.allSatisfy { $0.utf8.count == 1 && ("0"..."9").contains($0) } }
    var validPassword: Bool { Validators.password(password) && password == confirmation }

    // Accept a one-time-code AutoFill or paste into any box, including leading zeroes.
    func enter(_ input: String, at index: Int) -> Int {
        guard digits.indices.contains(index) else { return 0 }
        if input.isEmpty { digits[index] = ""; return max(0, index - 1) }
        let numbers = input.filter { $0.isASCII && $0.isNumber }
        guard !numbers.isEmpty else { return index }
        let start = numbers.count >= 6 ? 0 : index
        let insertion = numbers.prefix(6)
        for (offset, digit) in insertion.prefix(6 - start).enumerated() { digits[start + offset] = String(digit) }
        return min(5, start + insertion.count)
    }

    func send(resend: Bool = false) async {
        guard Validators.email(address) else { error = "Enter a valid email address."; return }
        if resend && Date() < resendAfter { return }
        let address = self.address
        await perform {
            try await self.service.requestCode(email: address, resend: resend)
        } success: {
            self.email = address
            self.digits = Array(repeating: "", count: 6)
            self.resendAfter = Date().addingTimeInterval(60)
            if !resend { self.path.append(.verify) }
        }
    }

    func verify() async {
        guard validCode else { error = "Enter all six digits."; return }
        let address = self.address, code = digits.joined()
        await perform {
            try await self.service.verifyCode(email: address, otp: code)
        } success: { token in
            self.token = token
            self.path.append(.reset)
        }
    }

    func reset() async {
        guard validPassword, let token else { error = "Enter matching passwords that meet every requirement."; return }
        let request = ResetPasswordRequest(resetToken: token, newPassword: password, confirmPassword: confirmation)
        await perform {
            try await self.service.resetPassword(request)
        } success: {
            self.path = []
            self.completed = true
        }
    }

    private func perform<T>(_ work: () async throws -> T, success: (T) -> Void) async {
        guard !loading else { return }
        let current = UUID()
        operation = current
        loading = true
        error = nil
        defer { if operation == current { loading = false } }
        do {
            let result = try await work()
            if operation == current { success(result) }
        } catch is CancellationError {
        } catch {
            if operation == current { self.error = error.localizedDescription }
        }
    }
}
