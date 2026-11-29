package com.restaurant.domain.model;

import com.restaurant.domain.exception.InvalidDataException;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.util.UUID;

@Entity
@jakarta.persistence.Table(name = "order_items")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "order_id")
    private Order order;

    @ManyToOne(optional = false)
    private MenuItem menuItem;

    private int quantity;

    /** Price snapshot taken at purchase time. */
    private double unitPrice;

    private String notes;

    protected OrderItem() {
    }

    OrderItem(Order order, MenuItem menuItem, int quantity, String notes) {
        if (quantity <= 0) {
            throw new InvalidDataException("Item quantity must be greater than zero");
        }
        this.order = order;
        this.menuItem = menuItem;
        this.quantity = quantity;
        this.unitPrice = menuItem.getPrice();
        this.notes = notes;
    }

    public double getSubtotal() {
        return Money.round(unitPrice * quantity);
    }

    public UUID getId() {
        return id;
    }

    public MenuItem getMenuItem() {
        return menuItem;
    }

    public int getQuantity() {
        return quantity;
    }

    public double getUnitPrice() {
        return unitPrice;
    }

    public String getNotes() {
        return notes;
    }
}
