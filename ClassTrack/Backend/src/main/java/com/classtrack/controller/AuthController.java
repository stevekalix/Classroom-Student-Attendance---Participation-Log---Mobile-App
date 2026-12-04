package com.classtrack.controller;
import com.classtrack.service.AuthService;
import com.classtrack.dto.request.*;
import com.classtrack.dto.response.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
@RestController @RequestMapping("/api/v1/auth") @RequiredArgsConstructor
public class AuthController {
 private final AuthService auth;
 private final com.classtrack.service.PasswordResetService recovery;
 @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED) public ApiResponse<AuthResponse> register(@Valid @RequestBody RegisterRequest r) { return ApiResponse.ok(auth.register(r)); }
 @PostMapping("/login") public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest r) { return ApiResponse.ok(auth.login(r)); }
 @GetMapping("/me") public ApiResponse<TeacherResponse> me() { return ApiResponse.ok(auth.me()); }

    @PostMapping({"/forgot-password", "/resend-otp"})
    public ApiResponse<Void> requestCode(@Valid @RequestBody RecoveryEmailRequest request) {
        recovery.request(request.email());
        return new ApiResponse<>(true, "If an account exists with this email address, a verification code has been sent.", null, null);
    }

    public record VerifiedCode(String resetToken) {}

    @PostMapping("/verify-otp")
    public ApiResponse<VerifiedCode> verifyCode(@Valid @RequestBody VerifyOtpRequest request) {
        return new ApiResponse<>(true, "Verification successful", new VerifiedCode(recovery.verify(request.email(), request.otp())), null);
    }

    @PostMapping("/reset-password")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        recovery.reset(request);
        return new ApiResponse<>(true, "Password reset successfully.", null, null);
    }
}
