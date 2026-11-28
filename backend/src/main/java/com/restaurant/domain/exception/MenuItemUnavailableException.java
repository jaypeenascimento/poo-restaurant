package com.restaurant.domain.exception;

public class MenuItemUnavailableException extends RuntimeException {

    public MenuItemUnavailableException(String message) {
        super(message);
    }
}
