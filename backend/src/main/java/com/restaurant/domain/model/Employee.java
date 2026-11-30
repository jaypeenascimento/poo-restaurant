package com.restaurant.domain.model;

import com.restaurant.domain.enums.OrderStatus;
import com.restaurant.domain.enums.PaymentMethod;
import com.restaurant.domain.enums.UserRole;
import com.restaurant.domain.exception.InvalidPaymentException;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.time.LocalDateTime;
import java.util.List;

@Entity
@DiscriminatorValue("EMPLOYEE")
public class Employee extends User {

    private String employeeCode;

    protected Employee() {
    }

    public Employee(String name, String email, String password, String employeeCode) {
        super(name, email, password);
        this.employeeCode = employeeCode;
    }

    public void confirmCashPayment(Payment payment) {
        confirmCashPayment(payment, LocalDateTime.now());
    }

    public void confirmCashPayment(Payment payment, LocalDateTime paidAt) {
        if (payment.getMethod() != PaymentMethod.CASH) {
            throw new InvalidPaymentException("Only CASH payments can be confirmed at the counter");
        }
        payment.confirm(paidAt);
    }

    public void releaseTable(Table table, List<TableOrder> orders) {
        table.release(orders);
    }

    public void advanceOrderStatus(Order order, OrderStatus next) {
        order.transitionTo(next);
    }

    public String getEmployeeCode() {
        return employeeCode;
    }

    @Override
    public UserRole getRole() {
        return UserRole.EMPLOYEE;
    }
}
