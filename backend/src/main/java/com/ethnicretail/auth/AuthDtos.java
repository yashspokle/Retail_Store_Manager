package com.ethnicretail.auth;

import com.ethnicretail.security.UserRole;
import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {}

    public record LoginRequest(
            @NotBlank(message = "Username is required") String username,
            @NotBlank(message = "Password is required") String password
    ) {}

    public record RefreshRequest(
            @NotBlank(message = "Refresh token is required") String refreshToken
    ) {}

    public record LogoutRequest(
            String refreshToken
    ) {}

    public record UserInfo(
            UUID id,
            UUID storeId,
            String username,
            String fullName,
            String email,
            UserRole role
    ) {
        public static UserInfo from(User u) {
            return new UserInfo(u.getId(), u.getStoreId(), u.getUsername(), u.getFullName(), u.getEmail(), u.getRole());
        }
    }

    public record AuthResponse(
            String accessToken,
            String refreshToken,
            long expiresInMs,
            UserInfo user
    ) {}
}
