package edu.bo.uyunidev.sale.project.modulith.auth.repository;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import edu.bo.uyunidev.sale.project.modulith.auth.entity.UserEntity;

public interface UserRepository extends JpaRepository<UserEntity, Long> {

    Optional<UserEntity> findByUsername(String username);

    /** Locks the row so simultaneous reset requests of one user run in order and the last link emailed is the valid one. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<UserEntity> findByEmail(String email);

    /** Locks the row so two simultaneous requests cannot both consume the same authenticator code. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<UserEntity> findLockedById(Long id);
}
