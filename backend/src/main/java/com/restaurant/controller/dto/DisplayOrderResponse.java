package com.restaurant.controller.dto;

import com.restaurant.domain.enums.OrderStatus;
import com.restaurant.domain.enums.OrderType;
import com.restaurant.domain.model.Order;
import com.restaurant.domain.model.PickupOrder;

import java.util.UUID;

public record DisplayOrderResponse(
        UUID id,
        String orderCode,
        String pickupCode,
        OrderType orderType,
        String customerName,
        OrderStatus status
) {
    public static DisplayOrderResponse from(Order order) {
        String customerName = order.getCustomer() != null
                ? order.getCustomer().getName()
                : "Cliente Totem";
        String pickupCode = order instanceof PickupOrder pickup ? pickup.getPickupCode() : null;
        return new DisplayOrderResponse(
                order.getId(),
                order.getOrderCode(),
                pickupCode,
                order.getOrderType(),
                customerName,
                order.getStatus()
        );
    }
}
