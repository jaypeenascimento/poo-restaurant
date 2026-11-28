package com.restaurant.config;

import com.restaurant.domain.enums.UserRole;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

public final class AuthContext {

    public static final String ATTR_USER_ID = "auth.userId";
    public static final String ATTR_USER_ROLE = "auth.userRole";

    private AuthContext() {
    }

    public static Optional<UUID> findUserId(HttpServletRequest request) {
        Object value = request.getAttribute(ATTR_USER_ID);
        return value instanceof UUID userId ? Optional.of(userId) : Optional.empty();
    }

    public static Optional<UserRole> findUserRole(HttpServletRequest request) {
        Object value = request.getAttribute(ATTR_USER_ROLE);
        return value instanceof UserRole role ? Optional.of(role) : Optional.empty();
    }

    public static UUID requireUserId(HttpServletRequest request) {
        return findUserId(request)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required"));
    }

    public static UserRole requireUserRole(HttpServletRequest request) {
        return findUserRole(request)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required"));
    }

    public static boolean isAuthenticated(HttpServletRequest request) {
        return findUserId(request).isPresent() && findUserRole(request).isPresent();
    }
}
