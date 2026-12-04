package com.classtrack.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

@Entity @Table(name="password_reset_tokens") @Getter @Setter
public class PasswordResetToken {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false, length=64) private String emailKey;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id") private Teacher teacher;
    @Column(length=64) private String otpHash;
    @Column(length=64) private String resetTokenHash;
    private Instant otpExpiresAt;
    private Instant resetTokenExpiresAt;
    private Instant verifiedAt;
    private Instant consumedAt;
    private Instant lastSentAt;
    private Instant sendWindowStart;
    private int failedAttempts;
    private int sendCount;
    private Instant createdAt;
}
