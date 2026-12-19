package com.smartinventory.controller;

import com.smartinventory.dto.request.ChangePasswordRequest;
import com.smartinventory.dto.request.LoginRequest;
import com.smartinventory.dto.response.AuthResponse;
import com.smartinventory.dto.response.ProfileResponse;
import com.smartinventory.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/change-password")
    public AuthResponse changePassword(@Valid @RequestBody ChangePasswordRequest request,
                                       Authentication authentication) {
        return authService.changePassword(authentication.getName(), request);
    }

    @GetMapping("/me")
    public ProfileResponse me(Authentication authentication) {
        return authService.profile(authentication.getName());
    }
}
