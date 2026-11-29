package com.restaurant.domain.model;

import com.restaurant.domain.enums.OrderChannel;
import com.restaurant.domain.enums.OrderStatus;
import com.restaurant.domain.enums.OrderType;
import com.restaurant.domain.enums.PaymentMethod;
import com.restaurant.domain.exception.InvalidDataException;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.ManyToOne;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

@Entity
@DiscriminatorValue("TABLE")
public class TableOrder extends Order {

    @ManyToOne
    private Table table;

    protected TableOrder() {
    }

    public TableOrder(OrderChannel channel, Customer customer, PaymentMethod method,
                      Table table, LocalDateTime now) {
        super(channel, customer, method, now);
        if (table == null) {
            throw new InvalidDataException("Table is required for table orders");
        }
        this.table = table;
        table.occupy();
    }

    @Override
    public OrderType getOrderType() {
        return OrderType.TABLE;
    }

    @Override
    public double calculateDeliveryFee() {
        return 0.0;
    }

    @Override
    public double calculateCancellationFee(LocalDateTime now) {
        return standardCancellationFee();
    }

    @Override
    public void validateTransition(OrderStatus next) {
        Set<OrderStatus> allowed = switch (getStatus()) {
            case CREATED -> EnumSet.of(OrderStatus.ACCEPTED, OrderStatus.CANCELLED);
            case ACCEPTED -> EnumSet.of(OrderStatus.PREPARING, OrderStatus.CANCELLED);
            case PREPARING -> EnumSet.of(OrderStatus.READY, OrderStatus.CANCELLED);
            case READY -> EnumSet.of(OrderStatus.COMPLETED, OrderStatus.CANCELLED);
            default -> none();
        };
        ensureAllowed(next, allowed);
    }

    public Table getTable() {
        return table;
    }
}
