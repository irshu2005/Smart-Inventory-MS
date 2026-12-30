package com.smartinventory.identity.repo;

import com.smartinventory.identity.domain.AppUser;
import com.smartinventory.identity.domain.Role;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long>, JpaSpecificationExecutor<AppUser> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select user from AppUser user where user.username = :username")
    Optional<AppUser> findByUsernameForUpdate(@Param("username") String username);

    boolean existsByRole(Role role);

    boolean existsByUsernameIgnoreCase(String username);

    Optional<AppUser> findByUsernameIgnoreCase(String username);

    long countByRoleAndActiveTrue(Role role);
}