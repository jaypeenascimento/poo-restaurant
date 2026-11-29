package com.restaurant.domain.model;

import com.restaurant.domain.enums.UserRole;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

@Entity
@DiscriminatorValue("MANAGER")
public class Manager extends Employee {

    protected Manager() {
    }

    public Manager(String name, String email, String password, String employeeCode) {
        super(name, email, password, employeeCode);
    }

    public void toggleMenuItemAvailability(MenuItem item, boolean available) {
        item.setAvailable(available);
    }

    public void deactivateCoupon(Coupon coupon) {
        coupon.deactivate();
    }

    @Override
    public UserRole getRole() {
        return UserRole.MANAGER;
    }
}
