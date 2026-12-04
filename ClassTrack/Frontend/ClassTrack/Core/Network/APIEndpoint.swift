import Foundation
enum APIEndpoint {
 static let forgotPassword = "auth/forgot-password", resendOTP = "auth/resend-otp"
 static let verifyOTP = "auth/verify-otp", resetPassword = "auth/reset-password"
 static let publicAuth = Set([login, register, forgotPassword, resendOTP, verifyOTP, resetPassword])
 static let login = "auth/login", register = "auth/register", me = "auth/me", students = "students", attendance = "attendance", dashboard = "dashboard"
}
