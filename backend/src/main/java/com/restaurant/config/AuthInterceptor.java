package com.restaurant.config;

import com.restaurant.domain.enums.UserRole;
import com.restaurant.domain.exception.AccessDeniedException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod()) || !(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        RequireRoles requireRoles = resolveRequireRoles(handlerMethod);
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (requireRoles == null) {
            if (authHeader != null && !authHeader.isBlank()) {
                parseBearerHeader(authHeader).ifPresent(parsed -> setAuthAttributes(request, parsed));
            }
            return true;
        }

        ParsedToken parsed = parseBearerHeader(authHeader)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Missing or malformed Authorization header. Expected: Bearer <userId>:<ROLE>"
                ));

        UserRole[] allowedRoles = requireRoles.value();
        if (allowedRoles.length > 0 && Arrays.stream(allowedRoles).noneMatch(role -> role == parsed.role())) {
            throw new AccessDeniedException(
                    "Role " + parsed.role() + " is not authorized to access this resource"
            );
        }

        setAuthAttributes(request, parsed);
        return true;
    }

    private RequireRoles resolveRequireRoles(HandlerMethod handlerMethod) {
        RequireRoles methodAnnotation = handlerMethod.getMethodAnnotation(RequireRoles.class);
        if (methodAnnotation != null) {
            return methodAnnotation;
        }
        return handlerMethod.getBeanType().getAnnotation(RequireRoles.class);
    }

    private Optional<ParsedToken> parseBearerHeader(String authHeader) {
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            return Optional.empty();
        }

        String rawToken = authHeader.substring(BEARER_PREFIX.length()).trim();
        String[] parts = rawToken.split(":", -1);
        if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            return Optional.empty();
        }

        try {
            UUID userId = UUID.fromString(parts[0].trim());
            UserRole role = UserRole.valueOf(parts[1].trim());
            return Optional.of(new ParsedToken(userId, role));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private void setAuthAttributes(HttpServletRequest request, ParsedToken parsed) {
        request.setAttribute(AuthContext.ATTR_USER_ID, parsed.userId());
        request.setAttribute(AuthContext.ATTR_USER_ROLE, parsed.role());
    }

    private record ParsedToken(UUID userId, UserRole role) {
    }
}
