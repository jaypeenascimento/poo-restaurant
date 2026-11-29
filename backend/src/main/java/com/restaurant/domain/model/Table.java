package com.restaurant.domain.model;

import com.restaurant.domain.enums.OrderStatus;
import com.restaurant.domain.enums.PaymentStatus;
import com.restaurant.domain.enums.TableStatus;
import com.restaurant.domain.exception.InvalidDataException;
import com.restaurant.domain.exception.TableUnavailableException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.util.List;
import java.util.UUID;

@Entity
@jakarta.persistence.Table(name = "restaurant_tables")
public class Table {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private int number;

    private int capacity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TableStatus status = TableStatus.FREE;

    protected Table() {
    }

    public Table(Integer number, Integer capacity) {
        if (number == null || number <= 0) {
            throw new InvalidDataException("Table number must be greater than zero");
        }
        if (capacity == null || capacity <= 0) {
            throw new InvalidDataException("Table capacity must be greater than zero");
        }
        this.number = number;
        this.capacity = capacity;
        this.status = TableStatus.FREE;
    }

    public void occupy() {
        this.status = TableStatus.OCCUPIED;
    }

    /** RN10: only CANCELLED orders or COMPLETED + CONFIRMED payment allow the table to be freed. */
    public void release(List<TableOrder> orders) {
        for (TableOrder order : orders) {
            boolean cancelled = order.getStatus() == OrderStatus.CANCELLED;
            boolean completedAndPaid = order.getStatus() == OrderStatus.COMPLETED
                    && order.getPayment().getStatus() == PaymentStatus.CONFIRMED;
            if (!cancelled && !completedAndPaid) {
                throw new TableUnavailableException(
                        "Table " + number + " still has an open or unpaid order (" + order.getOrderCode() + ")");
            }
        }
        this.status = TableStatus.FREE;
    }

    public UUID getId() {
        return id;
    }

    public int getNumber() {
        return number;
    }

    public int getCapacity() {
        return capacity;
    }

    public TableStatus getStatus() {
        return status;
    }
}
