package com.smartinventory.identity.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.util.matcher.IpAddressMatcher;

import java.util.ArrayList;
import java.util.List;

public final class ClientIpResolver {

    private final List<IpAddressMatcher> trustedProxies;

    public ClientIpResolver(String trustedProxies) {
        this.trustedProxies = parse(trustedProxies);
    }

    public String resolve(HttpServletRequest request) {
        String remote = request.getRemoteAddr();
        if (remote == null || !isTrusted(remote)) {
            return remote == null ? "" : remote;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded == null || forwarded.isBlank()) {
            return remote;
        }
        String client = forwarded.split(",")[0].trim();
        return client.isEmpty() ? remote : client;
    }

    private boolean isTrusted(String remote) {
        for (IpAddressMatcher matcher : trustedProxies) {
            if (matcher.matches(remote)) {
                return true;
            }
        }
        return false;
    }

    private static List<IpAddressMatcher> parse(String raw) {
        List<IpAddressMatcher> matchers = new ArrayList<>();
        if (raw == null || raw.isBlank()) {
            return matchers;
        }
        for (String value : raw.split(",")) {
            String candidate = value.trim();
            if (!candidate.isEmpty()) {
                matchers.add(new IpAddressMatcher(candidate));
            }
        }
        return List.copyOf(matchers);
    }
}
