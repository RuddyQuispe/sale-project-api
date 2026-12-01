package edu.bo.uyunidev.sale.project.modulith.auth.repository;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import edu.bo.uyunidev.sale.project.modulith.auth.entity.UserEntity;

public interface UserRepository extends JpaRepository<UserEntity, Long> {

    Optional<UserEntity> findByUsername(String username);

    /** Locks the row so simultaneous reset requests of one user run one after another. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<UserEntity> findLockedByEmail(String email);

    /** Locks the row so two simultaneous resets with one link run one after another. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<UserEntity> findLockedByResetTokenHash(String resetTokenHash);

    /** Locks the row so two simultaneous requests cannot both consume the same authenticator code. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<UserEntity> findLockedById(Long id);
}
