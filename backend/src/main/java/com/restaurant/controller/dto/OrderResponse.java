package com.restaurant.controller.dto;

import com.restaurant.domain.enums.DeliveryZone;
import com.restaurant.domain.enums.DiscountType;
import com.restaurant.domain.enums.OrderChannel;
import com.restaurant.domain.enums.OrderStatus;
import com.restaurant.domain.enums.OrderType;
import com.restaurant.domain.enums.PaymentMethod;
import com.restaurant.domain.enums.PaymentStatus;
import com.restaurant.domain.model.DeliveryOrder;
import com.restaurant.domain.model.Order;
import com.restaurant.domain.model.OrderItem;
import com.restaurant.domain.model.Payment;
import com.restaurant.domain.model.PickupOrder;
import com.restaurant.domain.model.TableOrder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        String orderCode,
        OrderType orderType,
        OrderChannel channel,
        OrderStatus status,
        UUID customerId,
        String customerName,
        double subtotal,
        double deliveryFee,
        DiscountType discountType,
        double discountAmount,
        double finalTotal,
        double cancellationFee,
        boolean pointsCredited,
        int pointsRedeemed,
        String couponCode,
        DeliveryZone deliveryZone,
        String deliveryAddress,
        LocalDateTime estimatedDeliveryTime,
        UUID driverId,
        String driverName,
        UUID tableId,
        Integer tableNumber,
        String pickupCode,
        String totemId,
        LocalDateTime createdAt,
        List<OrderItemResponse> items,
        PaymentResponse payment,
        ReviewResponse review
) {
    public record OrderItemResponse(
            UUID id,
            UUID menuItemId,
            String menuItemName,
            int quantity,
            double unitPrice,
            double subtotal,
            String notes
    ) {
        public static OrderItemResponse from(OrderItem item) {
            return new OrderItemResponse(
                    item.getId(),
                    item.getMenuItem().getId(),
                    item.getMenuItem().getName(),
                    item.getQuantity(),
                    item.getUnitPrice(),
                    item.getSubtotal(),
                    item.getNotes()
            );
        }
    }

    public record PaymentResponse(
            UUID id,
            PaymentMethod method,
            PaymentStatus status,
            double amount,
            double refundedAmount,
            LocalDateTime paidAt
    ) {
        public static PaymentResponse from(Payment payment) {
            return new PaymentResponse(
                    payment.getId(),
                    payment.getMethod(),
                    payment.getStatus(),
                    payment.getAmount(),
                    payment.getRefundedAmount(),
                    payment.getPaidAt()
            );
        }
    }

    public static OrderResponse from(Order order) {
        UUID customerId = order.getCustomer() != null ? order.getCustomer().getId() : null;
        String customerName;
        if (order.getCustomer() != null) {
            customerName = order.getCustomer().getName();
        } else if (order.getChannel() == OrderChannel.TOTEM) {
            customerName = "Cliente Totem";
        } else {
            customerName = null;
        }

        String couponCode = order.getCoupon() != null ? order.getCoupon().getCode() : null;

        DeliveryZone deliveryZone = null;
        String deliveryAddress = null;
        LocalDateTime estimatedDeliveryTime = null;
        UUID driverId = null;
        String driverName = null;
        if (order instanceof DeliveryOrder delivery) {
            deliveryZone = delivery.getDeliveryZone();
            deliveryAddress = delivery.getDeliveryAddress();
            estimatedDeliveryTime = delivery.getEstimatedDeliveryTime();
            if (delivery.getDriver() != null) {
                driverId = delivery.getDriver().getId();
                driverName = delivery.getDriver().getName();
            }
        }

        UUID tableId = null;
        Integer tableNumber = null;
        if (order instanceof TableOrder tableOrder && tableOrder.getTable() != null) {
            tableId = tableOrder.getTable().getId();
            tableNumber = tableOrder.getTable().getNumber();
        }

        String pickupCode = null;
        String totemId = null;
        if (order instanceof PickupOrder pickup) {
            pickupCode = pickup.getPickupCode();
            totemId = pickup.getTotemId();
        }

        List<OrderItemResponse> itemResponses = order.getItems().stream()
                .map(OrderItemResponse::from)
                .toList();
        PaymentResponse paymentResponse = order.getPayment() != null
                ? PaymentResponse.from(order.getPayment())
                : null;
        ReviewResponse reviewResponse = order.getReview() != null
                ? ReviewResponse.from(order.getReview())
                : null;

        return new OrderResponse(
                order.getId(),
                order.getOrderCode(),
                order.getOrderType(),
                order.getChannel(),
                order.getStatus(),
                customerId,
                customerName,
                order.getSubtotal(),
                order.getDeliveryFee(),
                order.getDiscountType(),
                order.getDiscountAmount(),
                order.getFinalTotal(),
                order.getCancellationFee(),
                order.isPointsCredited(),
                order.getPointsRedeemed(),
                couponCode,
                deliveryZone,
                deliveryAddress,
                estimatedDeliveryTime,
                driverId,
                driverName,
                tableId,
                tableNumber,
                pickupCode,
                totemId,
                order.getCreatedAt(),
                itemResponses,
                paymentResponse,
                reviewResponse
        );
    }
}
