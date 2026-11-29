package com.restaurant.domain.model;

import com.restaurant.domain.enums.DeliveryZone;
import com.restaurant.domain.enums.OrderChannel;
import com.restaurant.domain.enums.OrderStatus;
import com.restaurant.domain.enums.OrderType;
import com.restaurant.domain.enums.PaymentMethod;
import com.restaurant.domain.exception.InvalidDataException;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.ManyToOne;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

@Entity
@DiscriminatorValue("DELIVERY")
public class DeliveryOrder extends Order {

    public static final int ESTIMATED_DELIVERY_MINUTES = 45;

    private String deliveryAddress;

    @Enumerated(EnumType.STRING)
    private DeliveryZone deliveryZone;

    private LocalDateTime estimatedDeliveryTime;

    @ManyToOne
    private DeliveryDriver driver;

    protected DeliveryOrder() {
    }

    public DeliveryOrder(OrderChannel channel, Customer customer, PaymentMethod method,
                         DeliveryZone zone, String deliveryAddress, LocalDateTime now) {
        super(channel, customer, method, now);
        if (zone == null) {
            throw new InvalidDataException("Delivery zone is required for delivery orders");
        }
        this.deliveryZone = zone;
        this.deliveryAddress = deliveryAddress;
        this.estimatedDeliveryTime = now.plusMinutes(ESTIMATED_DELIVERY_MINUTES);
    }

    /** RN02: fixed fee by zone. */
    @Override
    public OrderType getOrderType() {
        return OrderType.DELIVERY;
    }

    @Override
    public double calculateDeliveryFee() {
        return deliveryZone == null ? 0.0 : deliveryZone.getFee();
    }

    /** RN04: no penalty (full refund) once the estimated delivery time has passed; otherwise RN03. */
    @Override
    public double calculateCancellationFee(LocalDateTime now) {
        if (estimatedDeliveryTime != null && now.isAfter(estimatedDeliveryTime)) {
            return 0.0;
        }
        return standardCancellationFee();
    }

    @Override
    public void validateTransition(OrderStatus next) {
        Set<OrderStatus> allowed = switch (getStatus()) {
            case CREATED -> EnumSet.of(OrderStatus.ACCEPTED, OrderStatus.CANCELLED);
            case ACCEPTED -> EnumSet.of(OrderStatus.PREPARING, OrderStatus.CANCELLED);
            case PREPARING -> EnumSet.of(OrderStatus.READY, OrderStatus.CANCELLED);
            case READY -> EnumSet.of(OrderStatus.OUT_FOR_DELIVERY, OrderStatus.CANCELLED);
            case OUT_FOR_DELIVERY -> EnumSet.of(OrderStatus.COMPLETED, OrderStatus.DELIVERY_FAILED, OrderStatus.CANCELLED);
            case DELIVERY_FAILED -> EnumSet.of(OrderStatus.OUT_FOR_DELIVERY, OrderStatus.CANCELLED);
            default -> none();
        };
        ensureAllowed(next, allowed);
    }

    /** Called by DeliveryDriver.assignOrder (RN05). */
    void startDelivery(DeliveryDriver newDriver) {
        validateTransition(OrderStatus.OUT_FOR_DELIVERY);
        this.driver = newDriver;
        changeStatus(OrderStatus.OUT_FOR_DELIVERY);
    }

    @Override
    protected void onStatusChanged(OrderStatus next) {
        if (driver == null) {
            return;
        }
        if (next == OrderStatus.DELIVERY_FAILED) {
            driver.releaseDeliverySlot();
            this.driver = null;
        } else if (next == OrderStatus.COMPLETED || next == OrderStatus.CANCELLED) {
            driver.releaseDeliverySlot();
        }
    }

    public boolean isAssignedTo(java.util.UUID driverId) {
        return driver != null && driver.getId() != null && driver.getId().equals(driverId);
    }

    public String getDeliveryAddress() {
        return deliveryAddress;
    }

    public DeliveryZone getDeliveryZone() {
        return deliveryZone;
    }

    public LocalDateTime getEstimatedDeliveryTime() {
        return estimatedDeliveryTime;
    }

    public DeliveryDriver getDriver() {
        return driver;
    }
}
