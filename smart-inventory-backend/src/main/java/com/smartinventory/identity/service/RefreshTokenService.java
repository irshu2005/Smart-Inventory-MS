package com.smartinventory.identity.service;

import com.smartinventory.config.AppProperties;
import com.smartinventory.identity.domain.AppUser;
import com.smartinventory.identity.domain.RefreshToken;
import com.smartinventory.identity.repo.AppUserRepository;
import com.smartinventory.identity.repo.RefreshTokenRepository;
import com.smartinventory.identity.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository refreshTokens;
    private final AppUserRepository users;
    private final JwtService jwtService;
    private final AppProperties properties;

    public RefreshTokenService(
            RefreshTokenRepository refreshTokens,
            AppUserRepository users,
            JwtService jwtService,
            AppProperties properties
    ) {
        this.refreshTokens = refreshTokens;
        this.users = users;
        this.jwtService = jwtService;
        this.properties = properties;
    }

    @Transactional
    public RefreshSession startSession(long userId) {
        AppUser user = users.findById(userId).orElseThrow();
        Issued issued = issue(user, UUID.randomUUID().toString());
        return new RefreshSession(issued.rawToken(), issued.familyId());
    }

    @Transactional
    public Issued issueForLogin(AppUser user) {
        return issue(user, UUID.randomUUID().toString());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RefreshResult refresh(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return unauthorized();
        }
        RefreshToken current = refreshTokens.findByTokenHashForUpdate(hash(rawToken)).orElse(null);
        if (current == null) {
            return unauthorized();
        }
        LocalDateTime now = LocalDateTime.now();
        if (current.getUsedAt() != null
                || current.getRevokedAt() != null
                || !current.getExpiresAt().isAfter(now)) {
            refreshTokens.revokeFamily(current.getFamilyId(), now);
            return unauthorized();
        }
        Issued issued = issue(current.getUser(), current.getFamilyId());
        current.setUsedAt(now);
        current.setRevokedAt(now);
        current.setReplacedBy(refreshTokens.getReferenceById(issued.id()));
        return new RefreshResult(HttpStatus.OK.value(), jwtService.issue(current.getUser()), issued.rawToken());
    }

    @Transactional
    public void revokePresented(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        refreshTokens.findByTokenHashForUpdate(hash(rawToken)).ifPresent(token -> {
            LocalDateTime now = LocalDateTime.now();
            token.setRevokedAt(now);
            token.setUsedAt(token.getUsedAt() == null ? now : token.getUsedAt());
        });
    }

    @Transactional
    public void revokeUserSessions(long userId) {
        refreshTokens.revokeActiveForUser(userId, LocalDateTime.now());
    }

    private Issued issue(AppUser user, String familyId) {
        String raw = newRawToken();
        LocalDateTime now = LocalDateTime.now();
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setTokenHash(hash(raw));
        token.setFamilyId(familyId);
        token.setExpiresAt(now.plusDays(properties.getRefreshTokenDays()));
        token.setCreatedAt(now);
        RefreshToken saved = refreshTokens.saveAndFlush(token);
        return new Issued(saved.getId(), raw, familyId);
    }

    private static RefreshResult unauthorized() {
        return new RefreshResult(HttpStatus.UNAUTHORIZED.value(), null, null);
    }

    private static String newRawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available.", ex);
        }
    }

    public record Issued(long id, String rawToken, String familyId) {
    }
}
