package com.restaurant.controller.dto;

import com.restaurant.domain.model.Review;

import java.time.LocalDateTime;
import java.util.UUID;

public record ReviewResponse(
        UUID id,
        UUID orderId,
        int rating,
        String comment,
        LocalDateTime createdAt
) {
    public static ReviewResponse from(Review review) {
        return new ReviewResponse(
                review.getId(),
                review.getOrder().getId(),
                review.getRating(),
                review.getComment(),
                review.getCreatedAt()
        );
    }
}
