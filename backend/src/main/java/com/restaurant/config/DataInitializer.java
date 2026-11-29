package com.restaurant.config;

import com.restaurant.domain.enums.MenuCategory;
import com.restaurant.domain.model.Coupon;
import com.restaurant.domain.model.Customer;
import com.restaurant.domain.model.DeliveryDriver;
import com.restaurant.domain.model.Employee;
import com.restaurant.domain.model.Manager;
import com.restaurant.domain.model.MenuItem;
import com.restaurant.domain.model.Table;
import com.restaurant.repository.CouponRepository;
import com.restaurant.repository.MenuItemRepository;
import com.restaurant.repository.TableRepository;
import com.restaurant.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** Idempotent seed: only runs against an empty users table (API_CONTRACT.md section 3). */
@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository users;
    private final TableRepository tables;
    private final CouponRepository coupons;
    private final MenuItemRepository menu;

    public DataInitializer(UserRepository users, TableRepository tables,
                           CouponRepository coupons, MenuItemRepository menu) {
        this.users = users;
        this.tables = tables;
        this.coupons = coupons;
        this.menu = menu;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (users.count() > 0) {
            return;
        }

        users.save(new Manager("Ana Gerente", "manager@restaurant.com", "123456", "MGR-001"));
        users.save(new Employee("Carlos Atendente", "employee@restaurant.com", "123456", "EMP-001"));
        users.save(new DeliveryDriver("Marcos Entregador", "driver1@restaurant.com", "123456"));
        users.save(new DeliveryDriver("Julia Entregadora", "driver2@restaurant.com", "123456"));
        users.save(new Customer("João Cliente", "customer@restaurant.com", "123456", "11999990000"));

        int[] capacities = {2, 4, 4, 6, 8};
        for (int i = 0; i < capacities.length; i++) {
            tables.save(new Table(i + 1, capacities[i]));
        }

        LocalDateTime validUntil = LocalDateTime.now().plusDays(90);
        coupons.save(new Coupon("BEMVINDO10", 10.0, 20.0, validUntil, 100));
        coupons.save(new Coupon("PROMO20", 20.0, 50.0, validUntil, 50));

        menu.save(new MenuItem("Classic Smash Burger", "Pão brioche, duplo smash 90g, cheddar e molho da casa", 32.90, MenuCategory.BURGER, true));
        menu.save(new MenuItem("Bacon Crispy Burger", "Hambúrguer 150g, bacon crocante, cheddar e cebola caramelizada", 36.90, MenuCategory.BURGER, true));
        menu.save(new MenuItem("Filé de Frango Grelhado", "Filé de frango grelhado com arroz, feijão e salada", 29.90, MenuCategory.MAIN_COURSE, true));
        menu.save(new MenuItem("Batata Frita", "Porção individual de batata frita crocante", 14.90, MenuCategory.SIDE, true));
        menu.save(new MenuItem("Refrigerante Lata", "Lata 350ml gelada", 6.50, MenuCategory.DRINK, true));
        menu.save(new MenuItem("Brownie com Sorvete", "Brownie de chocolate com bola de sorvete de creme", 18.90, MenuCategory.DESSERT, true));
        menu.save(new MenuItem("Combo Smash + Batata + Refri", "Classic Smash, batata frita e refrigerante", 49.90, MenuCategory.COMBO, true));
        menu.save(new MenuItem("Milk Shake Especial", "Milk shake de ovomaltine (temporariamente indisponível)", 22.90, MenuCategory.DRINK, false));
    }
}
