package com.classtrack.repository;

import com.classtrack.entity.PasswordResetToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import java.time.Instant;
import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {
    @Modifying
    @Query(value="""
        INSERT INTO password_reset_tokens (email_key,created_at) VALUES (:key,UTC_TIMESTAMP(6))
        ON DUPLICATE KEY UPDATE id=id
        """, nativeQuery=true)
    void ensureRow(String key);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PasswordResetToken> findByEmailKey(String key);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PasswordResetToken> findByResetTokenHash(String hash);

    @Modifying @Query("delete from PasswordResetToken r where r.lastSentAt < :cutoff")
    void purgeBefore(Instant cutoff);
}
