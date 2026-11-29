package com.restaurant.domain.model;

import com.restaurant.domain.enums.OrderChannel;
import com.restaurant.domain.enums.PaymentMethod;
import com.restaurant.domain.enums.PaymentStatus;
import com.restaurant.domain.exception.InvalidDataException;
import com.restaurant.domain.exception.InvalidPaymentException;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@jakarta.persistence.Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    private PaymentMethod method;

    @Enumerated(EnumType.STRING)
    private PaymentStatus status = PaymentStatus.PENDING;

    private double amount;
    private double refundedAmount;
    private LocalDateTime paidAt;

    protected Payment() {
    }

    public Payment(PaymentMethod method, double amount) {
        if (method == null) {
            throw new InvalidDataException("Payment method is required");
        }
        this.method = method;
        this.amount = Money.round(amount);
        this.status = PaymentStatus.PENDING;
    }

    /** RN01: cash is only accepted at the POS / waiter channels. */
    public void validateForChannel(OrderChannel channel) {
        if (method == PaymentMethod.CASH && (channel == OrderChannel.APP || channel == OrderChannel.TOTEM)) {
            throw new InvalidPaymentException("Cash payment is not allowed for APP or TOTEM channels");
        }
    }

    public void confirm() {
        confirm(LocalDateTime.now());
    }

    public void confirm(LocalDateTime at) {
        if (status != PaymentStatus.PENDING) {
            throw new InvalidPaymentException("Payment is already " + status);
        }
        this.status = PaymentStatus.CONFIRMED;
        this.paidAt = at;
    }

    public void refund(double refundValue) {
        if (status != PaymentStatus.CONFIRMED) {
            throw new InvalidPaymentException("Only confirmed payments can be refunded");
        }
        this.refundedAmount = Money.round(refundValue);
        this.status = PaymentStatus.REFUNDED;
    }

    void updateAmount(double newAmount) {
        if (status == PaymentStatus.PENDING) {
            this.amount = Money.round(newAmount);
        }
    }

    public UUID getId() {
        return id;
    }

    public PaymentMethod getMethod() {
        return method;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public double getAmount() {
        return amount;
    }

    public double getRefundedAmount() {
        return refundedAmount;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }
}
