package com.smartinventory.identity.service;

import com.smartinventory.audit.service.AuditWriter;
import com.smartinventory.common.exception.ApiException;
import com.smartinventory.identity.domain.AppUser;
import com.smartinventory.identity.domain.Role;
import com.smartinventory.identity.repo.AppUserRepository;
import com.smartinventory.identity.security.Argon2Gate;
import com.smartinventory.identity.web.CreateUserRequest;
import com.smartinventory.identity.web.ResetPasswordRequest;
import com.smartinventory.identity.web.UpdateUserRequest;
import com.smartinventory.identity.web.UserResponse;
import com.smartinventory.master.web.PageResponse;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@Transactional
public class UserManagementService {

    private static final String ENTITY = "APP_USER";
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    private final AppUserRepository users;
    private final Argon2PasswordEncoder passwordEncoder;
    private final Argon2Gate argon2Gate;
    private final RefreshTokenService refreshTokens;
    private final AuditWriter audit;

    public UserManagementService(
            AppUserRepository users,
            Argon2PasswordEncoder passwordEncoder,
            Argon2Gate argon2Gate,
            RefreshTokenService refreshTokens,
            AuditWriter audit
    ) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.argon2Gate = argon2Gate;
        this.refreshTokens = refreshTokens;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(Integer page, Integer size, String query, Role role, Boolean active) {
        int resolvedPage = page == null ? 0 : page;
        int resolvedSize = size == null ? DEFAULT_SIZE : size;
        if (resolvedPage < 0 || resolvedSize < 1 || resolvedSize > MAX_SIZE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The request is invalid");
        }
        PageRequest pageable = PageRequest.of(resolvedPage, resolvedSize, Sort.by(Sort.Order.asc("id")));
        Specification<AppUser> spec = (root, q, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (query != null && !query.isBlank()) {
                String escaped = query.trim().toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
                predicates.add(cb.like(cb.lower(root.get("username")), "%" + escaped + "%", '\\'));
            }
            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }
            if (active != null) {
                predicates.add(cb.equal(root.get("active"), active));
            }
            return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<AppUser> result = users.findAll(spec, pageable);
        List<UserResponse> items = result.getContent().stream().map(UserManagementService::toResponse).toList();
        return new PageResponse<>(items, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public UserResponse get(long id) {
        AppUser user = users.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "The request is invalid"));
        return toResponse(user);
    }

    public UserResponse create(CreateUserRequest request, HttpServletRequest httpRequest) {
        String username = request.username().trim();
        if (username.isEmpty() || request.password().equalsIgnoreCase(username)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The request is invalid");
        }
        if (users.existsByUsernameIgnoreCase(username)) {
            throw new ApiException(HttpStatus.CONFLICT, "The request conflicts with existing data");
        }
        LocalDateTime now = LocalDateTime.now();
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPasswordHash(encode(request.password()));
        user.setRole(request.role());
        user.setActive(true);
        user.setMustChangePassword(request.mustChangePassword() == null || request.mustChangePassword());
        user.setFailedAttemptCount(0);
        user.setTokenVersion(0);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        try {
            user = users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "The request conflicts with existing data");
        }
        audit.record("USER_CREATE", ENTITY, user.getId(),
                List.of("username", "role", "active", "mustChangePassword"), httpRequest);
        return toResponse(user);
    }

    public UserResponse update(long id, UpdateUserRequest request, HttpServletRequest httpRequest) {
        AppUser user = users.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "The request is invalid"));
        long currentUserId = currentUserId();
        boolean newActive = Boolean.TRUE.equals(request.active());
        Role newRole = request.role();

        if (user.getId() == currentUserId && (!newActive || newRole != Role.ADMIN)) {
            throw new ApiException(HttpStatus.CONFLICT, "The request conflicts with existing data");
        }
        if (user.getRole() == Role.ADMIN && user.isActive() && (newRole != Role.ADMIN || !newActive)) {
            if (users.countByRoleAndActiveTrue(Role.ADMIN) <= 1) {
                throw new ApiException(HttpStatus.CONFLICT, "The request conflicts with existing data");
            }
        }

        List<String> changed = new ArrayList<>();
        if (user.getRole() != newRole) {
            user.setRole(newRole);
            changed.add("role");
        }
        if (user.isActive() != newActive) {
            user.setActive(newActive);
            changed.add("active");
        }
        if (!changed.isEmpty()) {
            user.setTokenVersion(user.getTokenVersion() + 1);
            user.setUpdatedAt(LocalDateTime.now());
            users.save(user);
            refreshTokens.revokeUserSessions(user.getId());
            audit.record("USER_UPDATE", ENTITY, user.getId(), changed, httpRequest);
        }
        return toResponse(user);
    }

    public UserResponse setActive(long id, boolean active, HttpServletRequest httpRequest) {
        AppUser user = users.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "The request is invalid"));
        return update(id, new UpdateUserRequest(user.getRole(), active), httpRequest);
    }

    public UserResponse resetPassword(long id, ResetPasswordRequest request, HttpServletRequest httpRequest) {
        AppUser user = users.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "The request is invalid"));
        if (request.newPassword().equalsIgnoreCase(user.getUsername())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The request is invalid");
        }
        user.setPasswordHash(encode(request.newPassword()));
        user.setMustChangePassword(true);
        user.setFailedAttemptCount(0);
        user.setLockedUntil(null);
        user.setTokenVersion(user.getTokenVersion() + 1);
        user.setUpdatedAt(LocalDateTime.now());
        users.save(user);
        refreshTokens.revokeUserSessions(user.getId());
        audit.record("USER_PASSWORD_RESET", ENTITY, user.getId(),
                List.of("password", "mustChangePassword"), httpRequest);
        return toResponse(user);
    }

    public UserResponse unlock(long id, HttpServletRequest httpRequest) {
        AppUser user = users.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "The request is invalid"));
        user.setFailedAttemptCount(0);
        user.setLockedUntil(null);
        user.setUpdatedAt(LocalDateTime.now());
        users.save(user);
        audit.record("USER_UNLOCK", ENTITY, user.getId(), List.of("unlocked"), httpRequest);
        return toResponse(user);
    }

    private String encode(String rawPassword) {
        if (!argon2Gate.tryEnter()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The server is busy. Try again shortly.");
        }
        try {
            return passwordEncoder.encode(rawPassword);
        } finally {
            argon2Gate.exit();
        }
    }

    private static long currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return Long.parseLong(jwt.getSubject());
        }
        throw new IllegalStateException("authenticated user is unavailable");
    }

    private static UserResponse toResponse(AppUser user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getRole(),
                user.isActive(),
                user.isMustChangePassword(),
                user.getFailedAttemptCount(),
                user.getLockedUntil(),
                user.getLastLoginAt(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}