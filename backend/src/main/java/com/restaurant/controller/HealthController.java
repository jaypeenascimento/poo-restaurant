package com.restaurant.controller;

import com.restaurant.config.AuthContext;
import com.restaurant.config.RequireRoles;
import com.restaurant.domain.enums.UserRole;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/health")
public class HealthController {

    @GetMapping
    public Map<String, Object> health(HttpServletRequest request) {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("status", "UP");
        AuthContext.findUserId(request).ifPresent(userId -> response.put("userId", userId.toString()));
        AuthContext.findUserRole(request).ifPresent(role -> response.put("role", role.name()));
        return response;
    }

    @GetMapping("/authenticated")
    @RequireRoles({})
    public Map<String, Object> authenticatedHealth(HttpServletRequest request) {
        return Map.of(
                "status", "UP",
                "userId", AuthContext.requireUserId(request).toString(),
                "role", AuthContext.requireUserRole(request).name()
        );
    }

    @GetMapping("/manager")
    @RequireRoles({UserRole.MANAGER})
    public Map<String, Object> managerHealth(HttpServletRequest request) {
        return Map.of(
                "status", "UP",
                "userId", AuthContext.requireUserId(request).toString(),
                "role", AuthContext.requireUserRole(request).name()
        );
    }
}
