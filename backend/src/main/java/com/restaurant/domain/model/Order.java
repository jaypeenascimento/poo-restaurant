package com.restaurant.domain.model;

import com.restaurant.domain.discount.DiscountStrategy;
import com.restaurant.domain.enums.DiscountType;
import com.restaurant.domain.enums.OrderChannel;
import com.restaurant.domain.enums.OrderStatus;
import com.restaurant.domain.enums.OrderType;
import com.restaurant.domain.enums.PaymentMethod;
import com.restaurant.domain.enums.PaymentStatus;
import com.restaurant.domain.exception.InvalidDataException;
import com.restaurant.domain.exception.InvalidPaymentException;
import com.restaurant.domain.exception.InvalidStateTransitionException;
import com.restaurant.domain.exception.MenuItemUnavailableException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Entity
@jakarta.persistence.Table(name = "orders")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "order_type", discriminatorType = DiscriminatorType.STRING)
public abstract class Order {

    private static final double CANCELLATION_FEE_RATE = 0.30;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private String orderCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status = OrderStatus.CREATED;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderChannel channel;

    private LocalDateTime createdAt;

    /** Null for anonymous TOTEM orders and for staff-created orders without a registered customer. */
    @ManyToOne
    private Customer customer;

    @ManyToOne
    private Coupon coupon;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    @OneToOne(cascade = CascadeType.ALL)
    private Payment payment;

    @OneToOne(mappedBy = "order")
    private Review review;

    private double subtotal;
    private double discountAmount;
    private double finalTotal;
    private double cancellationFee;
    private boolean pointsCredited;
    private int pointsRedeemed;
    @Enumerated(EnumType.STRING)
    private DiscountType discountType = DiscountType.NONE;

    protected Order() {
    }

    protected Order(OrderChannel channel, Customer customer, PaymentMethod method, LocalDateTime now) {
        if (channel == null) {
            throw new InvalidDataException("Order channel is required");
        }
        this.channel = channel;
        this.customer = customer;
        this.createdAt = now;
        this.orderCode = "ORD-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        this.payment = new Payment(method, 0.0);
        this.payment.validateForChannel(channel);
    }

    // ------------------------------------------------------------------ polymorphic behaviour

    public abstract OrderType getOrderType();

    /** RN02 */
    public abstract double calculateDeliveryFee();

    /** RN03 / RN04 */
    public abstract double calculateCancellationFee(LocalDateTime now);

    /** RN11: each subtype defines its own state machine. */
    public abstract void validateTransition(OrderStatus next);

    // ------------------------------------------------------------------ items and totals

    public void addItem(MenuItem menuItem, int quantity, String notes) {
        if (menuItem == null) {
            throw new InvalidDataException("Menu item is required");
        }
        if (quantity <= 0) {
            throw new InvalidDataException("Item quantity must be greater than zero");
        }
        if (!menuItem.isAvailable()) {
            throw new MenuItemUnavailableException("Menu item is unavailable: " + menuItem.getName());
        }
        items.add(new OrderItem(this, menuItem, quantity, notes));
        recalculate();
    }

    public void applyDiscount(DiscountStrategy strategy) {
        if (strategy == null) {
            throw new InvalidDataException("Discount strategy is required");
        }
        if (discountType != null && discountType != DiscountType.NONE) {
            throw new InvalidDataException("Coupon and loyalty points cannot be combined in the same order");
        }
        if (items.isEmpty()) {
            throw new InvalidDataException("Add items before applying a discount");
        }
        double discount = Money.round(strategy.calculateDiscount(this));
        this.discountAmount = discount;
        this.discountType = strategy.getType();
        recalculate();
    }

    public void recalculate() {
        double sum = 0;
        for (OrderItem item : items) {
            sum += item.getSubtotal();
        }
        this.subtotal = Money.round(sum);
        this.finalTotal = Money.round(subtotal + calculateDeliveryFee() - discountAmount);
        this.payment.updateAmount(finalTotal);
    }

    public void recordCoupon(Coupon usedCoupon) {
        this.coupon = usedCoupon;
    }

    public void recordPointsRedeemed(int points) {
        this.pointsRedeemed = points;
    }

    // ------------------------------------------------------------------ state machine

    public void transitionTo(OrderStatus next) {
        validateTransition(next);
        changeStatus(next);
    }

    /** Confirms the payment; a CREATED order is accepted automatically (App/Totem flow). */
    public void confirmPayment(LocalDateTime now) {
        if (status == OrderStatus.CANCELLED) {
            throw new InvalidPaymentException("Cannot pay a cancelled order");
        }
        payment.confirm(now);
        if (status == OrderStatus.CREATED) {
            transitionTo(OrderStatus.ACCEPTED);
        }
    }

    /** RN03/RN04: computes the fee polymorphically, refunds what was paid and cancels. */
    public void cancel(LocalDateTime now) {
        validateTransition(OrderStatus.CANCELLED);
        double fee = Money.round(calculateCancellationFee(now));
        this.cancellationFee = fee;
        if (payment.getStatus() == PaymentStatus.CONFIRMED) {
            payment.refund(Math.max(0.0, Money.round(payment.getAmount() - fee)));
        }
        changeStatus(OrderStatus.CANCELLED);
    }

    /** RN07: credits loyalty points once, when COMPLETED and paid. Returns true if points were credited. */
    public boolean creditPointsIfEligible() {
        if (customer != null && !pointsCredited
                && status == OrderStatus.COMPLETED
                && payment.getStatus() == PaymentStatus.CONFIRMED) {
            customer.addPoints(finalTotal);
            markPointsCredited();
            return true;
        }
        return false;
    }

    public void markPointsCredited() {
        this.pointsCredited = true;
    }

    // ------------------------------------------------------------------ helpers for subclasses

    protected void changeStatus(OrderStatus next) {
        this.status = next;
        onStatusChanged(next);
    }

    protected void onStatusChanged(OrderStatus next) {
    }

    protected void ensureAllowed(OrderStatus next, Set<OrderStatus> allowed) {
        if (!allowed.contains(next)) {
            throw new InvalidStateTransitionException(
                    "Cannot transition " + getClass().getSimpleName() + " from " + status + " to " + next);
        }
    }

    protected static Set<OrderStatus> none() {
        return EnumSet.noneOf(OrderStatus.class);
    }

    /** 30% of the subtotal once preparation has started (RN03). */
    protected double standardCancellationFee() {
        return switch (status) {
            case PREPARING, READY, OUT_FOR_DELIVERY, DELIVERY_FAILED -> subtotal * CANCELLATION_FEE_RATE;
            default -> 0.0;
        };
    }

    void attachReview(Review newReview) {
        this.review = newReview;
    }

    // ------------------------------------------------------------------ getters

    public double getDeliveryFee() {
        return calculateDeliveryFee();
    }

    public UUID getId() {
        return id;
    }

    public String getOrderCode() {
        return orderCode;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public OrderChannel getChannel() {
        return channel;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public Customer getCustomer() {
        return customer;
    }

    public Coupon getCoupon() {
        return coupon;
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public Payment getPayment() {
        return payment;
    }

    public Review getReview() {
        return review;
    }

    public double getSubtotal() {
        return subtotal;
    }

    public double getDiscountAmount() {
        return discountAmount;
    }

    public double getFinalTotal() {
        return finalTotal;
    }

    public double getCancellationFee() {
        return cancellationFee;
    }

    public boolean isPointsCredited() {
        return pointsCredited;
    }

    public int getPointsRedeemed() {
        return pointsRedeemed;
    }

    public DiscountType getDiscountType() {
        return discountType == null ? DiscountType.NONE : discountType;
    }
}
