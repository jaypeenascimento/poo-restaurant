package com.restaurant.repository;

import com.restaurant.domain.model.TableOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TableOrderRepository extends JpaRepository<TableOrder, UUID> {

    List<TableOrder> findByTableId(UUID tableId);
}
