package com.restaurant.domain.model;

public final class Money {

    private Money() {
    }

    public static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
