package com.restaurant.controller;

import com.restaurant.controller.dto.ErrorResponse;
import com.restaurant.domain.exception.AccessDeniedException;
import com.restaurant.domain.exception.DeliveryLimitExceededException;
import com.restaurant.domain.exception.InvalidCouponException;
import com.restaurant.domain.exception.InvalidDataException;
import com.restaurant.domain.exception.InvalidPaymentException;
import com.restaurant.domain.exception.InvalidStateTransitionException;
import com.restaurant.domain.exception.MenuItemUnavailableException;
import com.restaurant.domain.exception.ResourceNotFoundException;
import com.restaurant.domain.exception.ReviewNotAllowedException;
import com.restaurant.domain.exception.TableUnavailableException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler({
            InvalidDataException.class,
            InvalidPaymentException.class,
            InvalidCouponException.class,
            InvalidStateTransitionException.class,
            ReviewNotAllowedException.class,
            DeliveryLimitExceededException.class
    })
    public ResponseEntity<ErrorResponse> handleBadRequestExceptions(RuntimeException ex) {
        return buildResponse(ex.getClass().getSimpleName(), ex.getMessage(), HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex) {
        return buildResponse(ex.getClass().getSimpleName(), ex.getMessage(), HttpStatus.FORBIDDEN);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleResourceNotFound(ResourceNotFoundException ex) {
        return buildResponse(ex.getClass().getSimpleName(), ex.getMessage(), HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler({
            MenuItemUnavailableException.class,
            TableUnavailableException.class
    })
    public ResponseEntity<ErrorResponse> handleConflictExceptions(RuntimeException ex) {
        return buildResponse(ex.getClass().getSimpleName(), ex.getMessage(), HttpStatus.CONFLICT);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleResponseStatus(ResponseStatusException ex) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        String errorName = status != null ? status.getReasonPhrase().replace(" ", "") : "HttpError";
        String message = ex.getReason() != null ? ex.getReason() : ex.getMessage();
        return ResponseEntity.status(ex.getStatusCode())
                .body(ErrorResponse.of(errorName, message, ex.getStatusCode().value()));
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<ErrorResponse> handleMalformedRequest(Exception ex) {
        return buildResponse("InvalidDataException", "Malformed request payload or parameter", HttpStatus.BAD_REQUEST);
    }

    private ResponseEntity<ErrorResponse> buildResponse(String error, String message, HttpStatus status) {
        return ResponseEntity.status(status)
                .body(ErrorResponse.of(error, message, status.value()));
    }
}
