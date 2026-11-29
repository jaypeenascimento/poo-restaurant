package com.restaurant.service;

import com.restaurant.controller.dto.Dtos.MenuItemRequest;
import com.restaurant.controller.dto.Dtos.MenuItemResponse;
import com.restaurant.domain.exception.InvalidDataException;
import com.restaurant.domain.exception.ResourceNotFoundException;
import com.restaurant.domain.model.Manager;
import com.restaurant.domain.model.MenuItem;
import com.restaurant.repository.MenuItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class MenuService {

    private final MenuItemRepository menu;
    private final UserService userService;

    public MenuService(MenuItemRepository menu, UserService userService) {
        this.menu = menu;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public List<MenuItemResponse> list(boolean onlyAvailable) {
        List<MenuItem> items = onlyAvailable ? menu.findByAvailableTrue() : menu.findAll();
        return items.stream().map(MenuItemResponse::from).toList();
    }

    @Transactional
    public MenuItemResponse create(MenuItemRequest r) {
        MenuItem item = new MenuItem(r.name(), r.description(), r.price(), r.category(), r.available());
        return MenuItemResponse.from(menu.save(item));
    }

    @Transactional
    public MenuItemResponse update(UUID id, MenuItemRequest r) {
        MenuItem item = find(id);
        item.update(r.name(), r.description(), r.price(), r.category());
        return MenuItemResponse.from(menu.save(item));
    }

    @Transactional
    public MenuItemResponse setAvailability(UUID callerId, UUID id, Boolean available) {
        if (available == null) {
            throw new InvalidDataException("Field \"available\" is required");
        }
        Manager manager = userService.requireManager(callerId);
        MenuItem item = find(id);
        manager.toggleMenuItemAvailability(item, available);
        return MenuItemResponse.from(menu.save(item));
    }

    @Transactional
    public void delete(UUID id) {
        menu.delete(find(id));
    }

    private MenuItem find(UUID id) {
        return menu.findById(id).orElseThrow(() -> new ResourceNotFoundException("Menu item not found: " + id));
    }
}
