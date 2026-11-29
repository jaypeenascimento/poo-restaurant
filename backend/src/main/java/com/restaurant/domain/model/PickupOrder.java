package com.restaurant.domain.model;

import com.restaurant.domain.enums.OrderChannel;
import com.restaurant.domain.enums.OrderStatus;
import com.restaurant.domain.enums.OrderType;
import com.restaurant.domain.enums.PaymentMethod;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

@Entity
@DiscriminatorValue("PICKUP")
public class PickupOrder extends Order {

    private static final SecureRandom RANDOM = new SecureRandom();

    private String pickupCode;

    private String totemId;

    protected PickupOrder() {
    }

    public PickupOrder(OrderChannel channel, Customer customer, PaymentMethod method,
                       String totemId, LocalDateTime now) {
        super(channel, customer, method, now);
        this.totemId = totemId;
        this.pickupCode = "P-" + (100 + RANDOM.nextInt(900));
    }

    @Override
    public OrderType getOrderType() {
        return OrderType.PICKUP;
    }

    @Override
    public double calculateDeliveryFee() {
        return 0.0;
    }

    @Override
    public double calculateCancellationFee(LocalDateTime now) {
        return standardCancellationFee();
    }

    @Override
    public void validateTransition(OrderStatus next) {
        Set<OrderStatus> allowed = switch (getStatus()) {
            case CREATED -> EnumSet.of(OrderStatus.ACCEPTED, OrderStatus.CANCELLED);
            case ACCEPTED -> EnumSet.of(OrderStatus.PREPARING, OrderStatus.CANCELLED);
            case PREPARING -> EnumSet.of(OrderStatus.READY, OrderStatus.CANCELLED);
            case READY -> EnumSet.of(OrderStatus.COMPLETED, OrderStatus.CANCELLED);
            default -> none();
        };
        ensureAllowed(next, allowed);
    }

    public String getPickupCode() {
        return pickupCode;
    }

    public String getTotemId() {
        return totemId;
    }
}
