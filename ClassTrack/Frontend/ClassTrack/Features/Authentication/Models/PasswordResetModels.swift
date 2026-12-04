import Foundation

struct RecoveryEmailRequest: Encodable { let email: String }
struct VerifyOTPRequest: Encodable { let email, otp: String }
struct VerifiedOTP: Decodable { let resetToken: String }
struct ResetPasswordRequest: Encodable { let resetToken, newPassword, confirmPassword: String }
