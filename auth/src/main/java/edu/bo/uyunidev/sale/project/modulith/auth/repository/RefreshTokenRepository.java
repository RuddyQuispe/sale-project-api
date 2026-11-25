package edu.bo.uyunidev.sale.project.modulith.auth.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import edu.bo.uyunidev.sale.project.modulith.auth.entity.RefreshTokenEntity;

public interface RefreshTokenRepository extends JpaRepository<RefreshTokenEntity, Long> {

    /** Locks the row so two concurrent refreshes cannot both rotate the same token. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshTokenEntity> findByTokenHash(String tokenHash);

    @Modifying
    @Query("""
            update RefreshTokenEntity t set t.revokedAt = :revokedAt
            where t.user.id = :userId and t.revokedAt is null""")
    void revokeAllActiveOf(@Param("userId") Long userId, @Param("revokedAt") LocalDateTime revokedAt);
}
