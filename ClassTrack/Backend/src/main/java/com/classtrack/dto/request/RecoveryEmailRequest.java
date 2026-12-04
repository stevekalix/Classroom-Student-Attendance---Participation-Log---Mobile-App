package com.classtrack.dto.request;

import jakarta.validation.constraints.*;
public record RecoveryEmailRequest(@NotBlank @Email @Size(max=254) String email) {}
