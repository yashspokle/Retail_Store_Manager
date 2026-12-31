package com.ethnicretail.auth;

import com.ethnicretail.security.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.UUID;

public final class UserDtos {

    private UserDtos() {}

    public record EmployeeDto(
            UUID id,
            String username,
            String fullName,
            String email,
            String phone,
            UserRole role,
            boolean active,
            OffsetDateTime lastLoginAt,
            OffsetDateTime createdAt
    ) {
        public static EmployeeDto from(User u) {
            return new EmployeeDto(
                    u.getId(),
                    u.getUsername(),
                    u.getFullName(),
                    u.getEmail(),
                    u.getPhone(),
                    u.getRole(),
                    u.isActive(),
                    u.getLastLoginAt(),
                    u.getCreatedAt()
            );
        }
    }

    public record CreateEmployeeRequest(
            @NotBlank @Size(min = 3, max = 80) String username,
            @NotBlank @Size(max = 150) String fullName,
            @Email @Size(max = 150) String email,
            @Size(max = 30) String phone,
            @NotBlank @Size(min = 6, max = 100) String password,
            @NotNull UserRole role
    ) {}

    public record UpdateEmployeeRequest(
            @NotBlank @Size(max = 150) String fullName,
            @Email @Size(max = 150) String email,
            @Size(max = 30) String phone,
            @NotNull UserRole role,
            @Size(min = 6, max = 100) String newPassword
    ) {}

    public record UpdateStatusRequest(boolean active) {}
}
