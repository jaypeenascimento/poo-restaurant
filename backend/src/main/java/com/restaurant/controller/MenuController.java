package com.restaurant.controller;

import com.restaurant.config.CallerResolver;
import com.restaurant.config.RequireRoles;
import com.restaurant.controller.dto.Dtos.AvailabilityRequest;
import com.restaurant.controller.dto.Dtos.MenuItemRequest;
import com.restaurant.controller.dto.Dtos.MenuItemResponse;
import com.restaurant.domain.enums.UserRole;
import com.restaurant.service.MenuService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@org.springframework.web.bind.annotation.RequestMapping("/menu")
public class MenuController {

    private final MenuService menuService;

    public MenuController(MenuService menuService) {
        this.menuService = menuService;
    }

    @GetMapping
    public List<MenuItemResponse> list(@RequestParam(name = "available", defaultValue = "false") boolean available) {
        return menuService.list(available);
    }

    @PostMapping
    @RequireRoles({UserRole.MANAGER})
    @ResponseStatus(HttpStatus.CREATED)
    public MenuItemResponse create(@RequestBody MenuItemRequest request) {
        return menuService.create(request);
    }

    @PutMapping("/{id}")
    @RequireRoles({UserRole.MANAGER})
    public MenuItemResponse update(@PathVariable UUID id, @RequestBody MenuItemRequest request) {
        return menuService.update(id, request);
    }

    @PatchMapping("/{id}/availability")
    @RequireRoles({UserRole.MANAGER})
    public MenuItemResponse setAvailability(@PathVariable UUID id, @RequestBody AvailabilityRequest body,
                                            HttpServletRequest request) {
        return menuService.setAvailability(CallerResolver.resolve(request).id(), id, body.available());
    }

    @DeleteMapping("/{id}")
    @RequireRoles({UserRole.MANAGER})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        menuService.delete(id);
    }
}
