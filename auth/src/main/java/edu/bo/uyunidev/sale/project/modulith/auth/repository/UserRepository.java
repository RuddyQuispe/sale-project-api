package edu.bo.uyunidev.sale.project.modulith.auth.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import edu.bo.uyunidev.sale.project.modulith.auth.entity.UserEntity;

public interface UserRepository extends JpaRepository<UserEntity, Long> {

    Optional<UserEntity> findByUsername(String username);

    Optional<UserEntity> findByEmail(String email);
}
