package com.restaurant;

import com.restaurant.controller.GlobalExceptionHandler;
import com.restaurant.controller.dto.ErrorResponse;
import com.restaurant.domain.enums.DeliveryZone;
import com.restaurant.domain.enums.UserRole;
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
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthAndHealthIntegrationTest extends BaseIntegrationTest {

    @Test
    void publicHealthEndpointShouldReturn200WithoutToken() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void publicEndpointShouldOptionallyInjectAuthenticatedCallerWhenValidTokenIsProvided() throws Exception {
        UUID customerId = UUID.randomUUID();

        mockMvc.perform(get("/health")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerId, UserRole.CUSTOMER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.userId").value(customerId.toString()))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));
    }

    @Test
    void protectedEndpointShouldReturn401WhenTokenIsMissingOrMalformed() throws Exception {
        mockMvc.perform(get("/health/manager"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").exists());

        mockMvc.perform(get("/health/manager")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer malformed-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/health/authenticated"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void authenticatedEndpointShouldAllowAnyValidRole() throws Exception {
        UUID driverId = UUID.randomUUID();

        mockMvc.perform(get("/health/authenticated")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(driverId, UserRole.DELIVERY_DRIVER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.userId").value(driverId.toString()))
                .andExpect(jsonPath("$.role").value("DELIVERY_DRIVER"));
    }

    @Test
    void roleProtectedEndpointShouldReturn403ForUnauthorizedRole() throws Exception {
        UUID customerId = UUID.randomUUID();

        mockMvc.perform(get("/health/manager")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(customerId, UserRole.CUSTOMER)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void roleProtectedEndpointShouldReturn200ForAuthorizedRole() throws Exception {
        UUID managerId = UUID.randomUUID();

        mockMvc.perform(get("/health/manager")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(managerId, UserRole.MANAGER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.userId").value(managerId.toString()))
                .andExpect(jsonPath("$.role").value("MANAGER"));
    }

    @Test
    void deliveryZoneShouldExposeExpectedFixedFees() {
        assertEquals(5.0, DeliveryZone.CENTRO.getFee());
        assertEquals(10.0, DeliveryZone.ZONA_SUL.getFee());
        assertEquals(20.0, DeliveryZone.ZONA_NORTE.getFee());
    }

    @Test
    void globalExceptionHandlerShouldMapAllTenDomainExceptionsToExpectedHttpStatuses() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        assertExceptionMapped(handler.handleBadRequestExceptions(new InvalidDataException("bad data")),
                400, "InvalidDataException");
        assertExceptionMapped(handler.handleBadRequestExceptions(new InvalidPaymentException("bad payment")),
                400, "InvalidPaymentException");
        assertExceptionMapped(handler.handleBadRequestExceptions(new InvalidCouponException("bad coupon")),
                400, "InvalidCouponException");
        assertExceptionMapped(handler.handleBadRequestExceptions(new InvalidStateTransitionException("bad transition")),
                400, "InvalidStateTransitionException");
        assertExceptionMapped(handler.handleBadRequestExceptions(new ReviewNotAllowedException("bad review")),
                400, "ReviewNotAllowedException");
        assertExceptionMapped(handler.handleBadRequestExceptions(new DeliveryLimitExceededException("limit exceeded")),
                400, "DeliveryLimitExceededException");

        assertExceptionMapped(handler.handleAccessDenied(new AccessDeniedException("denied")),
                403, "AccessDeniedException");
        assertExceptionMapped(handler.handleResourceNotFound(new ResourceNotFoundException("not found")),
                404, "ResourceNotFoundException");

        assertExceptionMapped(handler.handleConflictExceptions(new MenuItemUnavailableException("unavailable item")),
                409, "MenuItemUnavailableException");
        assertExceptionMapped(handler.handleConflictExceptions(new TableUnavailableException("unavailable table")),
                409, "TableUnavailableException");
    }

    private void assertExceptionMapped(ResponseEntity<ErrorResponse> response, int expectedStatus, String expectedError) {
        assertEquals(expectedStatus, response.getStatusCode().value());
        ErrorResponse body = response.getBody();
        assertNotNull(body);
        assertEquals(expectedError, body.error());
        assertEquals(expectedStatus, body.status());
        assertNotNull(body.timestamp());
    }
}
