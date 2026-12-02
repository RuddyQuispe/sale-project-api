package edu.bo.uyunidev.sale.project.modulith.auth.repository;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import edu.bo.uyunidev.sale.project.modulith.auth.entity.RecoveryCodeEntity;

public interface RecoveryCodeRepository extends JpaRepository<RecoveryCodeEntity, Long> {

    /** Locks the row so two simultaneous requests with the same code cannot both consume it. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RecoveryCodeEntity> findLockedByUserIdAndCodeHashAndUsedAtIsNull(Long userId, String codeHash);
}
