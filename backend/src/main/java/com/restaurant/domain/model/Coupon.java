package com.restaurant.domain.model;

import com.restaurant.domain.exception.InvalidCouponException;
import com.restaurant.domain.exception.InvalidDataException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@jakarta.persistence.Table(name = "coupons")
public class Coupon {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private String code;

    private double discountPercentage;
    private double minOrderValue;
    private LocalDateTime validUntil;
    private int maxUses;
    private int currentUses;
    private boolean active;

    protected Coupon() {
    }

    public Coupon(String code, Double discountPercentage, Double minOrderValue,
                  LocalDateTime validUntil, Integer maxUses) {
        if (code == null || code.isBlank()) {
            throw new InvalidDataException("Coupon code is required");
        }
        if (discountPercentage == null || discountPercentage <= 0 || discountPercentage > 100) {
            throw new InvalidDataException("Discount percentage must be between 0 (exclusive) and 100");
        }
        if (minOrderValue == null || minOrderValue < 0) {
            throw new InvalidDataException("Minimum order value cannot be negative");
        }
        if (validUntil == null) {
            throw new InvalidDataException("Coupon expiration date is required");
        }
        if (maxUses == null || maxUses <= 0) {
            throw new InvalidDataException("Max uses must be greater than zero");
        }
        this.code = code.trim().toUpperCase();
        this.discountPercentage = discountPercentage;
        this.minOrderValue = minOrderValue;
        this.validUntil = validUntil;
        this.maxUses = maxUses;
        this.currentUses = 0;
        this.active = true;
    }

    /** RN08: throws a descriptive InvalidCouponException when the coupon cannot be used. */
    public void validateFor(double subtotal, LocalDateTime now) {
        if (!active) {
            throw new InvalidCouponException("Coupon is inactive");
        }
        if (now.isAfter(validUntil)) {
            throw new InvalidCouponException("Coupon has expired");
        }
        if (currentUses >= maxUses) {
            throw new InvalidCouponException("Coupon usage limit reached");
        }
        if (subtotal < minOrderValue) {
            throw new InvalidCouponException("Order subtotal is below the coupon minimum value");
        }
    }

    public boolean isValid(double subtotal, LocalDateTime now) {
        try {
            validateFor(subtotal, now);
            return true;
        } catch (InvalidCouponException e) {
            return false;
        }
    }

    public boolean isValid(double subtotal) {
        return isValid(subtotal, LocalDateTime.now());
    }

    public void incrementUsage() {
        if (currentUses >= maxUses) {
            throw new InvalidCouponException("Coupon usage limit reached");
        }
        currentUses++;
    }

    public void deactivate() {
        this.active = false;
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public double getDiscountPercentage() {
        return discountPercentage;
    }

    public double getMinOrderValue() {
        return minOrderValue;
    }

    public LocalDateTime getValidUntil() {
        return validUntil;
    }

    public int getMaxUses() {
        return maxUses;
    }

    public int getCurrentUses() {
        return currentUses;
    }

    public boolean isActive() {
        return active;
    }
}
