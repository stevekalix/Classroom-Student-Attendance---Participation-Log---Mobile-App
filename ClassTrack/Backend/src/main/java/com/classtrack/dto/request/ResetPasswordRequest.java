package com.classtrack.dto.request;

import jakarta.validation.constraints.*;
public record ResetPasswordRequest(@NotNull @Pattern(regexp="[A-Za-z0-9_-]{43}") String resetToken,
                                   @StrongPassword String newPassword, @NotBlank @Size(max=72) String confirmPassword) {}
