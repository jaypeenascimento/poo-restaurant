package com.restaurant.controller;

import com.restaurant.config.CallerResolver;
import com.restaurant.config.RequireRoles;
import com.restaurant.controller.dto.Dtos.AuthResponse;
import com.restaurant.controller.dto.Dtos.LoginRequest;
import com.restaurant.controller.dto.Dtos.RegisterRequest;
import com.restaurant.controller.dto.Dtos.UserResponse;
import com.restaurant.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@RequestBody RegisterRequest request) {
        return userService.register(request);
    }

    @PostMapping("/auth/login")
    public AuthResponse login(@RequestBody LoginRequest request) {
        return userService.login(request);
    }

    @GetMapping("/users/me")
    @RequireRoles({})
    public UserResponse me(HttpServletRequest request) {
        return userService.me(CallerResolver.resolve(request).id());
    }
}
