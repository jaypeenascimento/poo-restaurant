package com.restaurant.repository;

import com.restaurant.domain.model.Table;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TableRepository extends JpaRepository<Table, UUID> {

    boolean existsByNumber(int number);
}
