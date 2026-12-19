package com.smartinventory.service;

import com.smartinventory.dto.request.ChangePasswordRequest;
import com.smartinventory.dto.request.LoginRequest;
import com.smartinventory.dto.response.AuthResponse;
import com.smartinventory.dto.response.ProfileResponse;
import com.smartinventory.entity.LoginUser;
import com.smartinventory.exception.ApiException;
import com.smartinventory.repository.LoginUserRepository;
import com.smartinventory.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;

@Service
public class AuthService {

    private final LoginUserRepository loginUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(LoginUserRepository loginUserRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService) {
        this.loginUserRepository = loginUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public AuthResponse login(LoginRequest request) {
        String hashed = passwordEncoder.encode(request.getPassword().trim());
        LoginUser user = loginUserRepository
                .findByUsernameAndPassword(request.getUsername().trim(), hashed)
                .orElseThrow(() -> ApiException.unauthorized("Username password error"));
        user.setLastLoginDate(new Date());
        loginUserRepository.save(user);
        return AuthResponse.builder()
                .token(jwtService.generateToken(user.getUsername()))
                .username(user.getUsername())
                .build();
    }

    @Transactional
    public AuthResponse changePassword(String authenticatedUsername, ChangePasswordRequest request) {
        LoginUser user = loginUserRepository.findFirstByUsername(authenticatedUsername)
                .orElseThrow(() -> ApiException.notFound("Login user not found"));

        if (!passwordEncoder.matches(request.getCurrentPassword().trim(), user.getPassword())) {
            throw ApiException.badRequest("Current password is incorrect");
        }

        String newUsername = request.getNewUsername().trim();
        String newPassword = request.getNewPassword().trim();
        String confirmPassword = request.getConfirmPassword() == null ? "" : request.getConfirmPassword().trim();
        if (newUsername.isEmpty()) {
            throw ApiException.badRequest("New username is required");
        }
        if (newPassword.isEmpty()) {
            throw ApiException.badRequest("New password is required");
        }
        if (!newPassword.equals(confirmPassword)) {
            throw ApiException.badRequest("New password and confirmation do not match");
        }

        loginUserRepository.findFirstByUsername(newUsername)
                .filter(existing -> !existing.getId().equals(user.getId()))
                .ifPresent(existing -> {
                    throw ApiException.badRequest("That username is already in use");
                });

        user.setUsername(newUsername);
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setLastModifiedDate(new Date());
        loginUserRepository.save(user);
        return AuthResponse.builder()
                .token(jwtService.generateToken(user.getUsername()))
                .username(user.getUsername())
                .build();
    }

    public ProfileResponse profile(String username) {
        LoginUser user = loginUserRepository.findFirstByUsername(username)
                .orElseThrow(() -> ApiException.notFound("Login user not found"));
        return ProfileResponse.builder()
                .username(user.getUsername())
                .role("Warehouse operator")
                .active(user.getStatusFlag() == 1)
                .lastLoginDate(user.getLastLoginDate())
                .lastModifiedDate(user.getLastModifiedDate())
                .build();
    }
}
