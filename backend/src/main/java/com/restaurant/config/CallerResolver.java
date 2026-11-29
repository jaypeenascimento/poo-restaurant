package com.restaurant.config;

import com.restaurant.domain.enums.UserRole;
import com.restaurant.domain.exception.AccessDeniedException;
import jakarta.servlet.http.HttpServletRequest;

import java.util.UUID;

/**
 * Reads "Authorization: Bearer <userId>:<ROLE>" so services know WHO is calling.
 * If your AuthInterceptor already exposes the caller (e.g. a request attribute), swap the body of
 * {@link #resolve(HttpServletRequest)} and nothing else has to change.
 */
public final class CallerResolver {

    public record Caller(UUID id, UserRole role) {
    }

    private CallerResolver() {
    }

    public static Caller resolve(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new AccessDeniedException("Missing or invalid Authorization header");
        }
        String[] parts = header.substring("Bearer ".length()).trim().split(":");
        if (parts.length != 2) {
            throw new AccessDeniedException("Malformed token");
        }
        try {
            return new Caller(UUID.fromString(parts[0]), UserRole.valueOf(parts[1]));
        } catch (IllegalArgumentException e) {
            throw new AccessDeniedException("Malformed token");
        }
    }
}
