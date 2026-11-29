package com.restaurant.repository;

import com.restaurant.domain.enums.OrderStatus;
import com.restaurant.domain.model.Order;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {

    List<Order> findByCustomerId(UUID customerId);

    List<Order> findByStatusIn(Collection<OrderStatus> statuses);
}
