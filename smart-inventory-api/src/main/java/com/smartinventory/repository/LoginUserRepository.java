package com.smartinventory.repository;

import com.smartinventory.entity.LoginUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LoginUserRepository extends JpaRepository<LoginUser, Integer> {

    Optional<LoginUser> findByUsernameAndPassword(String username, String password);

    Optional<LoginUser> findFirstByUsername(String username);

    List<LoginUser> findByStatusFlag(int statusFlag);

    long countByStatusFlag(int statusFlag);
}
