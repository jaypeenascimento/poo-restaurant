package com.restaurant.controller;

import com.restaurant.config.CallerResolver;
import com.restaurant.config.RequireRoles;
import com.restaurant.controller.dto.Dtos.TableRequest;
import com.restaurant.controller.dto.Dtos.TableResponse;
import com.restaurant.domain.enums.UserRole;
import com.restaurant.service.TableService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@org.springframework.web.bind.annotation.RequestMapping("/tables")
public class TableController {

    private final TableService tableService;

    public TableController(TableService tableService) {
        this.tableService = tableService;
    }

    @GetMapping
    @RequireRoles({UserRole.EMPLOYEE, UserRole.MANAGER})
    public List<TableResponse> list() {
        return tableService.list();
    }

    @PostMapping
    @RequireRoles({UserRole.MANAGER})
    @ResponseStatus(HttpStatus.CREATED)
    public TableResponse create(@RequestBody TableRequest request) {
        return tableService.create(request);
    }

    @DeleteMapping("/{id}")
    @RequireRoles({UserRole.MANAGER})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        tableService.delete(id);
    }

    @PostMapping("/{id}/release")
    @RequireRoles({UserRole.EMPLOYEE, UserRole.MANAGER})
    public TableResponse release(@PathVariable UUID id, HttpServletRequest request) {
        return tableService.release(CallerResolver.resolve(request).id(), id);
    }
}
