package com.classtrack.service;

import com.classtrack.config.RecoveryConfig.Settings;
import com.classtrack.dto.request.ResetPasswordRequest;
import com.classtrack.exception.ApiException;
import com.classtrack.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.Locale;

@Service @RequiredArgsConstructor
public class PasswordResetService {
    private final PasswordResetTokenRepository resets;
    private final TeacherRepository teachers;
    private final PasswordEncoder encoder;
    private final RecoverySecrets secrets;
    private final RecoveryMail mail;
    private final Settings settings;

    private String emailKey(String email) { return secrets.digest("email", email.strip().toLowerCase(Locale.ROOT)); }
    private String codeHash(String key, String code) { return secrets.digest("otp/" + key, code); }

    @Transactional
    public void request(String address) {
        mail.requireConfigured();
        String email = address.strip().toLowerCase(Locale.ROOT);
        String key = emailKey(email);
        // The same row lifecycle and throttle responses apply to unknown addresses.
        resets.ensureRow(key);
        var row = resets.findByEmailKey(key).orElseThrow();
        Instant now = Instant.now();
        if (row.getLastSentAt() != null && row.getLastSentAt().plusSeconds(settings.resendCooldownSeconds()).isAfter(now))
            throw new ApiException(429, "RESEND_COOLDOWN", "Please wait before requesting another code.");
        if (row.getSendWindowStart() == null || !row.getSendWindowStart().plus(Duration.ofHours(1)).isAfter(now)) {
            row.setSendWindowStart(now);
            row.setSendCount(0);
        }
        if (row.getSendCount() >= settings.maxSendsPerHour())
            throw new ApiException(429, "EMAIL_RATE_LIMITED", "Too many code requests. Try again later.");

        var teacher = teachers.findByEmail(email).filter(t -> t.getEmail().equals(email)).orElse(null);
        String code, digest;
        do {
            code = secrets.code();
            digest = codeHash(key, code);
        } while (digest.equals(row.getOtpHash()));
        row.setTeacher(teacher);
        row.setOtpHash(digest);
        row.setLastSentAt(now);
        row.setOtpExpiresAt(now.plus(Duration.ofMinutes(settings.otpExpirationMinutes())));
        row.setSendCount(row.getSendCount() + 1);
        row.setFailedAttempts(0);
        row.setVerifiedAt(null);
        row.setResetTokenHash(null);
        row.setResetTokenExpiresAt(null);
        row.setConsumedAt(null);
        if (teacher != null) mail.enqueue(teacher.getEmail(), code);
    }

    // A rejected guess must commit its attempt counter before releasing the row lock.
    @Transactional(noRollbackFor=ApiException.class)
    public String verify(String email, String code) {
        String key = emailKey(email);
        var row = resets.findByEmailKey(key).orElseThrow(this::invalidCode);
        Instant now = Instant.now();
        if (row.getVerifiedAt() != null) throw invalidCode();
        if (!row.getOtpExpiresAt().isAfter(now))
            throw new ApiException(400, "OTP_EXPIRED", "This code has expired. Request another code.");
        if (row.getFailedAttempts() >= settings.maxAttempts()) throw attemptsExceeded();
        String digest = codeHash(key, code);
        if (!MessageDigest.isEqual(digest.getBytes(StandardCharsets.US_ASCII), row.getOtpHash().getBytes(StandardCharsets.US_ASCII))
                || row.getTeacher() == null) {
            row.setFailedAttempts(row.getFailedAttempts() + 1);
            if (row.getFailedAttempts() >= settings.maxAttempts()) throw attemptsExceeded();
            throw invalidCode();
        }
        String token = secrets.token();
        row.setVerifiedAt(now);
        row.setResetTokenHash(secrets.digest("token", token));
        row.setResetTokenExpiresAt(now.plus(Duration.ofMinutes(settings.tokenExpirationMinutes())));
        return token;
    }

    @Transactional
    public void reset(ResetPasswordRequest request) {
        if (!request.newPassword().equals(request.confirmPassword()))
            throw new ApiException(400, "PASSWORD_MISMATCH", "The passwords must match.");
        var row = resets.findByResetTokenHash(secrets.digest("token", request.resetToken())).orElseThrow(this::invalidToken);
        Instant now = Instant.now();
        if (row.getConsumedAt() != null || !row.getResetTokenExpiresAt().isAfter(now)) throw invalidToken();
        var teacher = row.getTeacher();
        if (encoder.matches(request.newPassword(), teacher.getPasswordHash()))
            throw new ApiException(400, "PASSWORD_UNCHANGED", "Choose a password different from your current password.");
        teacher.setPasswordHash(encoder.encode(request.newPassword()));
        teacher.setSessionVersion(teacher.getSessionVersion() + 1);
        row.setConsumedAt(now);
        row.setResetTokenHash(null);
    }

    private ApiException invalidCode() { return new ApiException(400, "INVALID_OTP", "Invalid verification code."); }
    private ApiException attemptsExceeded() { return new ApiException(429, "OTP_ATTEMPTS_EXCEEDED", "Too many verification attempts. Request another code."); }
    private ApiException invalidToken() { return new ApiException(400, "INVALID_RESET_TOKEN", "The reset session is invalid or expired. Start password recovery again."); }

    @Scheduled(fixedDelay=3_600_000) @Transactional
    public void prune() {
        long retentionMinutes = Math.max(1440L, (long) settings.otpExpirationMinutes() + settings.tokenExpirationMinutes());
        resets.purgeBefore(Instant.now().minus(Duration.ofMinutes(retentionMinutes)));
    }
}
