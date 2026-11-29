package com.restaurant.domain.discount;

import com.restaurant.domain.enums.DiscountType;
import com.restaurant.domain.model.Order;

public interface DiscountStrategy {

    /** Validates the discount rules, applies side effects (coupon usage / points debit) and returns the amount. */
    double calculateDiscount(Order order);

    /** Value persisted in orders.discount_type. */
    DiscountType getType();
}
