package com.finops.platform.security;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface PlatformUserRepository extends JpaRepository<PlatformUser, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from PlatformUser u where u.username = :username")
    Optional<PlatformUser> findByUsernameForUpdate(String username);
}
