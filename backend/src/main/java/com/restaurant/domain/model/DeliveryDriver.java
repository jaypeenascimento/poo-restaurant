package com.restaurant.domain.model;

import com.restaurant.domain.enums.OrderStatus;
import com.restaurant.domain.enums.UserRole;
import com.restaurant.domain.exception.DeliveryLimitExceededException;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

@Entity
@DiscriminatorValue("DELIVERY_DRIVER")
public class DeliveryDriver extends User {

    public static final int MAX_CONCURRENT_DELIVERIES = 3;

    private Integer activeDeliveries;

    protected DeliveryDriver() {
    }

    public DeliveryDriver(String name, String email, String password) {
        super(name, email, password);
        this.activeDeliveries = 0;
    }

    public boolean canAcceptDelivery() {
        return getActiveDeliveries() < MAX_CONCURRENT_DELIVERIES;
    }

    /** RN05: validates the order transition first, then the concurrent delivery limit. */
    public void assignOrder(DeliveryOrder order) {
        order.validateTransition(OrderStatus.OUT_FOR_DELIVERY);
        if (!canAcceptDelivery()) {
            throw new DeliveryLimitExceededException(
                    "Driver already has " + MAX_CONCURRENT_DELIVERIES + " active deliveries");
        }
        order.startDelivery(this);
        this.activeDeliveries = getActiveDeliveries() + 1;
    }

    public void releaseDeliverySlot() {
        if (getActiveDeliveries() > 0) {
            this.activeDeliveries = getActiveDeliveries() - 1;
        }
    }

    public int getActiveDeliveries() {
        return activeDeliveries == null ? 0 : activeDeliveries;
    }

    @Override
    public UserRole getRole() {
        return UserRole.DELIVERY_DRIVER;
    }
}
