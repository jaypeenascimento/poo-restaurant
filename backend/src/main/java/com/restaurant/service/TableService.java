package com.restaurant.service;

import com.restaurant.controller.dto.Dtos.TableRequest;
import com.restaurant.controller.dto.Dtos.TableResponse;
import com.restaurant.domain.enums.TableStatus;
import com.restaurant.domain.exception.InvalidDataException;
import com.restaurant.domain.exception.ResourceNotFoundException;
import com.restaurant.domain.exception.TableUnavailableException;
import com.restaurant.domain.model.Employee;
import com.restaurant.domain.model.Table;
import com.restaurant.domain.model.TableOrder;
import com.restaurant.repository.TableOrderRepository;
import com.restaurant.repository.TableRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class TableService {

    private final TableRepository tables;
    private final TableOrderRepository orders;
    private final UserService userService;

    public TableService(TableRepository tables, TableOrderRepository orders, UserService userService) {
        this.tables = tables;
        this.orders = orders;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public List<TableResponse> list() {
        return tables.findAll(Sort.by("number")).stream().map(TableResponse::from).toList();
    }

    @Transactional
    public TableResponse create(TableRequest r) {
        Table table = new Table(r.number(), r.capacity());
        if (tables.existsByNumber(table.getNumber())) {
            throw new InvalidDataException("Table number already exists: " + table.getNumber());
        }
        return TableResponse.from(tables.save(table));
    }

    @Transactional
    public void delete(UUID id) {
        Table table = find(id);
        if (table.getStatus() == TableStatus.OCCUPIED) {
            throw new TableUnavailableException("Cannot remove an occupied table");
        }
        if (!orders.findByTableId(id).isEmpty()) {
            throw new TableUnavailableException("Cannot remove a table that has order history");
        }
        tables.delete(table);
    }

    /** RN10 */
    @Transactional
    public TableResponse release(UUID callerId, UUID id) {
        Employee employee = userService.requireEmployee(callerId);
        Table table = find(id);
        List<TableOrder> tableOrders = orders.findByTableId(id);
        employee.releaseTable(table, tableOrders);
        return TableResponse.from(tables.save(table));
    }

    private Table find(UUID id) {
        return tables.findById(id).orElseThrow(() -> new ResourceNotFoundException("Table not found: " + id));
    }
}
