package com.smartinventory.config;

import com.smartinventory.common.exception.ApiErrorWriter;
import com.smartinventory.identity.repo.AppUserRepository;
import com.smartinventory.identity.security.Argon2Gate;
import com.smartinventory.identity.security.ClientIpResolver;
import com.smartinventory.identity.security.InMemoryRateLimiter;
import com.smartinventory.identity.security.JwtSecrets;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.env.Environment;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties(AppProperties.class)
public class SecurityConfig {

    static final String PERMISSIONS_POLICY = "camera=(), microphone=(), geolocation=()";

    @Bean
    SecretKey jwtSecretKey(Environment environment, AppProperties properties) {
        return JwtSecrets.parse(JwtSecrets.resolve(environment, properties));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSecretKey, AppProperties properties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey)
                .macAlgorithm(org.springframework.security.oauth2.jose.jws.MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(properties.getJwtIssuer()));
        return decoder;
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter granted = new JwtGrantedAuthoritiesConverter();
        granted.setAuthoritiesClaimName("role");
        granted.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(granted);
        return converter;
    }

    @Bean
    Argon2PasswordEncoder argon2PasswordEncoder(AppProperties properties) {
        AppProperties.Argon2 argon2 = properties.getArgon2();
        return new Argon2PasswordEncoder(
                16,
                32,
                argon2.getParallelism(),
                argon2.getMemoryKib(),
                argon2.getIterations()
        );
    }

    @Bean
    Argon2Gate argon2Gate(AppProperties properties) {
        return new Argon2Gate(properties.getArgon2().getMaxConcurrent(), properties.getArgon2().getAcquireTimeout());
    }

    @Bean(name = "unknownUsernamePasswordChecks")
    AtomicInteger unknownUsernamePasswordChecks() {
        return new AtomicInteger();
    }

    @Bean
    InMemoryRateLimiter rateLimiter(AppProperties properties) {
        return new InMemoryRateLimiter(properties.getRateLimit().getMaxEntries());
    }

    @Bean
    ClientIpResolver clientIpResolver(AppProperties properties) {
        return new ClientIpResolver(properties.getTrustedProxies());
    }

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            AppProperties properties,
            ApiErrorWriter errors,
            JwtDecoder jwtDecoder,
            JwtAuthenticationConverter jwtAuthenticationConverter,
            InMemoryRateLimiter rateLimiter,
            ClientIpResolver clientIpResolver,
            AppUserRepository users
    ) throws Exception {
        CookieCsrfTokenRepository csrfRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfRepository.setCookiePath("/");
        CsrfTokenRequestAttributeHandler csrfHandler = new CsrfTokenRequestAttributeHandler();
        PathPatternRequestMatcher.Builder paths = PathPatternRequestMatcher.withDefaults();
        http
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfRepository)
                        .csrfTokenRequestHandler(csrfHandler)
                        .ignoringRequestMatchers(paths.matcher(HttpMethod.POST, "/api/v1/auth/login"))
                        .ignoringRequestMatchers(request -> {
                            String authorization = request.getHeader("Authorization");
                            return authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7);
                        }))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .cors(Customizer.withDefaults())
                .headers(headers -> configureHeaders(headers, properties))
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**").permitAll();
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout").permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/auth/csrf").permitAll();
                    if (properties.isOpenapiEnabled()) {
                        auth.requestMatchers(
                                "/v3/api-docs",
                                "/v3/api-docs/**",
                                "/swagger-ui.html",
                                "/swagger-ui/**"
                        ).permitAll();
                    }
                    auth.anyRequest().authenticated();
                })
                .oauth2ResourceServer(oauth -> oauth
                        .authenticationEntryPoint(errors)
                        .accessDeniedHandler(errors)
                        .jwt(jwt -> jwt.decoder(jwtDecoder).jwtAuthenticationConverter(jwtAuthenticationConverter)))
                .exceptionHandling(handler -> handler
                        .authenticationEntryPoint((request, response, authException) -> {
                            response.setHeader("WWW-Authenticate", "Bearer");
                            errors.commence(request, response, authException);
                        })
                        .accessDeniedHandler(errors))
                .addFilterBefore(new LoginRateLimitFilter(rateLimiter, clientIpResolver, properties, errors), CsrfFilter.class)
                .addFilterAfter(new AccountStateFilter(users, errors), BearerTokenAuthenticationFilter.class)
                .addFilterAfter(new CsrfCookieFilter(), CsrfFilter.class);
        return http.build();
    }

    private static void configureHeaders(HeadersConfigurer<HttpSecurity> headers, AppProperties properties) {
        headers.contentTypeOptions(Customizer.withDefaults());
        headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::deny);
        headers.referrerPolicy(referrer -> referrer.policy(
                ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN));
        headers.permissionsPolicyHeader(policy -> policy.policy(PERMISSIONS_POLICY));
        if (properties.isHstsEnabled()) {
            headers.httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31_536_000));
        } else {
            headers.httpStrictTransportSecurity(HeadersConfigurer.HstsConfig::disable);
        }
    }

    static final class CsrfCookieFilter extends OncePerRequestFilter {
        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
                throws ServletException, IOException {
            if ("GET".equals(request.getMethod()) && "/api/v1/auth/csrf".equals(request.getRequestURI())) {
                Object attribute = request.getAttribute(CsrfToken.class.getName());
                if (attribute instanceof CsrfToken token) {
                    token.getToken();
                }
            }
            filterChain.doFilter(request, response);
        }
    }

    static final class LoginRateLimitFilter extends OncePerRequestFilter {
        private final InMemoryRateLimiter limiter;
        private final ClientIpResolver clientIps;
        private final AppProperties properties;
        private final ApiErrorWriter errors;

        LoginRateLimitFilter(
                InMemoryRateLimiter limiter,
                ClientIpResolver clientIps,
                AppProperties properties,
                ApiErrorWriter errors
        ) {
            this.limiter = limiter;
            this.clientIps = clientIps;
            this.properties = properties;
            this.errors = errors;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
                throws ServletException, IOException {
            if (!countsTowardLimit(request)) {
                filterChain.doFilter(request, response);
                return;
            }
            HttpServletRequest current = request;
            String username = "";
            if (isLogin(request)) {
                byte[] body = request.getInputStream().readNBytes(4097);
                if (body.length > 4096) {
                    errors.write(response, HttpStatus.BAD_REQUEST, "The request is invalid", request.getRequestURI());
                    return;
                }
                current = new CachedBodyRequestWrapper(request, body);
                username = username(body);
            }
            String ip = clientIps.resolve(request);
            AppProperties.RateLimit limits = properties.getRateLimit();
            boolean allowed = isLogin(request)
                    ? limiter.allow("login:ip:" + ip, limits.getLoginPerIp(), limits.getWindow())
                    && limiter.allow("login:user:" + username, limits.getLoginPerUsername(), limits.getWindow())
                    : limiter.allow("refresh:ip:" + ip, limits.getRefreshPerIp(), limits.getWindow());
            if (!allowed) {
                errors.write(response, HttpStatus.TOO_MANY_REQUESTS, "Too many requests", request.getRequestURI());
                return;
            }
            filterChain.doFilter(current, response);
        }

        private static boolean countsTowardLimit(HttpServletRequest request) {
            return isLogin(request) || ("POST".equals(request.getMethod()) && "/api/v1/auth/refresh".equals(request.getRequestURI()));
        }

        private static boolean isLogin(HttpServletRequest request) {
            return "POST".equals(request.getMethod()) && "/api/v1/auth/login".equals(request.getRequestURI());
        }

        private static String username(byte[] body) {
            String json = new String(body, StandardCharsets.UTF_8);
            String key = "\"username\"";
            int field = json.indexOf(key);
            if (field < 0) {
                return "";
            }
            int colon = json.indexOf(':', field + key.length());
            if (colon < 0) {
                return "";
            }
            int opening = json.indexOf('"', colon + 1);
            int closing = opening < 0 ? -1 : json.indexOf('"', opening + 1);
            if (opening < 0 || closing < 0) {
                return "";
            }
            return json.substring(opening + 1, closing).trim().toLowerCase();
        }
    }

    static final class CachedBodyRequestWrapper extends HttpServletRequestWrapper {
        private final byte[] body;

        CachedBodyRequestWrapper(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        @Override
        public ServletInputStream getInputStream() {
            java.io.ByteArrayInputStream input = new java.io.ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override
                public boolean isFinished() {
                    return input.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener readListener) {
                }

                @Override
                public int read() {
                    return input.read();
                }
            };
        }

        @Override
        public int getContentLength() {
            return body.length;
        }

        @Override
        public long getContentLengthLong() {
            return body.length;
        }

        @Override
        public java.io.BufferedReader getReader() {
            return new java.io.BufferedReader(new java.io.InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }
    }

    static final class AccountStateFilter extends OncePerRequestFilter {
        private final AppUserRepository users;
        private final ApiErrorWriter errors;

        AccountStateFilter(AppUserRepository users, ApiErrorWriter errors) {
            this.users = users;
            this.errors = errors;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
                throws ServletException, IOException {
            var authentication = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
                filterChain.doFilter(request, response);
                return;
            }
            long userId;
            try {
                userId = Long.parseLong(jwt.getSubject());
            } catch (NumberFormatException ex) {
                response.setHeader("WWW-Authenticate", "Bearer");
                errors.write(response, HttpStatus.UNAUTHORIZED, "Authentication is required", request.getRequestURI());
                return;
            }
            var user = users.findById(userId).orElse(null);
            int version = jwt.getClaim("ver") instanceof Number number ? number.intValue() : -1;
            if (user == null || !user.isActive() || user.getTokenVersion() != version) {
                response.setHeader("WWW-Authenticate", "Bearer");
                errors.write(response, HttpStatus.UNAUTHORIZED, "Authentication is required", request.getRequestURI());
                return;
            }
            if (user.isMustChangePassword() && !allowedWhilePasswordChangeRequired(request)) {
                errors.write(response, HttpStatus.FORBIDDEN, "Password change is required", request.getRequestURI());
                return;
            }
            filterChain.doFilter(request, response);
        }

        private static boolean allowedWhilePasswordChangeRequired(HttpServletRequest request) {
            String path = request.getRequestURI();
            if ("POST".equals(request.getMethod()) && "/api/v1/auth/change-password".equals(path)) {
                return true;
            }
            if ("POST".equals(request.getMethod()) && "/api/v1/auth/logout".equals(path)) {
                return true;
            }
            return "GET".equals(request.getMethod()) && "/api/v1/auth/csrf".equals(path);
        }
    }
}
