package com.restaurant.domain.model;

import com.restaurant.domain.enums.OrderStatus;
import com.restaurant.domain.exception.InvalidDataException;
import com.restaurant.domain.exception.ReviewNotAllowedException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@jakarta.persistence.Table(name = "reviews")
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private int rating;

    @Column(length = 1000)
    private String comment;

    private LocalDateTime createdAt;

    @OneToOne(optional = false)
    @JoinColumn(name = "order_id", unique = true)
    private Order order;

    @ManyToOne(optional = false)
    private Customer customer;

    protected Review() {
    }

    public Review(Order order, Customer customer, Integer rating, String comment, LocalDateTime now) {
        validateOrderForReview(order);
        if (rating == null || rating < 1 || rating > 5) {
            throw new InvalidDataException("Rating must be between 1 and 5");
        }
        if (customer == null) {
            throw new InvalidDataException("Review requires a customer");
        }
        this.order = order;
        this.customer = customer;
        this.rating = rating;
        this.comment = comment;
        this.createdAt = now;
        order.attachReview(this);
    }

    /** RN06: only COMPLETED orders, and only once. */
    public static void validateOrderForReview(Order order) {
        if (order.getStatus() != OrderStatus.COMPLETED) {
            throw new ReviewNotAllowedException("Only completed orders can be reviewed");
        }
        if (order.getReview() != null) {
            throw new ReviewNotAllowedException("This order has already been reviewed");
        }
    }

    public UUID getId() {
        return id;
    }

    public int getRating() {
        return rating;
    }

    public String getComment() {
        return comment;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public Order getOrder() {
        return order;
    }

    public Customer getCustomer() {
        return customer;
    }
}
