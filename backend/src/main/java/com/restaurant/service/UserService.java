package com.restaurant.service;

import com.restaurant.controller.dto.Dtos.AuthResponse;
import com.restaurant.controller.dto.Dtos.LoginRequest;
import com.restaurant.controller.dto.Dtos.RegisterRequest;
import com.restaurant.controller.dto.Dtos.UserResponse;
import com.restaurant.domain.exception.AccessDeniedException;
import com.restaurant.domain.exception.InvalidDataException;
import com.restaurant.domain.exception.ResourceNotFoundException;
import com.restaurant.domain.model.Customer;
import com.restaurant.domain.model.Employee;
import com.restaurant.domain.model.Manager;
import com.restaurant.domain.model.User;
import com.restaurant.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class UserService {

    private final UserRepository users;

    public UserService(UserRepository users) {
        this.users = users;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        Customer customer = new Customer(request.name(), request.email(), request.password(), request.phone());
        if (users.existsByEmail(customer.getEmail())) {
            throw new InvalidDataException("Email already registered");
        }
        return AuthResponse.from(users.save(customer));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String email = request.email() == null ? "" : request.email().trim().toLowerCase();
        User user = users.findByEmail(email)
                .filter(u -> u.authenticate(request.password()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        return AuthResponse.from(user);
    }

    @Transactional(readOnly = true)
    public UserResponse me(UUID userId) {
        return UserResponse.from(users.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found")));
    }

    /** The token role is client-controlled, so domain actions re-check the persisted user type. */
    @Transactional(readOnly = true)
    public Manager requireManager(UUID userId) {
        User user = users.findById(userId).orElseThrow(() -> new AccessDeniedException("Unknown user"));
        if (user instanceof Manager manager) {
            return manager;
        }
        throw new AccessDeniedException("Manager profile required");
    }

    @Transactional(readOnly = true)
    public Employee requireEmployee(UUID userId) {
        User user = users.findById(userId).orElseThrow(() -> new AccessDeniedException("Unknown user"));
        if (user instanceof Employee employee) {
            return employee;
        }
        throw new AccessDeniedException("Employee profile required");
    }
}
