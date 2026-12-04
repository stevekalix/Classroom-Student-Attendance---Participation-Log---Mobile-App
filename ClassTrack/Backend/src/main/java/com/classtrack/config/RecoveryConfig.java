package com.classtrack.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.validation.annotation.Validated;

@Configuration @EnableScheduling @EnableConfigurationProperties(RecoveryConfig.Settings.class)
public class RecoveryConfig {
    @Validated @ConfigurationProperties("app.password-reset")
    public record Settings(String from, @Min(1) int otpExpirationMinutes, @Min(1) int resendCooldownSeconds,
                           @Min(1) int maxAttempts, @Min(1) int tokenExpirationMinutes, @Min(1) int maxSendsPerHour) {}
}
