package com.restaurant.controller;

import com.restaurant.config.CallerResolver;
import com.restaurant.config.RequireRoles;
import com.restaurant.controller.dto.Dtos.CouponRequest;
import com.restaurant.controller.dto.Dtos.CouponResponse;
import com.restaurant.domain.enums.UserRole;
import com.restaurant.service.CouponService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@org.springframework.web.bind.annotation.RequestMapping("/coupons")
public class CouponController {

    private final CouponService couponService;

    public CouponController(CouponService couponService) {
        this.couponService = couponService;
    }

    @GetMapping
    @RequireRoles({UserRole.MANAGER})
    public List<CouponResponse> list() {
        return couponService.list();
    }

    @GetMapping("/{code}")
    @RequireRoles({})
    public CouponResponse getByCode(@PathVariable String code) {
        return couponService.getByCode(code);
    }

    @PostMapping
    @RequireRoles({UserRole.MANAGER})
    @ResponseStatus(HttpStatus.CREATED)
    public CouponResponse create(@RequestBody CouponRequest request) {
        return couponService.create(request);
    }

    @PatchMapping("/{id}/deactivate")
    @RequireRoles({UserRole.MANAGER})
    public CouponResponse deactivate(@PathVariable UUID id, HttpServletRequest request) {
        return couponService.deactivate(CallerResolver.resolve(request).id(), id);
    }

    @DeleteMapping("/{id}")
    @RequireRoles({UserRole.MANAGER})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        couponService.delete(id);
    }
}
