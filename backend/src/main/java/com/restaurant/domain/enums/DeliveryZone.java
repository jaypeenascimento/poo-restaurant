package com.restaurant.domain.enums;

public enum DeliveryZone {
    CENTRO(5.0),
    ZONA_SUL(10.0),
    ZONA_NORTE(20.0);

    private final double fee;

    DeliveryZone(double fee) {
        this.fee = fee;
    }

    public double getFee() {
        return fee;
    }
}
