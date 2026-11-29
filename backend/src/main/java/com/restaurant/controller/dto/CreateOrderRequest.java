package com.restaurant.controller.dto;

import com.restaurant.domain.enums.DeliveryZone;
import com.restaurant.domain.enums.OrderChannel;
import com.restaurant.domain.enums.OrderType;
import com.restaurant.domain.enums.PaymentMethod;

import java.util.List;
import java.util.UUID;

public record CreateOrderRequest(
        OrderType orderType,
        OrderChannel channel,
        PaymentMethod paymentMethod,
        List<OrderItemRequest> items,
        DeliveryZone deliveryZone,
        String deliveryAddress,
        UUID tableId,
        Integer tableNumber,
        String totemId,
        String couponCode,
        Integer pointsToRedeem
) {
}
