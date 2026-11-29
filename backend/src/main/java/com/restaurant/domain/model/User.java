package com.restaurant.domain.model;

import com.restaurant.domain.enums.UserRole;
import com.restaurant.domain.exception.InvalidDataException;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;

import java.util.UUID;

@Entity
@jakarta.persistence.Table(name = "users")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "role", discriminatorType = DiscriminatorType.STRING)
public abstract class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    protected User() {
    }

    protected User(String name, String email, String password) {
        if (isBlank(name)) {
            throw new InvalidDataException("Name is required");
        }
        if (isBlank(email) || !email.contains("@")) {
            throw new InvalidDataException("A valid email is required");
        }
        if (isBlank(password)) {
            throw new InvalidDataException("Password is required");
        }
        this.name = name.trim();
        this.email = email.trim().toLowerCase();
        this.password = password;
    }

    public boolean authenticate(String rawPassword) {
        return rawPassword != null && password.equals(rawPassword);
    }

    public abstract UserRole getRole();

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    protected static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
