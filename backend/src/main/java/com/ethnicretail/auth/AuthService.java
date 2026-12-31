package com.ethnicretail.auth;

import com.ethnicretail.audit.AuditService;
import com.ethnicretail.auth.AuthDtos.AuthResponse;
import com.ethnicretail.auth.AuthDtos.LoginRequest;
import com.ethnicretail.auth.AuthDtos.RefreshRequest;
import com.ethnicretail.auth.AuthDtos.UserInfo;
import com.ethnicretail.common.ApiException;
import com.ethnicretail.security.CustomUserDetailsService;
import com.ethnicretail.security.JwtProperties;
import com.ethnicretail.security.JwtTokenProvider;
import com.ethnicretail.security.SecurityUtils;
import com.ethnicretail.security.UserPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final UserSessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final JwtProperties jwtProperties;
    private final CustomUserDetailsService userDetailsService;
    private final AuditService auditService;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(UserRepository userRepository,
                       UserSessionRepository sessionRepository,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider tokenProvider,
                       JwtProperties jwtProperties,
                       CustomUserDetailsService userDetailsService,
                       AuditService auditService) {
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.jwtProperties = jwtProperties;
        this.userDetailsService = userDetailsService;
        this.auditService = auditService;
    }

    @Transactional
    public AuthResponse login(LoginRequest request, String ipAddress, String userAgent) {
        User user = userRepository.findByUsernameIgnoreCase(request.username().trim())
                .orElse(null);

        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            auditService.recordAuthAttempt(
                    user != null ? user.getStoreId() : null,
                    user != null ? user.getId() : null,
                    request.username(),
                    "LOGIN_FAILED",
                    false,
                    ipAddress,
                    "Invalid credentials"
            );
            throw ApiException.unauthorized("Invalid username or password.");
        }

        if (!user.isActive()) {
            auditService.recordAuthAttempt(user.getStoreId(), user.getId(), user.getUsername(),
                    "LOGIN_BLOCKED_INACTIVE", false, ipAddress, "Account deactivated");
            throw ApiException.unauthorized("Account is deactivated. Contact store owner.");
        }

        OffsetDateTime now = OffsetDateTime.now();
        user.setLastLoginAt(now);
        userRepository.save(user);

        UserPrincipal principal = userDetailsService.toPrincipal(user);
        String accessToken = tokenProvider.generateAccessToken(principal);
        String rawRefreshToken = createSession(user.getId(), ipAddress, userAgent, now);

        auditService.recordAuthAttempt(user.getStoreId(), user.getId(), user.getUsername(),
                "LOGIN_SUCCESS", true, ipAddress, "Role=" + user.getRole());

        return new AuthResponse(
                accessToken,
                rawRefreshToken,
                jwtProperties.accessTokenExpirationMs(),
                UserInfo.from(user)
        );
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request, String ipAddress, String userAgent) {
        String tokenHash = sha256Hex(request.refreshToken());
        UserSession session = sessionRepository.findByRefreshTokenHash(tokenHash)
                .orElseThrow(() -> ApiException.unauthorized("Invalid refresh token."));

        OffsetDateTime now = OffsetDateTime.now();
        if (session.isRevoked() || session.getExpiresAt().isBefore(now)) {
            throw ApiException.unauthorized("Refresh session has expired or been revoked.");
        }

        User user = userRepository.findById(session.getUserId())
                .orElseThrow(() -> ApiException.unauthorized("User no longer exists."));
        if (!user.isActive()) {
            throw ApiException.unauthorized("User account is inactive.");
        }

        // Rotate refresh token
        session.setRevoked(true);
        session.setRevokedAt(now);
        sessionRepository.save(session);

        UserPrincipal principal = userDetailsService.toPrincipal(user);
        String accessToken = tokenProvider.generateAccessToken(principal);
        String newRefreshToken = createSession(user.getId(), ipAddress, userAgent, now);

        return new AuthResponse(
                accessToken,
                newRefreshToken,
                jwtProperties.accessTokenExpirationMs(),
                UserInfo.from(user)
        );
    }

    @Transactional
    public void logout(String refreshToken, String ipAddress) {
        OffsetDateTime now = OffsetDateTime.now();
        if (refreshToken != null && !refreshToken.isBlank()) {
            String tokenHash = sha256Hex(refreshToken);
            sessionRepository.findByRefreshTokenHash(tokenHash).ifPresent(session -> {
                session.setRevoked(true);
                session.setRevokedAt(now);
                sessionRepository.save(session);
            });
        }
        try {
            UserPrincipal principal = SecurityUtils.currentUser();
            auditService.recordAuthAttempt(principal.getStoreId(), principal.getUserId(),
                    principal.getUsername(), "LOGOUT", true, ipAddress, "Session logged out");
        } catch (ApiException ignored) {
            // Logout may be called without a valid access token if refresh token was passed
        }
    }

    @Transactional(readOnly = true)
    public UserInfo currentProfile() {
        User user = userRepository.findById(SecurityUtils.currentUserId())
                .orElseThrow(() -> ApiException.notFound("User not found"));
        return UserInfo.from(user);
    }

    private String createSession(UUID userId, String ipAddress, String userAgent, OffsetDateTime now) {
        byte[] randomBytes = new byte[48];
        secureRandom.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        UserSession session = new UserSession();
        session.setId(UUID.randomUUID());
        session.setUserId(userId);
        session.setRefreshTokenHash(sha256Hex(rawToken));
        session.setExpiresAt(now.plusSeconds(jwtProperties.refreshTokenExpirationMs() / 1000));
        session.setRevoked(false);
        session.setIpAddress(ipAddress);
        session.setUserAgent(userAgent != null && userAgent.length() > 255 ? userAgent.substring(0, 255) : userAgent);
        session.setCreatedAt(now);
        sessionRepository.save(session);
        return rawToken;
    }

    private String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }
}
