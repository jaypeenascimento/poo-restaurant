package com.restaurant.domain.discount;

import com.restaurant.domain.enums.DiscountType;
import com.restaurant.domain.exception.InvalidDataException;
import com.restaurant.domain.model.Customer;
import com.restaurant.domain.model.Money;
import com.restaurant.domain.model.Order;

public class LoyaltyPointsDiscount implements DiscountStrategy {

    public static final double MAX_DISCOUNT_RATE = 0.30;
    public static final double VALUE_PER_POINT = 1.00;

    private final Customer customer;
    private final int pointsToRedeem;

    public LoyaltyPointsDiscount(Customer customer, Integer pointsToRedeem) {
        if (customer == null) {
            throw new InvalidDataException("Only registered customers can redeem loyalty points");
        }
        if (pointsToRedeem == null || pointsToRedeem <= 0) {
            throw new InvalidDataException("Points to redeem must be greater than zero");
        }
        this.customer = customer;
        this.pointsToRedeem = pointsToRedeem;
    }

    /** RN07: R$ 1,00 per point, capped at 30% of the subtotal; debits the customer. */
    @Override
    public double calculateDiscount(Order order) {
        if (pointsToRedeem > customer.getLoyaltyPoints()) {
            throw new InvalidDataException("Insufficient loyalty points");
        }
        double discount = Money.round(pointsToRedeem * VALUE_PER_POINT);
        double cap = Money.round(order.getSubtotal() * MAX_DISCOUNT_RATE);
        if (discount > cap) {
            throw new InvalidDataException("Points discount exceeds 30% of the order subtotal");
        }
        customer.redeemPoints(pointsToRedeem);
        order.recordPointsRedeemed(pointsToRedeem);
        return discount;
    }

    @Override
    public DiscountType getType() {
        return DiscountType.LOYALTY_POINTS;
    }
}
