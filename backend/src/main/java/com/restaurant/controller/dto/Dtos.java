package com.restaurant.controller.dto;

import com.restaurant.domain.enums.MenuCategory;
import com.restaurant.domain.enums.TableStatus;
import com.restaurant.domain.enums.UserRole;
import com.restaurant.domain.model.Coupon;
import com.restaurant.domain.model.Customer;
import com.restaurant.domain.model.DeliveryDriver;
import com.restaurant.domain.model.Employee;
import com.restaurant.domain.model.MenuItem;
import com.restaurant.domain.model.Table;
import com.restaurant.domain.model.User;

import java.time.LocalDateTime;
import java.util.UUID;

/** Request/response shapes of API_CONTRACT.md for Auth, Menu, Tables and Coupons. */
public final class Dtos {

    private Dtos() {
    }

    // ---- auth / users ----
    public record RegisterRequest(String name, String email, String password, String phone) {
    }

    public record LoginRequest(String email, String password) {
    }

    public record AuthResponse(String token, UUID userId, String name, String email,
                               UserRole role, Integer loyaltyPoints) {
        public static AuthResponse from(User user) {
            Integer points = user instanceof Customer c ? c.getLoyaltyPoints() : null;
            return new AuthResponse(user.getId() + ":" + user.getRole(), user.getId(), user.getName(),
                    user.getEmail(), user.getRole(), points);
        }
    }

    public record UserResponse(UUID id, String name, String email, UserRole role, String phone,
                               Integer loyaltyPoints, String employeeCode, Integer activeDeliveries) {
        public static UserResponse from(User user) {
            String phone = null;
            Integer points = null;
            String code = null;
            Integer active = null;
            if (user instanceof Customer c) {
                phone = c.getPhone();
                points = c.getLoyaltyPoints();
            }
            if (user instanceof Employee e) {
                code = e.getEmployeeCode();
            }
            if (user instanceof DeliveryDriver d) {
                active = d.getActiveDeliveries();
            }
            return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole(),
                    phone, points, code, active);
        }
    }

    // ---- menu ----
    public record MenuItemRequest(String name, String description, Double price,
                                  MenuCategory category, Boolean available) {
    }

    public record AvailabilityRequest(Boolean available) {
    }

    public record MenuItemResponse(UUID id, String name, String description, double price,
                                   MenuCategory category, boolean available) {
        public static MenuItemResponse from(MenuItem m) {
            return new MenuItemResponse(m.getId(), m.getName(), m.getDescription(), m.getPrice(),
                    m.getCategory(), m.isAvailable());
        }
    }

    // ---- tables ----
    public record TableRequest(Integer number, Integer capacity) {
    }

    public record TableResponse(UUID id, int number, int capacity, TableStatus status) {
        public static TableResponse from(Table t) {
            return new TableResponse(t.getId(), t.getNumber(), t.getCapacity(), t.getStatus());
        }
    }

    // ---- coupons ----
    public record CouponRequest(String code, Double discountPercentage, Double minOrderValue,
                                LocalDateTime validUntil, Integer maxUses) {
    }

    public record CouponResponse(UUID id, String code, double discountPercentage, double minOrderValue,
                                 LocalDateTime validUntil, int maxUses, int currentUses, boolean active) {
        public static CouponResponse from(Coupon c) {
            return new CouponResponse(c.getId(), c.getCode(), c.getDiscountPercentage(), c.getMinOrderValue(),
                    c.getValidUntil(), c.getMaxUses(), c.getCurrentUses(), c.isActive());
        }
    }
}
