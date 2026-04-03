package com.example.auditlogging.repository;

import com.example.auditlogging.entity.User;
import com.example.auditlogging.enums.UserStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByUsername(String username);

    List<User> findByStatus(UserStatus status);

    boolean existsByEmail(String email);

    boolean existsByUsername(String username);
}
