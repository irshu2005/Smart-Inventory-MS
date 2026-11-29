package com.smartinventory.identity.web;

import com.smartinventory.common.exception.ApiException;
import com.smartinventory.config.AppProperties;
import com.smartinventory.identity.domain.AppUser;
import com.smartinventory.identity.repo.AppUserRepository;
import com.smartinventory.identity.service.AuthenticationService;
import com.smartinventory.identity.service.PasswordChangeService;
import com.smartinventory.identity.service.RefreshResult;
import com.smartinventory.identity.service.RefreshTokenService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
public class AuthController {

    static final String REFRESH_COOKIE = "refresh_token";

    private final AuthenticationService authentication;
    private final RefreshTokenService refreshTokens;
    private final PasswordChangeService passwordChanges;
    private final AppUserRepository users;
    private final AppProperties properties;

    public AuthController(
            AuthenticationService authentication,
            RefreshTokenService refreshTokens,
            PasswordChangeService passwordChanges,
            AppUserRepository users,
            AppProperties properties
    ) {
        this.authentication = authentication;
        this.refreshTokens = refreshTokens;
        this.passwordChanges = passwordChanges;
        this.users = users;
        this.properties = properties;
    }

    @PostMapping("/api/v1/auth/login")
    public AccessTokenResponse login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        AuthenticationService.LoginOutcome outcome = authentication.login(request);
        response.setHeader(HttpHeaders.SET_COOKIE, refreshCookie(outcome.refreshToken(), Duration.ofDays(properties.getRefreshTokenDays())).toString());
        return outcome.body();
    }

    @PostMapping("/api/v1/auth/refresh")
    public AccessTokenResponse refresh(HttpServletRequest request, HttpServletResponse response) {
        RefreshResult result = refreshTokens.refresh(readCookie(request, REFRESH_COOKIE));
        if (result.status() != HttpStatus.OK.value() || result.accessToken() == null || result.refreshToken() == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authentication is required");
        }
        response.setHeader(HttpHeaders.SET_COOKIE, refreshCookie(result.refreshToken(), Duration.ofDays(properties.getRefreshTokenDays())).toString());
        return new AccessTokenResponse(result.accessToken());
    }

    @PostMapping("/api/v1/auth/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        refreshTokens.revokePresented(readCookie(request, REFRESH_COOKIE));
        response.setHeader(HttpHeaders.SET_COOKIE, refreshCookie("", Duration.ZERO).toString());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/v1/auth/csrf")
    public void csrf(org.springframework.security.web.csrf.CsrfToken token) {
        token.getToken();
    }

    @GetMapping("/api/v1/auth/me")
    public CurrentUserResponse me(@AuthenticationPrincipal Jwt jwt) {
        AppUser user = requiredUser(jwt);
        return new CurrentUserResponse(
                user.getId(),
                user.getUsername(),
                user.getRole().name(),
                user.isActive(),
                user.isMustChangePassword()
        );
    }

    @PostMapping("/api/v1/auth/change-password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ChangePasswordRequest request) {
        passwordChanges.changePassword(Long.parseLong(jwt.getSubject()), request);
        return ResponseEntity.ok().build();
    }

    private AppUser requiredUser(Jwt jwt) {
        if (jwt == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authentication is required");
        }
        return users.findById(Long.parseLong(jwt.getSubject()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication is required"));
    }

    private ResponseCookie refreshCookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(properties.isCookieSecure())
                .sameSite("Strict")
                .path("/api/v1/auth")
                .maxAge(maxAge)
                .build();
    }

    private static String readCookie(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
