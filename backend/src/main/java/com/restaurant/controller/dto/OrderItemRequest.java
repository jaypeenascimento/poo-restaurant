package com.restaurant.controller.dto;

import java.util.UUID;

public record OrderItemRequest(
        UUID menuItemId,
        Integer quantity,
        String notes
) {
}
