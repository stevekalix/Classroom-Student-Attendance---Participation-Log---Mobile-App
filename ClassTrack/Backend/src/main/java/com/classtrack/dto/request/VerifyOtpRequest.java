package com.classtrack.dto.request;

import jakarta.validation.constraints.*;
public record VerifyOtpRequest(@NotBlank @Email @Size(max=254) String email,
                               @NotNull @Pattern(regexp="[0-9]{6}") String otp) {}
