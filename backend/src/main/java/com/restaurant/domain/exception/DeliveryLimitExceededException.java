package com.restaurant.domain.exception;

public class DeliveryLimitExceededException extends RuntimeException {

    public DeliveryLimitExceededException(String message) {
        super(message);
    }
}
