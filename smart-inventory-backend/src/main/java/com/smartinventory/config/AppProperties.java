package com.smartinventory.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private String corsAllowedOrigins = "";
    private boolean openapiEnabled;
    private boolean hstsEnabled;
    private String jwtSecret = "";
    private String jwtIssuer = "smart-inventory";
    private int accessTokenMinutes = 15;
    private int refreshTokenDays = 14;
    private boolean cookieSecure;
    private String bootstrapAdminUsername = "";
    private String bootstrapAdminPassword = "";
    private String trustedProxies = "";
    private int lockoutMaxAttempts = 5;
    private Duration lockoutDuration = Duration.ofMinutes(15);
    private final RateLimit rateLimit = new RateLimit();
    private final Argon2 argon2 = new Argon2();

    public List<String> allowedOrigins() {
        return CorsOrigins.parse(corsAllowedOrigins);
    }

    public String getCorsAllowedOrigins() {
        return corsAllowedOrigins;
    }

    public void setCorsAllowedOrigins(String corsAllowedOrigins) {
        this.corsAllowedOrigins = corsAllowedOrigins;
    }

    public boolean isOpenapiEnabled() {
        return openapiEnabled;
    }

    public void setOpenapiEnabled(boolean openapiEnabled) {
        this.openapiEnabled = openapiEnabled;
    }

    public boolean isHstsEnabled() {
        return hstsEnabled;
    }

    public void setHstsEnabled(boolean hstsEnabled) {
        this.hstsEnabled = hstsEnabled;
    }

    public String getJwtSecret() {
        return jwtSecret;
    }

    public void setJwtSecret(String jwtSecret) {
        this.jwtSecret = jwtSecret;
    }

    public String getJwtIssuer() {
        return jwtIssuer;
    }

    public void setJwtIssuer(String jwtIssuer) {
        this.jwtIssuer = jwtIssuer;
    }

    public int getAccessTokenMinutes() {
        return accessTokenMinutes;
    }

    public void setAccessTokenMinutes(int accessTokenMinutes) {
        this.accessTokenMinutes = accessTokenMinutes;
    }

    public int getRefreshTokenDays() {
        return refreshTokenDays;
    }

    public void setRefreshTokenDays(int refreshTokenDays) {
        this.refreshTokenDays = refreshTokenDays;
    }

    public boolean isCookieSecure() {
        return cookieSecure;
    }

    public void setCookieSecure(boolean cookieSecure) {
        this.cookieSecure = cookieSecure;
    }

    public String getBootstrapAdminUsername() {
        return bootstrapAdminUsername;
    }

    public void setBootstrapAdminUsername(String bootstrapAdminUsername) {
        this.bootstrapAdminUsername = bootstrapAdminUsername;
    }

    public String getBootstrapAdminPassword() {
        return bootstrapAdminPassword;
    }

    public void setBootstrapAdminPassword(String bootstrapAdminPassword) {
        this.bootstrapAdminPassword = bootstrapAdminPassword;
    }

    public String getTrustedProxies() {
        return trustedProxies;
    }

    public void setTrustedProxies(String trustedProxies) {
        this.trustedProxies = trustedProxies;
    }

    public int getLockoutMaxAttempts() {
        return lockoutMaxAttempts;
    }

    public void setLockoutMaxAttempts(int lockoutMaxAttempts) {
        this.lockoutMaxAttempts = lockoutMaxAttempts;
    }

    public Duration getLockoutDuration() {
        return lockoutDuration;
    }

    public void setLockoutDuration(Duration lockoutDuration) {
        this.lockoutDuration = lockoutDuration;
    }

    public RateLimit getRateLimit() {
        return rateLimit;
    }

    public Argon2 getArgon2() {
        return argon2;
    }

    public static class RateLimit {
        private int loginPerIp = 20;
        private int loginPerUsername = 10;
        private int refreshPerIp = 30;
        private int maxEntries = 10_000;
        private Duration window = Duration.ofMinutes(1);

        public int getLoginPerIp() {
            return loginPerIp;
        }

        public void setLoginPerIp(int loginPerIp) {
            this.loginPerIp = loginPerIp;
        }

        public int getLoginPerUsername() {
            return loginPerUsername;
        }

        public void setLoginPerUsername(int loginPerUsername) {
            this.loginPerUsername = loginPerUsername;
        }

        public int getRefreshPerIp() {
            return refreshPerIp;
        }

        public void setRefreshPerIp(int refreshPerIp) {
            this.refreshPerIp = refreshPerIp;
        }

        public int getMaxEntries() {
            return maxEntries;
        }

        public void setMaxEntries(int maxEntries) {
            this.maxEntries = maxEntries;
        }

        public Duration getWindow() {
            return window;
        }

        public void setWindow(Duration window) {
            this.window = window;
        }
    }

    public static class Argon2 {
        private int maxConcurrent = 2;
        private Duration acquireTimeout = Duration.ofSeconds(1);
        private int memoryKib = 131_072;
        private int iterations = 2;
        private int parallelism = 1;

        public int getMaxConcurrent() {
            return maxConcurrent;
        }

        public void setMaxConcurrent(int maxConcurrent) {
            this.maxConcurrent = maxConcurrent;
        }

        public Duration getAcquireTimeout() {
            return acquireTimeout;
        }

        public void setAcquireTimeout(Duration acquireTimeout) {
            this.acquireTimeout = acquireTimeout;
        }

        public int getMemoryKib() {
            return memoryKib;
        }

        public void setMemoryKib(int memoryKib) {
            this.memoryKib = memoryKib;
        }

        public int getIterations() {
            return iterations;
        }

        public void setIterations(int iterations) {
            this.iterations = iterations;
        }

        public int getParallelism() {
            return parallelism;
        }

        public void setParallelism(int parallelism) {
            this.parallelism = parallelism;
        }
    }
}
