package com.classtrack.dto.request;
import jakarta.validation.constraints.*;
public record RegisterRequest(@NotBlank @Size(max=150) String fullName, @NotBlank @Email @Size(max=254) String email, @StrongPassword String password) {}
