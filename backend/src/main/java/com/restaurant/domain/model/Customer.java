package com.restaurant.domain.model;

import com.restaurant.domain.enums.UserRole;
import com.restaurant.domain.exception.InvalidDataException;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

@Entity
@DiscriminatorValue("CUSTOMER")
public class Customer extends User {

    private String phone;

    private Integer loyaltyPoints;

    protected Customer() {
    }

    public Customer(String name, String email, String password, String phone) {
        super(name, email, password);
        this.phone = (phone == null || phone.isBlank()) ? null : phone.trim();
        this.loyaltyPoints = 0;
    }

    /** 1 point per R$ 10,00 spent (RN07). */
    public void addPoints(double orderTotal) {
        if (orderTotal < 0) {
            throw new InvalidDataException("Order total cannot be negative");
        }
        this.loyaltyPoints = getLoyaltyPoints() + (int) Math.floor(orderTotal / 10.0);
    }

    public void redeemPoints(int points) {
        if (points <= 0) {
            throw new InvalidDataException("Points to redeem must be greater than zero");
        }
        if (points > getLoyaltyPoints()) {
            throw new InvalidDataException("Insufficient loyalty points");
        }
        this.loyaltyPoints = getLoyaltyPoints() - points;
    }

    public int getLoyaltyPoints() {
        return loyaltyPoints == null ? 0 : loyaltyPoints;
    }

    public String getPhone() {
        return phone;
    }

    @Override
    public UserRole getRole() {
        return UserRole.CUSTOMER;
    }
}
