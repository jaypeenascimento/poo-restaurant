package com.restaurant.domain.model;

import com.restaurant.domain.enums.MenuCategory;
import com.restaurant.domain.exception.InvalidDataException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.util.UUID;

@Entity
@jakarta.persistence.Table(name = "menu_items")
public class MenuItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(length = 500)
    private String description;

    private double price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MenuCategory category;

    private boolean available;

    protected MenuItem() {
    }

    public MenuItem(String name, String description, Double price, MenuCategory category, Boolean available) {
        applyDetails(name, description, price, category);
        this.available = available == null || available;
    }

    public void update(String name, String description, Double price, MenuCategory category) {
        applyDetails(name, description, price, category);
    }

    private void applyDetails(String name, String description, Double price, MenuCategory category) {
        if (name == null || name.isBlank()) {
            throw new InvalidDataException("Menu item name is required");
        }
        if (price == null || price <= 0) {
            throw new InvalidDataException("Menu item price must be greater than zero");
        }
        if (category == null) {
            throw new InvalidDataException("Menu item category is required");
        }
        this.name = name.trim();
        this.description = description;
        this.price = Money.round(price);
        this.category = category;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public double getPrice() {
        return price;
    }

    public MenuCategory getCategory() {
        return category;
    }

    public boolean isAvailable() {
        return available;
    }
}
