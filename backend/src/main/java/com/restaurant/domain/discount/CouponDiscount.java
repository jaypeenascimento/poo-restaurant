package com.restaurant.domain.discount;

import com.restaurant.domain.enums.DiscountType;
import com.restaurant.domain.exception.InvalidCouponException;
import com.restaurant.domain.model.Coupon;
import com.restaurant.domain.model.Money;
import com.restaurant.domain.model.Order;

import java.time.LocalDateTime;

public class CouponDiscount implements DiscountStrategy {

    private final Coupon coupon;
    private final LocalDateTime now;

    public CouponDiscount(Coupon coupon, LocalDateTime now) {
        if (coupon == null) {
            throw new InvalidCouponException("Coupon not found");
        }
        this.coupon = coupon;
        this.now = now;
    }

    /** RN08 */
    @Override
    public double calculateDiscount(Order order) {
        coupon.validateFor(order.getSubtotal(), now);
        coupon.incrementUsage();
        order.recordCoupon(coupon);
        return Money.round(order.getSubtotal() * coupon.getDiscountPercentage() / 100.0);
    }

    @Override
    public DiscountType getType() {
        return DiscountType.COUPON;
    }
}
