package com.restaurant.controller;

import com.restaurant.config.AuthContext;
import com.restaurant.config.RequireRoles;
import com.restaurant.controller.dto.CreateOrderRequest;
import com.restaurant.controller.dto.CreateReviewRequest;
import com.restaurant.controller.dto.DisplayOrderResponse;
import com.restaurant.controller.dto.FailDeliveryRequest;
import com.restaurant.controller.dto.OrderResponse;
import com.restaurant.controller.dto.ReviewResponse;
import com.restaurant.domain.enums.UserRole;
import com.restaurant.service.OrderService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse createOrder(@RequestBody CreateOrderRequest body, HttpServletRequest request) {
        return orderService.createOrder(
                AuthContext.findUserId(request),
                AuthContext.findUserRole(request),
                body
        );
    }

    @GetMapping
    @RequireRoles({})
    public List<OrderResponse> listOrders(
            @RequestParam(name = "status", required = false) String status,
            HttpServletRequest request
    ) {
        return orderService.listOrders(
                AuthContext.requireUserId(request),
                AuthContext.requireUserRole(request),
                status
        );
    }

    @GetMapping("/display")
    public List<DisplayOrderResponse> listDisplayOrders() {
        return orderService.listDisplayOrders();
    }

    @GetMapping("/{id}")
    @RequireRoles({})
    public OrderResponse getOrderById(@PathVariable UUID id, HttpServletRequest request) {
        return orderService.getOrderById(
                AuthContext.requireUserId(request),
                AuthContext.requireUserRole(request),
                id
        );
    }

    @PostMapping("/{id}/confirm-payment")
    public OrderResponse confirmPayment(@PathVariable UUID id, HttpServletRequest request) {
        return orderService.confirmPayment(
                AuthContext.findUserId(request),
                AuthContext.findUserRole(request),
                id
        );
    }

    @PostMapping("/{id}/accept")
    @RequireRoles({UserRole.EMPLOYEE, UserRole.MANAGER})
    public OrderResponse acceptOrder(@PathVariable UUID id, HttpServletRequest request) {
        return orderService.acceptOrder(AuthContext.requireUserId(request), id);
    }

    @PostMapping("/{id}/start-preparing")
    @RequireRoles({UserRole.EMPLOYEE, UserRole.MANAGER})
    public OrderResponse startPreparing(@PathVariable UUID id, HttpServletRequest request) {
        return orderService.startPreparing(AuthContext.requireUserId(request), id);
    }

    @PostMapping("/{id}/mark-ready")
    @RequireRoles({UserRole.EMPLOYEE, UserRole.MANAGER})
    public OrderResponse markReady(@PathVariable UUID id, HttpServletRequest request) {
        return orderService.markReady(AuthContext.requireUserId(request), id);
    }

    @PostMapping("/{id}/complete")
    @RequireRoles({UserRole.EMPLOYEE, UserRole.MANAGER})
    public OrderResponse completeOrder(@PathVariable UUID id, HttpServletRequest request) {
        return orderService.completeOrder(AuthContext.requireUserId(request), id);
    }

    @PostMapping("/{id}/assign-delivery")
    @RequireRoles({UserRole.DELIVERY_DRIVER})
    public OrderResponse assignDelivery(@PathVariable UUID id, HttpServletRequest request) {
        return orderService.assignDelivery(AuthContext.requireUserId(request), id);
    }

    @PostMapping("/{id}/deliver")
    @RequireRoles({UserRole.CUSTOMER, UserRole.MANAGER})
    public OrderResponse deliverOrder(@PathVariable UUID id, HttpServletRequest request) {
        return orderService.deliverOrder(
                AuthContext.requireUserId(request),
                AuthContext.requireUserRole(request),
                id
        );
    }

    @PostMapping("/{id}/fail-delivery")
    @RequireRoles({UserRole.DELIVERY_DRIVER})
    public OrderResponse failDelivery(
            @PathVariable UUID id,
            @RequestBody(required = false) FailDeliveryRequest body,
            HttpServletRequest request
    ) {
        return orderService.failDelivery(AuthContext.requireUserId(request), id, body);
    }

    @PostMapping("/{id}/cancel")
    @RequireRoles({UserRole.CUSTOMER, UserRole.EMPLOYEE, UserRole.MANAGER})
    public OrderResponse cancelOrder(@PathVariable UUID id, HttpServletRequest request) {
        return orderService.cancelOrder(
                AuthContext.requireUserId(request),
                AuthContext.requireUserRole(request),
                id
        );
    }

    @PostMapping("/{id}/review")
    @RequireRoles({UserRole.CUSTOMER})
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewResponse createReview(
            @PathVariable UUID id,
            @RequestBody CreateReviewRequest body,
            HttpServletRequest request
    ) {
        return orderService.createReview(AuthContext.requireUserId(request), id, body);
    }
}
