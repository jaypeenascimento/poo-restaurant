package com.restaurant.domain.exception;

public class TableUnavailableException extends RuntimeException {

    public TableUnavailableException(String message) {
        super(message);
    }
}
