package com.restaurant.service;

import com.restaurant.controller.dto.CreateOrderRequest;
import com.restaurant.controller.dto.CreateReviewRequest;
import com.restaurant.controller.dto.DisplayOrderResponse;
import com.restaurant.controller.dto.FailDeliveryRequest;
import com.restaurant.controller.dto.OrderItemRequest;
import com.restaurant.controller.dto.OrderResponse;
import com.restaurant.controller.dto.ReviewResponse;
import com.restaurant.domain.discount.CouponDiscount;
import com.restaurant.domain.discount.LoyaltyPointsDiscount;
import com.restaurant.domain.enums.OrderChannel;
import com.restaurant.domain.enums.OrderStatus;
import com.restaurant.domain.enums.PaymentMethod;
import com.restaurant.domain.enums.UserRole;
import com.restaurant.domain.exception.AccessDeniedException;
import com.restaurant.domain.exception.InvalidDataException;
import com.restaurant.domain.exception.InvalidPaymentException;
import com.restaurant.domain.exception.InvalidStateTransitionException;
import com.restaurant.domain.exception.ResourceNotFoundException;
import com.restaurant.domain.model.Coupon;
import com.restaurant.domain.model.Customer;
import com.restaurant.domain.model.DeliveryDriver;
import com.restaurant.domain.model.DeliveryOrder;
import com.restaurant.domain.model.Employee;
import com.restaurant.domain.model.MenuItem;
import com.restaurant.domain.model.Order;
import com.restaurant.domain.model.PickupOrder;
import com.restaurant.domain.model.Review;
import com.restaurant.domain.model.Table;
import com.restaurant.domain.model.TableOrder;
import com.restaurant.domain.model.User;
import com.restaurant.repository.MenuItemRepository;
import com.restaurant.repository.OrderRepository;
import com.restaurant.repository.ReviewRepository;
import com.restaurant.repository.TableRepository;
import com.restaurant.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final MenuItemRepository menuItemRepository;
    private final TableRepository tableRepository;
    private final UserRepository userRepository;
    private final ReviewRepository reviewRepository;
    private final CouponService couponService;
    private final UserService userService;
    private final Clock clock;

    public OrderService(
            OrderRepository orderRepository,
            MenuItemRepository menuItemRepository,
            TableRepository tableRepository,
            UserRepository userRepository,
            ReviewRepository reviewRepository,
            CouponService couponService,
            UserService userService,
            Clock clock
    ) {
        this.orderRepository = orderRepository;
        this.menuItemRepository = menuItemRepository;
        this.tableRepository = tableRepository;
        this.userRepository = userRepository;
        this.reviewRepository = reviewRepository;
        this.couponService = couponService;
        this.userService = userService;
        this.clock = clock;
    }

    @Transactional
    public OrderResponse createOrder(
            Optional<UUID> callerId,
            Optional<UserRole> callerRole,
            CreateOrderRequest request
    ) {
        if (callerRole.isPresent() && callerRole.get() == UserRole.DELIVERY_DRIVER) {
            throw new AccessDeniedException("Delivery drivers cannot create orders");
        }

        if (callerId.isEmpty() || callerRole.isEmpty()) {
            if (request == null || request.channel() != OrderChannel.TOTEM) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
            }
        }

        if (request == null) {
            throw new InvalidDataException("Order payload is required");
        }
        if (request.orderType() == null) {
            throw new InvalidDataException("Order type is required");
        }
        if (request.channel() == null) {
            throw new InvalidDataException("Order channel is required");
        }
        if (request.items() == null || request.items().isEmpty()) {
            throw new InvalidDataException("Order must contain at least one item");
        }

        boolean hasCoupon = request.couponCode() != null && !request.couponCode().isBlank();
        boolean hasPoints = request.pointsToRedeem() != null;
        if (hasCoupon && hasPoints) {
            throw new InvalidDataException("Coupon and loyalty points cannot be combined in the same order");
        }

        Customer customer = resolveCustomer(callerId, callerRole);
        LocalDateTime now = LocalDateTime.now(clock);
        Order order = instantiateOrder(request, customer, now);

        for (OrderItemRequest itemRequest : request.items()) {
            if (itemRequest == null || itemRequest.menuItemId() == null) {
                throw new InvalidDataException("Menu item id is required");
            }
            MenuItem menuItem = menuItemRepository.findById(itemRequest.menuItemId())
                    .orElseThrow(() -> new ResourceNotFoundException("Menu item not found: " + itemRequest.menuItemId()));
            int quantity = itemRequest.quantity() == null ? 0 : itemRequest.quantity();
            order.addItem(menuItem, quantity, itemRequest.notes());
        }

        if (hasCoupon) {
            Coupon coupon = couponService.findByCode(request.couponCode());
            order.applyDiscount(new CouponDiscount(coupon, now));
        } else if (hasPoints) {
            order.applyDiscount(new LoyaltyPointsDiscount(customer, request.pointsToRedeem()));
        }

        Order saved = orderRepository.save(order);
        return OrderResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> listOrders(UUID callerId, UserRole callerRole, String statusFilter) {
        Set<OrderStatus> statuses = parseStatusFilter(statusFilter);

        List<Order> orders;
        if (callerRole == UserRole.CUSTOMER) {
            orders = orderRepository.findByCustomerId(callerId);
        } else if (callerRole == UserRole.DELIVERY_DRIVER) {
            orders = orderRepository.findAll().stream()
                    .filter(order -> isVisibleToDriver(order, callerId))
                    .toList();
        } else {
            orders = statuses.isEmpty()
                    ? orderRepository.findAll()
                    : orderRepository.findByStatusIn(statuses);
        }

        return orders.stream()
                .filter(order -> statuses.isEmpty() || statuses.contains(order.getStatus()))
                .map(OrderResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderById(UUID callerId, UserRole callerRole, UUID orderId) {
        Order order = findOrder(orderId);
        validateOrderReadAccess(order, callerId, callerRole);
        return OrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public List<DisplayOrderResponse> listDisplayOrders() {
        return orderRepository.findByStatusIn(List.of(OrderStatus.PREPARING, OrderStatus.READY))
                .stream()
                .filter(order -> order instanceof TableOrder || order instanceof PickupOrder)
                .map(DisplayOrderResponse::from)
                .toList();
    }

    @Transactional
    public OrderResponse confirmPayment(
            Optional<UUID> callerId,
            Optional<UserRole> callerRole,
            UUID orderId
    ) {
        Order order = findOrder(orderId);
        boolean isAnonymousTotemOrder = order.getChannel() == OrderChannel.TOTEM && order.getCustomer() == null;

        Employee confirmedByStaff = null;
        if (callerId.isPresent() && callerRole.isPresent()) {
            UserRole role = callerRole.get();
            UUID userId = callerId.get();
            if (role == UserRole.DELIVERY_DRIVER) {
                throw new AccessDeniedException("Delivery drivers cannot confirm order payments");
            }
            if (role == UserRole.CUSTOMER && !isAnonymousTotemOrder && !isOrderOwner(order, userId)) {
                throw new AccessDeniedException("You can only confirm payment for your own orders");
            }
            if (role == UserRole.EMPLOYEE || role == UserRole.MANAGER) {
                confirmedByStaff = revalidateStaffRole(userId, role);
            }
        } else if (!isAnonymousTotemOrder) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }

        if (confirmedByStaff != null && order.getPayment().getMethod() == PaymentMethod.CASH) {
            if (order.getStatus() == OrderStatus.CANCELLED) {
                throw new InvalidPaymentException("Cannot pay a cancelled order");
            }
            confirmedByStaff.confirmCashPayment(order.getPayment(), LocalDateTime.now(clock));
            if (order.getStatus() == OrderStatus.CREATED) {
                order.transitionTo(OrderStatus.ACCEPTED);
            }
        } else {
            order.confirmPayment(LocalDateTime.now(clock));
        }

        order.creditPointsIfEligible();
        return OrderResponse.from(orderRepository.save(order));
    }

    @Transactional
    public OrderResponse acceptOrder(UUID callerId, UUID orderId) {
        Employee employee = userService.requireEmployee(callerId);
        Order order = findOrder(orderId);
        employee.advanceOrderStatus(order, OrderStatus.ACCEPTED);
        return OrderResponse.from(orderRepository.save(order));
    }

    @Transactional
    public OrderResponse startPreparing(UUID callerId, UUID orderId) {
        Employee employee = userService.requireEmployee(callerId);
        Order order = findOrder(orderId);
        employee.advanceOrderStatus(order, OrderStatus.PREPARING);
        return OrderResponse.from(orderRepository.save(order));
    }

    @Transactional
    public OrderResponse markReady(UUID callerId, UUID orderId) {
        Employee employee = userService.requireEmployee(callerId);
        Order order = findOrder(orderId);
        employee.advanceOrderStatus(order, OrderStatus.READY);
        return OrderResponse.from(orderRepository.save(order));
    }

    @Transactional
    public OrderResponse completeOrder(UUID callerId, UUID orderId) {
        Employee employee = userService.requireEmployee(callerId);
        Order order = findOrder(orderId);
        if (order instanceof DeliveryOrder) {
            throw new InvalidStateTransitionException(
                    "Delivery orders cannot be completed via /complete; use /assign-delivery and /deliver");
        }
        employee.advanceOrderStatus(order, OrderStatus.COMPLETED);
        order.creditPointsIfEligible();
        return OrderResponse.from(orderRepository.save(order));
    }

    @Transactional
    public OrderResponse assignDelivery(UUID driverId, UUID orderId) {
        DeliveryDriver driver = requireDriver(driverId);
        DeliveryOrder deliveryOrder = requireDeliveryOrder(findOrder(orderId));
        driver.assignOrder(deliveryOrder);
        return OrderResponse.from(orderRepository.save(deliveryOrder));
    }

    @Transactional
    public OrderResponse deliverOrder(UUID callerId, UserRole callerRole, UUID orderId) {
        if (callerRole == UserRole.MANAGER) {
            userService.requireManager(callerId);
        } else if (callerRole != UserRole.CUSTOMER) {
            throw new AccessDeniedException("Only the customer owner or a manager can confirm delivery");
        }
        Order order = findOrder(orderId);
        if (callerRole == UserRole.CUSTOMER && !isOrderOwner(order, callerId)) {
            throw new AccessDeniedException("You can only confirm delivery of your own orders");
        }
        DeliveryOrder deliveryOrder = requireDeliveryOrder(order);
        deliveryOrder.transitionTo(OrderStatus.COMPLETED);
        deliveryOrder.creditPointsIfEligible();
        return OrderResponse.from(orderRepository.save(deliveryOrder));
    }

    @Transactional
    public OrderResponse failDelivery(UUID driverId, UUID orderId, FailDeliveryRequest request) {
        DeliveryOrder deliveryOrder = requireDeliveryOrder(findOrder(orderId));
        deliveryOrder.validateTransition(OrderStatus.DELIVERY_FAILED);
        if (!deliveryOrder.isAssignedTo(driverId)) {
            throw new AccessDeniedException("Only the assigned delivery driver can report delivery failure");
        }
        deliveryOrder.transitionTo(OrderStatus.DELIVERY_FAILED);
        return OrderResponse.from(orderRepository.save(deliveryOrder));
    }

    @Transactional
    public OrderResponse cancelOrder(UUID callerId, UserRole callerRole, UUID orderId) {
        if (callerRole == UserRole.DELIVERY_DRIVER) {
            throw new AccessDeniedException("Delivery drivers cannot cancel orders");
        }
        if (callerRole == UserRole.EMPLOYEE || callerRole == UserRole.MANAGER) {
            revalidateStaffRole(callerId, callerRole);
        } else if (callerRole != UserRole.CUSTOMER) {
            throw new AccessDeniedException("Unauthorized role");
        }
        Order order = findOrder(orderId);
        if (callerRole == UserRole.CUSTOMER && !isOrderOwner(order, callerId)) {
            throw new AccessDeniedException("You can only cancel your own orders");
        }
        order.cancel(LocalDateTime.now(clock));
        return OrderResponse.from(orderRepository.save(order));
    }

    @Transactional
    public ReviewResponse createReview(UUID customerId, UUID orderId, CreateReviewRequest request) {
        Order order = findOrder(orderId);
        if (!isOrderOwner(order, customerId)) {
            throw new AccessDeniedException("You can only review your own orders");
        }
        if (request == null) {
            throw new InvalidDataException("Review payload is required");
        }
        Review review = new Review(
                order,
                order.getCustomer(),
                request.rating(),
                request.comment(),
                LocalDateTime.now(clock)
        );
        return ReviewResponse.from(reviewRepository.save(review));
    }

    private Order instantiateOrder(CreateOrderRequest request, Customer customer, LocalDateTime now) {
        return switch (request.orderType()) {
            case DELIVERY -> new DeliveryOrder(
                    request.channel(),
                    customer,
                    request.paymentMethod(),
                    request.deliveryZone(),
                    request.deliveryAddress(),
                    now
            );
            case TABLE -> new TableOrder(
                    request.channel(),
                    customer,
                    request.paymentMethod(),
                    resolveTable(request),
                    now
            );
            case PICKUP -> new PickupOrder(
                    request.channel(),
                    customer,
                    request.paymentMethod(),
                    request.totemId(),
                    now
            );
        };
    }

    private Table resolveTable(CreateOrderRequest request) {
        if (request.tableId() != null) {
            return tableRepository.findById(request.tableId())
                    .orElseThrow(() -> new ResourceNotFoundException("Table not found: " + request.tableId()));
        }
        if (request.tableNumber() != null) {
            return tableRepository.findByNumber(request.tableNumber())
                    .orElseThrow(() -> new ResourceNotFoundException("Table not found: #" + request.tableNumber()));
        }
        throw new InvalidDataException("Table id or table number is required for table orders");
    }

    private Customer resolveCustomer(Optional<UUID> callerId, Optional<UserRole> callerRole) {
        if (callerId.isEmpty() || callerRole.isEmpty() || callerRole.get() != UserRole.CUSTOMER) {
            return null;
        }
        User user = userRepository.findById(callerId.get())
                .orElseThrow(() -> new AccessDeniedException("Unknown user"));
        if (user instanceof Customer customer) {
            return customer;
        }
        throw new AccessDeniedException("Customer profile required");
    }

    private Employee revalidateStaffRole(UUID userId, UserRole role) {
        return switch (role) {
            case MANAGER -> userService.requireManager(userId);
            case EMPLOYEE -> userService.requireEmployee(userId);
            default -> throw new AccessDeniedException("Staff profile required");
        };
    }

    private DeliveryDriver requireDriver(UUID driverId) {
        User user = userRepository.findById(driverId)
                .orElseThrow(() -> new AccessDeniedException("Unknown user"));
        if (user instanceof DeliveryDriver driver) {
            return driver;
        }
        throw new AccessDeniedException("Delivery driver profile required");
    }

    private DeliveryOrder requireDeliveryOrder(Order order) {
        if (order instanceof DeliveryOrder deliveryOrder) {
            return deliveryOrder;
        }
        throw new InvalidStateTransitionException("Operation is only allowed for delivery orders");
    }

    private Order findOrder(UUID orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
    }

    private boolean isOrderOwner(Order order, UUID callerId) {
        return order.getCustomer() != null && order.getCustomer().getId().equals(callerId);
    }

    private boolean isVisibleToDriver(Order order, UUID driverId) {
        if (!(order instanceof DeliveryOrder delivery)) {
            return false;
        }
        return delivery.getStatus() == OrderStatus.READY
                || delivery.getStatus() == OrderStatus.DELIVERY_FAILED
                || (delivery.getStatus() == OrderStatus.OUT_FOR_DELIVERY && delivery.isAssignedTo(driverId));
    }

    private void validateOrderReadAccess(Order order, UUID callerId, UserRole callerRole) {
        if (callerRole == UserRole.EMPLOYEE || callerRole == UserRole.MANAGER) {
            return;
        }
        if (callerRole == UserRole.CUSTOMER) {
            if (!isOrderOwner(order, callerId)) {
                throw new AccessDeniedException("You can only access your own orders");
            }
            return;
        }
        if (callerRole == UserRole.DELIVERY_DRIVER) {
            if (!(order instanceof DeliveryOrder delivery)
                    || (delivery.getStatus() != OrderStatus.READY
                    && delivery.getStatus() != OrderStatus.DELIVERY_FAILED
                    && !delivery.isAssignedTo(callerId))) {
                throw new AccessDeniedException("Delivery driver cannot access this order");
            }
            return;
        }
        throw new AccessDeniedException("Unauthorized role");
    }

    private Set<OrderStatus> parseStatusFilter(String statusFilter) {
        if (statusFilter == null || statusFilter.isBlank()) {
            return EnumSet.noneOf(OrderStatus.class);
        }
        Set<OrderStatus> statuses = EnumSet.noneOf(OrderStatus.class);
        Arrays.stream(statusFilter.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .forEach(token -> {
                    try {
                        statuses.add(OrderStatus.valueOf(token.toUpperCase()));
                    } catch (IllegalArgumentException ex) {
                        throw new InvalidDataException("Invalid order status filter: " + token);
                    }
                });
        return statuses;
    }
}
