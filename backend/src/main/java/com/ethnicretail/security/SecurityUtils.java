package com.ethnicretail.security;

import com.ethnicretail.common.ApiException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static UserPrincipal currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UserPrincipal principal)) {
            throw ApiException.unauthorized("User is not authenticated");
        }
        return principal;
    }

    public static UUID currentStoreId() {
        return currentUser().getStoreId();
    }

    public static UUID currentUserId() {
        return currentUser().getUserId();
    }

    public static boolean hasRole(UserRole role) {
        return currentUser().getRole() == role;
    }
}
