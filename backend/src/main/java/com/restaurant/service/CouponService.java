package com.restaurant.service;

import com.restaurant.controller.dto.Dtos.CouponRequest;
import com.restaurant.controller.dto.Dtos.CouponResponse;
import com.restaurant.domain.exception.InvalidDataException;
import com.restaurant.domain.exception.ResourceNotFoundException;
import com.restaurant.domain.model.Coupon;
import com.restaurant.domain.model.Manager;
import com.restaurant.repository.CouponRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CouponService {

    private final CouponRepository coupons;
    private final UserService userService;

    public CouponService(CouponRepository coupons, UserService userService) {
        this.coupons = coupons;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public List<CouponResponse> list() {
        return coupons.findAll().stream().map(CouponResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public CouponResponse getByCode(String code) {
        return CouponResponse.from(findByCode(code));
    }

    @Transactional
    public CouponResponse create(CouponRequest r) {
        Coupon coupon = new Coupon(r.code(), r.discountPercentage(), r.minOrderValue(), r.validUntil(), r.maxUses());
        if (coupons.existsByCode(coupon.getCode())) {
            throw new InvalidDataException("Coupon code already exists: " + coupon.getCode());
        }
        return CouponResponse.from(coupons.save(coupon));
    }

    @Transactional
    public CouponResponse deactivate(UUID callerId, UUID id) {
        Manager manager = userService.requireManager(callerId);
        Coupon coupon = find(id);
        manager.deactivateCoupon(coupon);
        return CouponResponse.from(coupons.save(coupon));
    }

    @Transactional
    public void delete(UUID id) {
        coupons.delete(find(id));
    }

    /** Reusable by the order flow (Integrante 3): trims/uppercases the code and throws 404 when missing. */
    @Transactional(readOnly = true)
    public Coupon findByCode(String code) {
        String normalized = code == null ? "" : code.trim().toUpperCase();
        return coupons.findByCode(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Coupon not found: " + normalized));
    }

    private Coupon find(UUID id) {
        return coupons.findById(id).orElseThrow(() -> new ResourceNotFoundException("Coupon not found: " + id));
    }
}
