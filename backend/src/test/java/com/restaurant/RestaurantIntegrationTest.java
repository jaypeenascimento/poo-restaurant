package com.restaurant;

import com.fasterxml.jackson.databind.JsonNode;
import com.restaurant.config.DataInitializer;
import com.restaurant.domain.enums.DeliveryZone;
import com.restaurant.domain.enums.MenuCategory;
import com.restaurant.domain.enums.OrderChannel;
import com.restaurant.domain.enums.OrderType;
import com.restaurant.domain.enums.PaymentMethod;
import com.restaurant.domain.enums.UserRole;
import com.restaurant.domain.model.Coupon;
import com.restaurant.domain.model.Customer;
import com.restaurant.domain.model.DeliveryDriver;
import com.restaurant.domain.model.MenuItem;
import com.restaurant.domain.model.Table;
import com.restaurant.domain.model.User;
import com.restaurant.repository.CouponRepository;
import com.restaurant.repository.MenuItemRepository;
import com.restaurant.repository.OrderRepository;
import com.restaurant.repository.ReviewRepository;
import com.restaurant.repository.TableRepository;
import com.restaurant.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(RestaurantIntegrationTest.TestClockConfig.class)
class RestaurantIntegrationTest extends BaseIntegrationTest {

    @TestConfiguration
    static class TestClockConfig {

        @Bean
        @Primary
        MutableTestClock testClock() {
            return new MutableTestClock(ZoneId.systemDefault());
        }
    }

    @Autowired
    private MutableTestClock testClock;

    @Autowired
    private DataInitializer dataInitializer;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private CouponRepository couponRepository;

    @Autowired
    private TableRepository tableRepository;

    @Autowired
    private MenuItemRepository menuItemRepository;

    @Autowired
    private UserRepository userRepository;

    private User manager;
    private User employee;
    private User driver1;
    private User driver2;
    private User seededCustomer;
    private MenuItem burgerItem;
    private MenuItem unavailableItem;
    private Table table1;

    @BeforeEach
    void resetDatabaseToCleanSeed() {
        testClock.reset();
        reviewRepository.deleteAllInBatch();
        orderRepository.deleteAll();
        couponRepository.deleteAllInBatch();
        tableRepository.deleteAllInBatch();
        menuItemRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();
        dataInitializer.run();

        manager = userRepository.findByEmail("manager@restaurant.com").orElseThrow();
        employee = userRepository.findByEmail("employee@restaurant.com").orElseThrow();
        driver1 = userRepository.findByEmail("driver1@restaurant.com").orElseThrow();
        driver2 = userRepository.findByEmail("driver2@restaurant.com").orElseThrow();
        seededCustomer = userRepository.findByEmail("customer@restaurant.com").orElseThrow();

        List<MenuItem> allMenu = menuItemRepository.findAll();
        burgerItem = allMenu.stream().filter(MenuItem::isAvailable).findFirst().orElseThrow();
        unavailableItem = allMenu.stream().filter(item -> !item.isAvailable()).findFirst().orElseThrow();
        table1 = tableRepository.findAll().stream()
                .filter(t -> t.getNumber() == 1)
                .findFirst()
                .orElseThrow();
    }

    // =========================================================================
    // 1. END-TO-END JOURNEYS (E2E-01 to E2E-05)
    // =========================================================================

    @Test
    void e2e01_deliveryCouponPointsAndReviewJourney() throws Exception {
        // 1. Register Customer A (loyaltyPoints == 0)
        MvcResult registerResult = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of(
                                "name", "Alice Cliente",
                                "email", "alice.e2e01@email.com",
                                "password", "123456",
                                "phone", "11988887777"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.loyaltyPoints").value(0))
                .andReturn();

        JsonNode customerNode = readJson(registerResult);
        String customerAToken = "Bearer " + customerNode.get("token").asText();

        // 2. GET /menu?available=true returns only available items
        mockMvc.perform(get("/menu").param("available", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].available", everyItem(is(true))));

        // Create a R$ 50.00 item so totals and points are clean and deterministic
        UUID item50Id = createMenuItem(50.00, true);

        // 3. POST /orders (DELIVERY, APP, ZONA_SUL, Casa 2, PIX, BEMVINDO10)
        Map<String, Object> orderPayload = orderPayload(
                OrderType.DELIVERY,
                OrderChannel.APP,
                PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item50Id, "quantity", 2, "notes", "Sem cebola"))
        );
        orderPayload.put("deliveryZone", DeliveryZone.ZONA_SUL);
        orderPayload.put("deliveryAddress", "Casa 2");
        orderPayload.put("couponCode", "BEMVINDO10");

        MvcResult createResult = mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, customerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(orderPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.payment.status").value("PENDING"))
                .andExpect(jsonPath("$.deliveryFee").value(10.0))
                .andExpect(jsonPath("$.discountAmount").value(10.0))
                .andExpect(jsonPath("$.finalTotal").value(100.0))
                .andExpect(jsonPath("$.discountType").value("COUPON"))
                .andReturn();

        UUID orderId = UUID.fromString(readJson(createResult).get("id").asText());

        // Coupon currentUses incremented
        mockMvc.perform(get("/coupons/BEMVINDO10")
                        .header(HttpHeaders.AUTHORIZATION, customerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentUses").value(1));

        // 4. Confirm payment -> CONFIRMED + ACCEPTED
        mockMvc.perform(post("/orders/{id}/confirm-payment", orderId)
                        .header(HttpHeaders.AUTHORIZATION, customerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payment.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        // 5. Start preparing -> PREPARING
        mockMvc.perform(post("/orders/{id}/start-preparing", orderId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PREPARING"));

        // 6. Mark ready -> READY
        mockMvc.perform(post("/orders/{id}/mark-ready", orderId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY"));

        // 7. Assign delivery -> OUT_FOR_DELIVERY
        mockMvc.perform(post("/orders/{id}/assign-delivery", orderId)
                        .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OUT_FOR_DELIVERY"));

        // 8. Driver tries to confirm delivery -> 403 AccessDeniedException
        mockMvc.perform(post("/orders/{id}/deliver", orderId)
                        .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));

        // 9. Customer A confirms delivery -> 200 COMPLETED, pointsCredited == true
        mockMvc.perform(post("/orders/{id}/deliver", orderId)
                        .header(HttpHeaders.AUTHORIZATION, customerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.pointsCredited").value(true));

        // 10. GET /users/me -> loyaltyPoints incremented (100.00 / 10 = 10 points)
        mockMvc.perform(get("/users/me")
                        .header(HttpHeaders.AUTHORIZATION, customerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loyaltyPoints").value(10));

        // 11. POST /orders/{id}/review -> 201
        mockMvc.perform(post("/orders/{id}/review", orderId)
                        .header(HttpHeaders.AUTHORIZATION, customerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("rating", 5, "comment", "Ótimo"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.orderId").value(orderId.toString()));

        // 12. Second review -> 400 ReviewNotAllowedException
        mockMvc.perform(post("/orders/{id}/review", orderId)
                        .header(HttpHeaders.AUTHORIZATION, customerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("rating", 4, "comment", "Duplicado"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("ReviewNotAllowedException"));

        // 13. Second order redeeming points (subtotal 50.00 -> 30% cap = 15.00; redeem 10 points = R$ 10.00)
        Map<String, Object> secondOrderPayload = orderPayload(
                OrderType.DELIVERY,
                OrderChannel.APP,
                PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item50Id, "quantity", 1))
        );
        secondOrderPayload.put("deliveryZone", DeliveryZone.CENTRO);
        secondOrderPayload.put("deliveryAddress", "Rua Central");
        secondOrderPayload.put("pointsToRedeem", 10);

        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, customerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(secondOrderPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.discountType").value("LOYALTY_POINTS"))
                .andExpect(jsonPath("$.discountAmount").value(10.0))
                .andExpect(jsonPath("$.pointsRedeemed").value(10))
                .andExpect(jsonPath("$.finalTotal").value(45.0));

        mockMvc.perform(get("/users/me")
                        .header(HttpHeaders.AUTHORIZATION, customerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loyaltyPoints").value(0));
    }

    @Test
    void e2e02_tableOrderAcceptWithoutPriorPaymentAndTableReleaseGuard() throws Exception {
        // 1. Employee creates TableOrder (WAITER, CASH, tableId)
        Map<String, Object> payload = orderPayload(
                OrderType.TABLE,
                OrderChannel.WAITER,
                PaymentMethod.CASH,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))
        );
        payload.put("tableId", table1.getId());

        MvcResult createResult = mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, employeeToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderType").value("TABLE"))
                .andExpect(jsonPath("$.deliveryFee").value(0.0))
                .andExpect(jsonPath("$.payment.status").value("PENDING"))
                .andReturn();

        UUID orderId = UUID.fromString(readJson(createResult).get("id").asText());

        // 2. GET /tables confirms table is OCCUPIED
        mockMvc.perform(get("/tables")
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + table1.getId() + "')].status", hasItem("OCCUPIED")));

        // 3. POST /orders/{id}/accept -> ACCEPTED keeping payment PENDING
        mockMvc.perform(post("/orders/{id}/accept", orderId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.payment.status").value("PENDING"));

        // 4. Release table while order open -> 409 TableUnavailableException
        mockMvc.perform(post("/tables/{id}/release", table1.getId())
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("TableUnavailableException"));

        // 5. start-preparing -> mark-ready -> complete (still PENDING payment)
        mockMvc.perform(post("/orders/{id}/start-preparing", orderId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PREPARING"));

        mockMvc.perform(post("/orders/{id}/mark-ready", orderId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY"));

        mockMvc.perform(post("/orders/{id}/complete", orderId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.payment.status").value("PENDING"));

        // 6. Release table when completed but unpaid -> 409 TableUnavailableException
        mockMvc.perform(post("/tables/{id}/release", table1.getId())
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("TableUnavailableException"));

        // 7. Confirm payment -> CONFIRMED
        mockMvc.perform(post("/orders/{id}/confirm-payment", orderId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payment.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // 8. Release table -> 200 FREE
        mockMvc.perform(post("/tables/{id}/release", table1.getId())
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FREE"));
    }

    @Test
    void e2e03_anonymousTotemAndDisplayBoardJourney() throws Exception {
        // 1. Anonymous TOTEM with CASH -> 400 InvalidPaymentException (RN01)
        Map<String, Object> cashPayload = orderPayload(
                OrderType.PICKUP,
                OrderChannel.TOTEM,
                PaymentMethod.CASH,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))
        );
        cashPayload.put("totemId", "TOTEM-01");

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(cashPayload)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidPaymentException"));

        // 2. Anonymous TOTEM with PIX -> 201 with pickupCode & deliveryFee == 0
        Map<String, Object> pixPayload = orderPayload(
                OrderType.PICKUP,
                OrderChannel.TOTEM,
                PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))
        );
        pixPayload.put("totemId", "TOTEM-01");

        MvcResult createResult = mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(pixPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pickupCode", notNullValue()))
                .andExpect(jsonPath("$.deliveryFee").value(0.0))
                .andExpect(jsonPath("$.customerName").value("Cliente Totem"))
                .andReturn();

        JsonNode created = readJson(createResult);
        UUID orderId = UUID.fromString(created.get("id").asText());
        String orderCode = created.get("orderCode").asText();
        String pickupCode = created.get("pickupCode").asText();

        // 3. Anonymous confirm-payment -> 200 ACCEPTED
        mockMvc.perform(post("/orders/{id}/confirm-payment", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        // 4. GET /orders/display -> not shown yet while ACCEPTED
        mockMvc.perform(get("/orders/display"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem(orderId.toString()))));

        // 5. Start preparing -> PREPARING
        mockMvc.perform(post("/orders/{id}/start-preparing", orderId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PREPARING"));

        // 6. GET /orders/display -> appears with orderCode, pickupCode, Cliente Totem, PREPARING
        mockMvc.perform(get("/orders/display"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + orderId + "')].orderCode", hasItem(orderCode)))
                .andExpect(jsonPath("$[?(@.id == '" + orderId + "')].pickupCode", hasItem(pickupCode)))
                .andExpect(jsonPath("$[?(@.id == '" + orderId + "')].customerName", hasItem("Cliente Totem")))
                .andExpect(jsonPath("$[?(@.id == '" + orderId + "')].status", hasItem("PREPARING")));

        // 7. Mark ready -> READY
        mockMvc.perform(post("/orders/{id}/mark-ready", orderId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY"));

        // 8. GET /orders/display -> appears with READY
        mockMvc.perform(get("/orders/display"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + orderId + "')].status", hasItem("READY")));

        // 9. Complete -> COMPLETED
        mockMvc.perform(post("/orders/{id}/complete", orderId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // 10. GET /orders/display -> disappears
        mockMvc.perform(get("/orders/display"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem(orderId.toString()))));
    }

    @Test
    void e2e04_polymorphicCancellationPenaltyVsDelayedDeliveryExemption() throws Exception {
        UUID item100Id = createMenuItem(100.00, true);

        // Scenario A: PickupOrder (subtotal 100.00) paid -> PREPARING -> cancel -> 30.00 fee, 70.00 refunded
        Map<String, Object> pickupPayload = orderPayload(
                OrderType.PICKUP,
                OrderChannel.APP,
                PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item100Id, "quantity", 1))
        );
        UUID pickupOrderId = createOrderAndGetId(customerToken(), pickupPayload);
        confirmPayment(customerToken(), pickupOrderId);
        startPreparing(pickupOrderId);

        mockMvc.perform(post("/orders/{id}/cancel", pickupOrderId)
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellationFee").value(30.0))
                .andExpect(jsonPath("$.payment.status").value("REFUNDED"))
                .andExpect(jsonPath("$.payment.refundedAmount").value(70.0));

        // Scenario B: DeliveryOrder (subtotal 100.00 + fee 10.00 = 110.00) paid -> OUT_FOR_DELIVERY
        // Advance clock past estimatedDeliveryTime (+2h) -> cancel -> 0.00 fee, 110.00 (100%) refunded
        Map<String, Object> deliveryPayload = orderPayload(
                OrderType.DELIVERY,
                OrderChannel.APP,
                PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item100Id, "quantity", 1))
        );
        deliveryPayload.put("deliveryZone", DeliveryZone.ZONA_SUL);
        deliveryPayload.put("deliveryAddress", "Rua Atrasada");
        UUID deliveryOrderId = createOrderAndGetId(customerToken(), deliveryPayload);
        confirmPayment(customerToken(), deliveryOrderId);
        startPreparing(deliveryOrderId);
        markReady(deliveryOrderId);
        assignDelivery(driver1Token(), deliveryOrderId);

        testClock.advance(Duration.ofHours(2));

        mockMvc.perform(post("/orders/{id}/cancel", deliveryOrderId)
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellationFee").value(0.0))
                .andExpect(jsonPath("$.payment.status").value("REFUNDED"))
                .andExpect(jsonPath("$.payment.refundedAmount").value(110.0));
    }

    @Test
    void e2e05_driverLimitFailureReassignmentAndReportSummary() throws Exception {
        UUID item50Id = createMenuItem(50.00, true);
        int totalToCreate = DeliveryDriver.MAX_CONCURRENT_DELIVERIES + 1;
        UUID[] deliveryOrderIds = new UUID[totalToCreate];

        // 1. Create MAX + 1 paid DeliveryOrders and advance all to READY
        for (int i = 0; i < totalToCreate; i++) {
            Map<String, Object> payload = orderPayload(
                    OrderType.DELIVERY,
                    OrderChannel.APP,
                    PaymentMethod.PIX,
                    List.of(Map.of("menuItemId", item50Id, "quantity", 1))
            );
            payload.put("deliveryZone", DeliveryZone.CENTRO);
            payload.put("deliveryAddress", "Rua Entrega " + (i + 1));
            UUID id = createOrderAndGetId(customerToken(), payload);
            confirmPayment(customerToken(), id);
            startPreparing(id);
            markReady(id);
            deliveryOrderIds[i] = id;
        }

        // 2. Driver A assigns first MAX_CONCURRENT_DELIVERIES orders -> 200 OUT_FOR_DELIVERY
        for (int i = 0; i < DeliveryDriver.MAX_CONCURRENT_DELIVERIES; i++) {
            mockMvc.perform(post("/orders/{id}/assign-delivery", deliveryOrderIds[i])
                            .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("OUT_FOR_DELIVERY"));
        }

        // 3. Driver A attempts extra order -> 400 DeliveryLimitExceededException (RN05)
        mockMvc.perform(post("/orders/{id}/assign-delivery", deliveryOrderIds[DeliveryDriver.MAX_CONCURRENT_DELIVERIES])
                        .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("DeliveryLimitExceededException"));

        // 4. Driver B tries to fail Driver A's order -> 403 AccessDeniedException
        mockMvc.perform(post("/orders/{id}/fail-delivery", deliveryOrderIds[0])
                        .header(HttpHeaders.AUTHORIZATION, driver2Token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("reason", "Tentativa indevida"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));

        // 5. Driver A fails one of their orders -> 200 DELIVERY_FAILED (releases slot)
        mockMvc.perform(post("/orders/{id}/fail-delivery", deliveryOrderIds[0])
                        .header(HttpHeaders.AUTHORIZATION, driver1Token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("reason", "Endereço não localizado"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERY_FAILED"));

        // 6. Driver B assigns the DELIVERY_FAILED order -> 200 OUT_FOR_DELIVERY
        mockMvc.perform(post("/orders/{id}/assign-delivery", deliveryOrderIds[0])
                        .header(HttpHeaders.AUTHORIZATION, driver2Token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OUT_FOR_DELIVERY"))
                .andExpect(jsonPath("$.driverId").value(driver2.getId().toString()));

        // 7. Customer owner confirms delivery -> 200 COMPLETED
        mockMvc.perform(post("/orders/{id}/deliver", deliveryOrderIds[0])
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Fail another of Driver A's active orders so report also shows failedDeliveries == 1
        mockMvc.perform(post("/orders/{id}/fail-delivery", deliveryOrderIds[1])
                        .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERY_FAILED"));

        // 8. GET /reports/summary (MANAGER)
        // 4 paid DeliveryOrders of 55.00 each = 220.00 totalRevenue
        mockMvc.perform(get("/reports/summary")
                        .header(HttpHeaders.AUTHORIZATION, managerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRevenue").value(220.0))
                .andExpect(jsonPath("$.totalOrders").value(4))
                .andExpect(jsonPath("$.revenueByChannel.APP").value(220.0))
                .andExpect(jsonPath("$.revenueByOrderType.DELIVERY").value(220.0))
                .andExpect(jsonPath("$.completedDeliveries").value(1))
                .andExpect(jsonPath("$.failedDeliveries").value(1));
    }

    // =========================================================================
    // 2. ORDERS CREATION, LISTING & DISPLAY (TC-ORD-01 to TC-ORD-18)
    // =========================================================================

    @Test
    void tcOrd01_createDeliveryOrderCalculatesZoneFeesAndFreeAddress() throws Exception {
        UUID item20Id = createMenuItem(20.00, true);

        Map<DeliveryZone, Double> expectedFees = Map.of(
                DeliveryZone.CENTRO, 5.0,
                DeliveryZone.ZONA_SUL, 10.0,
                DeliveryZone.ZONA_NORTE, 20.0
        );

        for (Map.Entry<DeliveryZone, Double> entry : expectedFees.entrySet()) {
            Map<String, Object> payload = orderPayload(
                    OrderType.DELIVERY,
                    OrderChannel.APP,
                    PaymentMethod.CREDIT_CARD,
                    List.of(Map.of("menuItemId", item20Id, "quantity", 2))
            );
            payload.put("deliveryZone", entry.getKey());
            payload.put("deliveryAddress", "Próximo à praça sem número");

            mockMvc.perform(post("/orders")
                            .header(HttpHeaders.AUTHORIZATION, customerToken())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(toJson(payload)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.deliveryFee").value(entry.getValue()))
                    .andExpect(jsonPath("$.deliveryAddress").value("Próximo à praça sem número"))
                    .andExpect(jsonPath("$.items[0].unitPrice").value(20.0))
                    .andExpect(jsonPath("$.finalTotal").value(40.0 + entry.getValue()));
        }
    }

    @Test
    void tcOrd02_createTableOrderZeroFeeAndOccupiesTableByTableIdOrTableNumber() throws Exception {
        Map<String, Object> byIdPayload = orderPayload(
                OrderType.TABLE,
                OrderChannel.WAITER,
                PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))
        );
        byIdPayload.put("tableId", table1.getId());

        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, employeeToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(byIdPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.deliveryFee").value(0.0))
                .andExpect(jsonPath("$.tableId").value(table1.getId().toString()))
                .andExpect(jsonPath("$.tableNumber").value(1));

        // Also validate tableNumber support for /app and /totem clients
        Map<String, Object> byNumberPayload = orderPayload(
                OrderType.TABLE,
                OrderChannel.APP,
                PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))
        );
        byNumberPayload.put("tableNumber", 2);

        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(byNumberPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tableNumber").value(2))
                .andExpect(jsonPath("$.deliveryFee").value(0.0));

        assertEquals("OCCUPIED", tableRepository.findById(table1.getId()).orElseThrow().getStatus().name());
    }

    @Test
    void tcOrd03_createPickupOrderAnonymousTotemGeneratesPickupCode() throws Exception {
        Map<String, Object> payload = orderPayload(
                OrderType.PICKUP,
                OrderChannel.TOTEM,
                PaymentMethod.DEBIT_CARD,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))
        );
        payload.put("totemId", "TOTEM-02");

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderType").value("PICKUP"))
                .andExpect(jsonPath("$.pickupCode", notNullValue()))
                .andExpect(jsonPath("$.totemId").value("TOTEM-02"))
                .andExpect(jsonPath("$.deliveryFee").value(0.0))
                .andExpect(jsonPath("$.customerName").value("Cliente Totem"));
    }

    @Test
    void tcOrd04_cashAllowedInPosAndWaiterChannels() throws Exception {
        Map<String, Object> posPayload = orderPayload(
                OrderType.PICKUP,
                OrderChannel.POS,
                PaymentMethod.CASH,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))
        );
        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, employeeToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(posPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.payment.method").value("CASH"));

        Map<String, Object> waiterPayload = orderPayload(
                OrderType.TABLE,
                OrderChannel.WAITER,
                PaymentMethod.CASH,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))
        );
        waiterPayload.put("tableId", table1.getId());
        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, employeeToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(waiterPayload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.payment.method").value("CASH"));
    }

    @Test
    void tcOrd05_cashRejectedInAppAndTotemChannels() throws Exception {
        Map<String, Object> appPayload = orderPayload(
                OrderType.DELIVERY,
                OrderChannel.APP,
                PaymentMethod.CASH,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))
        );
        appPayload.put("deliveryZone", DeliveryZone.CENTRO);
        appPayload.put("deliveryAddress", "Rua 1");

        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(appPayload)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidPaymentException"));

        Map<String, Object> totemPayload = orderPayload(
                OrderType.PICKUP,
                OrderChannel.TOTEM,
                PaymentMethod.CASH,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))
        );
        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(totemPayload)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidPaymentException"));
    }

    @Test
    void tcOrd06_unavailableMenuItemRejectedWith409() throws Exception {
        Map<String, Object> payload = orderPayload(
                OrderType.PICKUP,
                OrderChannel.TOTEM,
                PaymentMethod.PIX,
                List.of(Map.of("menuItemId", unavailableItem.getId(), "quantity", 1))
        );

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(payload)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("MenuItemUnavailableException"));
    }

    @Test
    void tcOrd07_validCouponAppliesDiscountAndIncrementsUsage() throws Exception {
        UUID item60Id = createMenuItem(60.00, true);
        Map<String, Object> payload = orderPayload(
                OrderType.PICKUP,
                OrderChannel.APP,
                PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item60Id, "quantity", 1))
        );
        payload.put("couponCode", "PROMO20");

        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.discountType").value("COUPON"))
                .andExpect(jsonPath("$.discountAmount").value(12.0))
                .andExpect(jsonPath("$.finalTotal").value(48.0))
                .andExpect(jsonPath("$.couponCode").value("PROMO20"));

        Coupon promo = couponRepository.findByCode("PROMO20").orElseThrow();
        assertEquals(1, promo.getCurrentUses());
    }

    @Test
    void tcOrd08_invalidCouponCasesRejectedWith400() throws Exception {
        UUID item10Id = createMenuItem(10.00, true);
        UUID item100Id = createMenuItem(100.00, true);

        // 1. Below minOrderValue (PROMO20 requires 50.00, subtotal is 10.00)
        Map<String, Object> belowMin = orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item10Id, "quantity", 1))
        );
        belowMin.put("couponCode", "PROMO20");
        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(belowMin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidCouponException"));

        // 2. Inactive coupon
        Coupon toDeactivate = couponRepository.findByCode("BEMVINDO10").orElseThrow();
        mockMvc.perform(patch("/coupons/{id}/deactivate", toDeactivate.getId())
                        .header(HttpHeaders.AUTHORIZATION, managerToken()))
                .andExpect(status().isOk());

        Map<String, Object> inactivePayload = orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item100Id, "quantity", 1))
        );
        inactivePayload.put("couponCode", "BEMVINDO10");
        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(inactivePayload)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidCouponException"));

        // 3. Expired coupon
        couponRepository.save(new Coupon("EXPIRED10", 10.0, 10.0, LocalDateTime.now(testClock).minusDays(1), 10));
        Map<String, Object> expiredPayload = orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item100Id, "quantity", 1))
        );
        expiredPayload.put("couponCode", "EXPIRED10");
        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(expiredPayload)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidCouponException"));

        // 4. Exhausted coupon (maxUses = 1)
        Coupon singleUse = new Coupon("ONCE10", 10.0, 10.0, LocalDateTime.now(testClock).plusDays(10), 1);
        singleUse.incrementUsage();
        couponRepository.save(singleUse);

        Map<String, Object> exhaustedPayload = orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item100Id, "quantity", 1))
        );
        exhaustedPayload.put("couponCode", "ONCE10");
        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(exhaustedPayload)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidCouponException"));
    }

    @Test
    void tcOrd09_loyaltyPointsDiscountUpTo30PercentAndDebitsBalance() throws Exception {
        Customer customer = (Customer) userRepository.findById(seededCustomer.getId()).orElseThrow();
        customer.addPoints(200.0); // 20 points
        userRepository.save(customer);

        UUID item50Id = createMenuItem(50.00, true); // 30% cap = 15.00
        Map<String, Object> payload = orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item50Id, "quantity", 1))
        );
        payload.put("pointsToRedeem", 15);

        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.discountType").value("LOYALTY_POINTS"))
                .andExpect(jsonPath("$.discountAmount").value(15.0))
                .andExpect(jsonPath("$.pointsRedeemed").value(15))
                .andExpect(jsonPath("$.finalTotal").value(35.0));

        Customer updated = (Customer) userRepository.findById(seededCustomer.getId()).orElseThrow();
        assertEquals(5, updated.getLoyaltyPoints());
    }

    @Test
    void tcOrd10_invalidOrderDataRejectedWith400() throws Exception {
        Customer customer = (Customer) userRepository.findById(seededCustomer.getId()).orElseThrow();
        customer.addPoints(500.0); // 50 points
        userRepository.save(customer);

        UUID item50Id = createMenuItem(50.00, true);

        // 1. Coupon + points simultaneously
        Map<String, Object> bothDiscounts = orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item50Id, "quantity", 1))
        );
        bothDiscounts.put("couponCode", "BEMVINDO10");
        bothDiscounts.put("pointsToRedeem", 5);
        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(bothDiscounts)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidDataException"));

        // 2. Empty items list
        Map<String, Object> emptyItems = orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX, List.of()
        );
        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(emptyItems)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidDataException"));

        // 3. Quantity <= 0
        Map<String, Object> badQty = orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item50Id, "quantity", 0))
        );
        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(badQty)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidDataException"));

        // 4. Points exceeding 30% of subtotal (subtotal 50 -> cap 15; ask for 20)
        Map<String, Object> overCap = orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item50Id, "quantity", 1))
        );
        overCap.put("pointsToRedeem", 20);
        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(overCap)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidDataException"));

        // 5. Points exceeding customer balance (balance 50; subtotal 300 -> cap 90; ask for 60)
        Map<String, Object> overBalance = orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item50Id, "quantity", 6))
        );
        overBalance.put("pointsToRedeem", 60);
        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(overBalance)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidDataException"));

        // 6. Null deliveryZone on DELIVERY
        Map<String, Object> missingZone = orderPayload(
                OrderType.DELIVERY, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item50Id, "quantity", 1))
        );
        missingZone.put("deliveryAddress", "Rua Sem Zona");
        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(missingZone)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidDataException"));

        // 7. Driver cannot create order -> 403
        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, driver1Token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(orderPayload(OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                                List.of(Map.of("menuItemId", item50Id, "quantity", 1))))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));
    }

    @Test
    void tcOrd11_nonExistentMenuItemOrTableReturns404() throws Exception {
        Map<String, Object> missingMenu = orderPayload(
                OrderType.PICKUP, OrderChannel.TOTEM, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", UUID.randomUUID(), "quantity", 1))
        );
        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(missingMenu)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("ResourceNotFoundException"));

        Map<String, Object> missingTable = orderPayload(
                OrderType.TABLE, OrderChannel.WAITER, PaymentMethod.CASH,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))
        );
        missingTable.put("tableId", UUID.randomUUID());
        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, employeeToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(missingTable)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("ResourceNotFoundException"));
    }

    @Test
    void tcOrd12_priceSnapshotPreservedAfterMenuItemPriceUpdate() throws Exception {
        UUID itemId = createMenuItem(25.00, true);
        Map<String, Object> payload = orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", itemId, "quantity", 2))
        );
        UUID orderId = createOrderAndGetId(customerToken(), payload);

        // Manager updates menu item price to 99.90
        mockMvc.perform(put("/menu/{id}", itemId)
                        .header(HttpHeaders.AUTHORIZATION, managerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of(
                                "name", "Item Atualizado",
                                "description", "Novo preço",
                                "price", 99.90,
                                "category", MenuCategory.BURGER
                        ))))
                .andExpect(status().isOk());

        // Order preserves original snapshot (25.00 unitPrice, 50.00 finalTotal)
        mockMvc.perform(get("/orders/{id}", orderId)
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].unitPrice").value(25.0))
                .andExpect(jsonPath("$.finalTotal").value(50.0));
    }

    @Test
    void tcOrd13_getOrdersAsCustomerReturnsOnlyOwnOrders() throws Exception {
        String customerBToken = registerCustomer("Bruno B", "bruno.ord13@email.com");

        UUID orderA = createOrderAndGetId(customerToken(), orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))));
        UUID orderB = createOrderAndGetId(customerBToken, orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))));

        mockMvc.perform(get("/orders")
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(orderA.toString()))
                .andExpect(jsonPath("$[*].id", not(hasItem(orderB.toString()))));
    }

    @Test
    void tcOrd14_getOrdersAsEmployeeOrManagerSupportsStatusFilter() throws Exception {
        UUID createdOrder = createOrderAndGetId(customerToken(), orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))));
        UUID acceptedOrder = createOrderAndGetId(customerToken(), orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))));
        confirmPayment(customerToken(), acceptedOrder);

        UUID preparingOrder = createOrderAndGetId(customerToken(), orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))));
        confirmPayment(customerToken(), preparingOrder);
        startPreparing(preparingOrder);

        mockMvc.perform(get("/orders")
                        .param("status", "ACCEPTED,PREPARING")
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(acceptedOrder.toString(), preparingOrder.toString())))
                .andExpect(jsonPath("$[*].id", not(hasItem(createdOrder.toString()))));
    }

    @Test
    void tcOrd15_getOrdersAsDriverReturnsOnlyAvailableAndOwnDeliveryOrders() throws Exception {
        // Local READY pickup order (must NOT be visible to driver)
        UUID pickupReady = createOrderAndGetId(customerToken(), orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))));
        confirmPayment(customerToken(), pickupReady);
        startPreparing(pickupReady);
        markReady(pickupReady);

        // Delivery READY (visible)
        UUID deliveryReady = createReadyDeliveryOrder();
        // Delivery assigned to driver1 (visible to driver1, NOT to driver2)
        UUID deliveryDriver1 = createReadyDeliveryOrder();
        assignDelivery(driver1Token(), deliveryDriver1);
        // Delivery assigned to driver2 (NOT visible to driver1)
        UUID deliveryDriver2 = createReadyDeliveryOrder();
        assignDelivery(driver2Token(), deliveryDriver2);
        // Delivery FAILED (visible)
        UUID deliveryFailed = createReadyDeliveryOrder();
        assignDelivery(driver2Token(), deliveryFailed);
        mockMvc.perform(post("/orders/{id}/fail-delivery", deliveryFailed)
                        .header(HttpHeaders.AUTHORIZATION, driver2Token()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/orders")
                        .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(
                        deliveryReady.toString(),
                        deliveryDriver1.toString(),
                        deliveryFailed.toString()
                )))
                .andExpect(jsonPath("$[*].id", not(hasItem(pickupReady.toString()))))
                .andExpect(jsonPath("$[*].id", not(hasItem(deliveryDriver2.toString()))));
    }

    @Test
    void tcOrd16_and_tcOrd17_getOrderByIdOwnershipChecks() throws Exception {
        String customerBToken = registerCustomer("Carla C", "carla.ord17@email.com");
        UUID orderA = createOrderAndGetId(customerToken(), orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))));

        // TC-ORD-16: Owner, Employee, Manager can view
        mockMvc.perform(get("/orders/{id}", orderA)
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orderA.toString()));

        mockMvc.perform(get("/orders/{id}", orderA)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/orders/{id}", orderA)
                        .header(HttpHeaders.AUTHORIZATION, managerToken()))
                .andExpect(status().isOk());

        // TC-ORD-17: Another customer -> 403
        mockMvc.perform(get("/orders/{id}", orderA)
                        .header(HttpHeaders.AUTHORIZATION, customerBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));
    }

    @Test
    void tcOrd18_getDisplayReturnsOnlyLocalPreparingAndReadyOrders() throws Exception {
        // Excluded: CREATED, ACCEPTED, COMPLETED, CANCELLED, and DeliveryOrder in PREPARING/READY
        UUID pickupCreated = createOrderAndGetId(null, orderPayload(
                OrderType.PICKUP, OrderChannel.TOTEM, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))));

        UUID pickupAccepted = createOrderAndGetId(null, orderPayload(
                OrderType.PICKUP, OrderChannel.TOTEM, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))));
        confirmPayment(null, pickupAccepted);

        UUID pickupPreparing = createOrderAndGetId(null, orderPayload(
                OrderType.PICKUP, OrderChannel.TOTEM, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))));
        confirmPayment(null, pickupPreparing);
        startPreparing(pickupPreparing);

        Map<String, Object> tablePayload = orderPayload(
                OrderType.TABLE, OrderChannel.WAITER, PaymentMethod.CASH,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1)));
        tablePayload.put("tableId", table1.getId());
        UUID tableReady = createOrderAndGetId(employeeToken(), tablePayload);
        mockMvc.perform(post("/orders/{id}/accept", tableReady)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk());
        startPreparing(tableReady);
        markReady(tableReady);

        UUID deliveryPreparing = createOrderAndGetId(customerToken(), deliveryPayload(DeliveryZone.CENTRO));
        confirmPayment(customerToken(), deliveryPreparing);
        startPreparing(deliveryPreparing);

        mockMvc.perform(get("/orders/display"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].id", containsInAnyOrder(pickupPreparing.toString(), tableReady.toString())))
                .andExpect(jsonPath("$[*].id", not(hasItem(pickupCreated.toString()))))
                .andExpect(jsonPath("$[*].id", not(hasItem(pickupAccepted.toString()))))
                .andExpect(jsonPath("$[*].id", not(hasItem(deliveryPreparing.toString()))));
    }

    // =========================================================================
    // 3. STATE MACHINE (TC-FSM-01 to TC-FSM-12)
    // =========================================================================

    @Test
    void tcFsm01_to_tcFsm03_acceptTransitionsAndAuthorization() throws Exception {
        UUID orderId = createOrderAndGetId(customerToken(), orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))));

        // TC-FSM-03: Customer and Driver blocked
        mockMvc.perform(post("/orders/{id}/accept", orderId)
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));

        mockMvc.perform(post("/orders/{id}/accept", orderId)
                        .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));

        // TC-FSM-01: Employee accepts without payment
        mockMvc.perform(post("/orders/{id}/accept", orderId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.payment.status").value("PENDING"));

        // TC-FSM-02: Re-accepting non-CREATED order fails
        mockMvc.perform(post("/orders/{id}/accept", orderId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidStateTransitionException"));
    }

    @Test
    void tcFsm04_to_tcFsm09_startPreparingAndMarkReadyTransitionsAndAuth() throws Exception {
        UUID orderId = createOrderAndGetId(customerToken(), orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))));

        // TC-FSM-05: Jump CREATED -> PREPARING blocked
        mockMvc.perform(post("/orders/{id}/start-preparing", orderId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidStateTransitionException"));

        // TC-FSM-08: Jump CREATED -> READY blocked
        mockMvc.perform(post("/orders/{id}/mark-ready", orderId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidStateTransitionException"));

        confirmPayment(customerToken(), orderId);

        // TC-FSM-08: Jump ACCEPTED -> READY blocked
        mockMvc.perform(post("/orders/{id}/mark-ready", orderId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidStateTransitionException"));

        // TC-FSM-06: Customer and Driver blocked from start-preparing
        mockMvc.perform(post("/orders/{id}/start-preparing", orderId)
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/orders/{id}/start-preparing", orderId)
                        .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                .andExpect(status().isForbidden());

        // TC-FSM-04: ACCEPTED -> PREPARING
        mockMvc.perform(post("/orders/{id}/start-preparing", orderId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PREPARING"));

        // TC-FSM-09: Customer and Driver blocked from mark-ready
        mockMvc.perform(post("/orders/{id}/mark-ready", orderId)
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/orders/{id}/mark-ready", orderId)
                        .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                .andExpect(status().isForbidden());

        // TC-FSM-07: PREPARING -> READY
        mockMvc.perform(post("/orders/{id}/mark-ready", orderId)
                        .header(HttpHeaders.AUTHORIZATION, managerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY"));
    }

    @Test
    void tcFsm10_to_tcFsm12_completeLocalOnlyAndAuthorization() throws Exception {
        UUID item30Id = createMenuItem(30.00, true);
        UUID pickupId = createOrderAndGetId(customerToken(), orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item30Id, "quantity", 1))));
        confirmPayment(customerToken(), pickupId);

        // TC-FSM-11: Cannot complete before READY
        mockMvc.perform(post("/orders/{id}/complete", pickupId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidStateTransitionException"));

        startPreparing(pickupId);
        markReady(pickupId);

        // TC-FSM-12: Customer & Driver blocked
        mockMvc.perform(post("/orders/{id}/complete", pickupId)
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/orders/{id}/complete", pickupId)
                        .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                .andExpect(status().isForbidden());

        // TC-FSM-10: Pickup READY -> COMPLETED and credits points (30.00 -> 3 points)
        mockMvc.perform(post("/orders/{id}/complete", pickupId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.pointsCredited").value(true));

        Customer updated = (Customer) userRepository.findById(seededCustomer.getId()).orElseThrow();
        assertEquals(3, updated.getLoyaltyPoints());

        // TC-FSM-11: DeliveryOrder cannot use /complete
        UUID deliveryReadyId = createReadyDeliveryOrder();
        mockMvc.perform(post("/orders/{id}/complete", deliveryReadyId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidStateTransitionException"));
    }

    // =========================================================================
    // 4. PAYMENT CONFIRMATION (TC-PAY-01 to TC-PAY-05)
    // =========================================================================

    @Test
    void tcPay01_to_tcPay05_confirmPaymentScenarios() throws Exception {
        String customerBToken = registerCustomer("Daniel D", "daniel.pay@email.com");
        UUID item40Id = createMenuItem(40.00, true);

        // TC-PAY-01: CREATED -> CONFIRMED + ACCEPTED
        UUID createdOrder = createOrderAndGetId(customerToken(), orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item40Id, "quantity", 1))));

        // TC-PAY-05: Another customer blocked
        mockMvc.perform(post("/orders/{id}/confirm-payment", createdOrder)
                        .header(HttpHeaders.AUTHORIZATION, customerBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));

        mockMvc.perform(post("/orders/{id}/confirm-payment", createdOrder)
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payment.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        // TC-PAY-04: Confirming already CONFIRMED payment fails
        mockMvc.perform(post("/orders/{id}/confirm-payment", createdOrder)
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidPaymentException"));

        // TC-PAY-04: Confirming payment on CANCELLED order fails
        UUID cancelledOrder = createOrderAndGetId(customerToken(), orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item40Id, "quantity", 1))));
        mockMvc.perform(post("/orders/{id}/cancel", cancelledOrder)
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/orders/{id}/confirm-payment", cancelledOrder)
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidPaymentException"));

        // TC-PAY-02: TableOrder in PREPARING preserves status on confirm-payment
        Map<String, Object> tablePreparingPayload = orderPayload(
                OrderType.TABLE, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item40Id, "quantity", 1)));
        tablePreparingPayload.put("tableId", table1.getId());
        UUID tablePreparingOrder = createOrderAndGetId(customerToken(), tablePreparingPayload);
        mockMvc.perform(post("/orders/{id}/accept", tablePreparingOrder)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk());
        startPreparing(tablePreparingOrder);

        mockMvc.perform(post("/orders/{id}/confirm-payment", tablePreparingOrder)
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payment.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.status").value("PREPARING"));

        // TC-PAY-03: TableOrder already COMPLETED credits points once on confirm-payment
        Map<String, Object> tableCompletedPayload = orderPayload(
                OrderType.TABLE, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item40Id, "quantity", 1)));
        tableCompletedPayload.put("tableNumber", 2);
        UUID tableCompletedOrder = createOrderAndGetId(customerToken(), tableCompletedPayload);
        mockMvc.perform(post("/orders/{id}/accept", tableCompletedOrder)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk());
        startPreparing(tableCompletedOrder);
        markReady(tableCompletedOrder);
        mockMvc.perform(post("/orders/{id}/complete", tableCompletedOrder)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pointsCredited").value(false));

        mockMvc.perform(post("/orders/{id}/confirm-payment", tableCompletedOrder)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payment.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.pointsCredited").value(true));

        Customer updated = (Customer) userRepository.findById(seededCustomer.getId()).orElseThrow();
        assertEquals(4, updated.getLoyaltyPoints());
    }

    // =========================================================================
    // 5. DELIVERY OPERATIONS (TC-DEL-01 to TC-DEL-10)
    // =========================================================================

    @Test
    void tcDel01_to_tcDel04_assignDeliveryRulesAndAuth() throws Exception {
        UUID readyDelivery = createReadyDeliveryOrder();

        // TC-DEL-04: Non-drivers blocked
        mockMvc.perform(post("/orders/{id}/assign-delivery", readyDelivery)
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/orders/{id}/assign-delivery", readyDelivery)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/orders/{id}/assign-delivery", readyDelivery)
                        .header(HttpHeaders.AUTHORIZATION, managerToken()))
                .andExpect(status().isForbidden());

        // TC-DEL-03: PickupOrder cannot be assigned for delivery
        UUID pickupReady = createOrderAndGetId(customerToken(), orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))));
        confirmPayment(customerToken(), pickupReady);
        startPreparing(pickupReady);
        markReady(pickupReady);

        mockMvc.perform(post("/orders/{id}/assign-delivery", pickupReady)
                        .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidStateTransitionException"));

        // TC-DEL-03: DeliveryOrder in PREPARING cannot be assigned
        UUID deliveryNotReady = createOrderAndGetId(customerToken(), deliveryPayload(DeliveryZone.CENTRO));
        confirmPayment(customerToken(), deliveryNotReady);
        startPreparing(deliveryNotReady);
        mockMvc.perform(post("/orders/{id}/assign-delivery", deliveryNotReady)
                        .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidStateTransitionException"));

        // TC-DEL-01 & TC-DEL-02: Assign up to MAX_CONCURRENT_DELIVERIES, reject next
        assignDelivery(driver1Token(), readyDelivery);
        for (int i = 1; i < DeliveryDriver.MAX_CONCURRENT_DELIVERIES; i++) {
            assignDelivery(driver1Token(), createReadyDeliveryOrder());
        }
        UUID overflowOrder = createReadyDeliveryOrder();
        mockMvc.perform(post("/orders/{id}/assign-delivery", overflowOrder)
                        .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("DeliveryLimitExceededException"));
    }

    @Test
    void tcDel05_to_tcDel10_deliverAndFailDeliveryRulesAndAuth() throws Exception {
        String customerBToken = registerCustomer("Elena E", "elena.del@email.com");
        UUID deliveryReady = createReadyDeliveryOrder();

        // TC-DEL-07: Deliver before OUT_FOR_DELIVERY fails
        mockMvc.perform(post("/orders/{id}/deliver", deliveryReady)
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidStateTransitionException"));

        // TC-DEL-10: Fail delivery before OUT_FOR_DELIVERY fails
        mockMvc.perform(post("/orders/{id}/fail-delivery", deliveryReady)
                        .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidStateTransitionException"));

        assignDelivery(driver1Token(), deliveryReady);

        // TC-DEL-06: Driver, Employee, other Customer blocked from /deliver
        mockMvc.perform(post("/orders/{id}/deliver", deliveryReady)
                        .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));
        mockMvc.perform(post("/orders/{id}/deliver", deliveryReady)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/orders/{id}/deliver", deliveryReady)
                        .header(HttpHeaders.AUTHORIZATION, customerBToken))
                .andExpect(status().isForbidden());

        // TC-DEL-09: Other driver, customer, employee blocked from /fail-delivery
        mockMvc.perform(post("/orders/{id}/fail-delivery", deliveryReady)
                        .header(HttpHeaders.AUTHORIZATION, driver2Token()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/orders/{id}/fail-delivery", deliveryReady)
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/orders/{id}/fail-delivery", deliveryReady)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isForbidden());

        // TC-DEL-08: Assigned driver fails delivery without body -> 200 DELIVERY_FAILED & releases slot
        mockMvc.perform(post("/orders/{id}/fail-delivery", deliveryReady)
                        .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERY_FAILED"));
        assertEquals(0, ((DeliveryDriver) userRepository.findById(driver1.getId()).orElseThrow()).getActiveDeliveries());

        // Reassign to driver2, then Manager confirms delivery (TC-DEL-05)
        assignDelivery(driver2Token(), deliveryReady);
        mockMvc.perform(post("/orders/{id}/deliver", deliveryReady)
                        .header(HttpHeaders.AUTHORIZATION, managerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.pointsCredited").value(true));
        assertEquals(0, ((DeliveryDriver) userRepository.findById(driver2.getId()).orElseThrow()).getActiveDeliveries());
    }

    // =========================================================================
    // 6. CANCELLATION (TC-CAN-01 to TC-CAN-05)
    // =========================================================================

    @Test
    void tcCan01_to_tcCan05_cancellationRulesAndAuthorization() throws Exception {
        String customerBToken = registerCustomer("Felipe F", "felipe.can@email.com");
        UUID item100Id = createMenuItem(100.00, true);

        // TC-CAN-01: Cancel in ACCEPTED -> 0 fee, full refund
        UUID acceptedOrder = createOrderAndGetId(customerToken(), orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item100Id, "quantity", 1))));
        confirmPayment(customerToken(), acceptedOrder);

        // TC-CAN-05: Other customer & driver blocked
        mockMvc.perform(post("/orders/{id}/cancel", acceptedOrder)
                        .header(HttpHeaders.AUTHORIZATION, customerBToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/orders/{id}/cancel", acceptedOrder)
                        .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/orders/{id}/cancel", acceptedOrder)
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellationFee").value(0.0))
                .andExpect(jsonPath("$.payment.status").value("REFUNDED"))
                .andExpect(jsonPath("$.payment.refundedAmount").value(100.0));

        // TC-CAN-04: Cancel already CANCELLED fails
        mockMvc.perform(post("/orders/{id}/cancel", acceptedOrder)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidStateTransitionException"));

        // TC-CAN-02: Cancel in PREPARING -> 30% fee, 70% refund
        UUID preparingOrder = createOrderAndGetId(customerToken(), orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item100Id, "quantity", 1))));
        confirmPayment(customerToken(), preparingOrder);
        startPreparing(preparingOrder);

        mockMvc.perform(post("/orders/{id}/cancel", preparingOrder)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancellationFee").value(30.0))
                .andExpect(jsonPath("$.payment.refundedAmount").value(70.0));

        // TC-CAN-03: Cancel delayed DeliveryOrder -> 0 fee, 100% refund
        Map<String, Object> delayedPayload = orderPayload(
                OrderType.DELIVERY, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item100Id, "quantity", 1)));
        delayedPayload.put("deliveryZone", DeliveryZone.ZONA_NORTE); // +20.00 -> 120.00
        delayedPayload.put("deliveryAddress", "Av Norte");
        UUID delayedDelivery = createOrderAndGetId(customerToken(), delayedPayload);
        confirmPayment(customerToken(), delayedDelivery);
        startPreparing(delayedDelivery);
        testClock.advance(Duration.ofHours(1));

        mockMvc.perform(post("/orders/{id}/cancel", delayedDelivery)
                        .header(HttpHeaders.AUTHORIZATION, managerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancellationFee").value(0.0))
                .andExpect(jsonPath("$.payment.refundedAmount").value(120.0));

        // TC-CAN-04: Cancel COMPLETED fails
        UUID completedOrder = createOrderAndGetId(customerToken(), orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item100Id, "quantity", 1))));
        confirmPayment(customerToken(), completedOrder);
        startPreparing(completedOrder);
        markReady(completedOrder);
        mockMvc.perform(post("/orders/{id}/complete", completedOrder)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk());

        mockMvc.perform(post("/orders/{id}/cancel", completedOrder)
                        .header(HttpHeaders.AUTHORIZATION, managerToken()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidStateTransitionException"));
    }

    @Test
    void forgedTokenRolesAreRejectedAgainstDatabaseInPaymentDeliverAndCancel() throws Exception {
        String forgedManagerFromCustomer = bearerToken(seededCustomer.getId(), UserRole.MANAGER);
        String forgedEmployeeFromCustomer = bearerToken(seededCustomer.getId(), UserRole.EMPLOYEE);
        String forgedManagerFromEmployee = bearerToken(employee.getId(), UserRole.MANAGER);

        UUID unpaidOrder = createOrderAndGetId(customerToken(), orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))));

        // Forged EMPLOYEE/MANAGER token cannot confirm payment
        mockMvc.perform(post("/orders/{id}/confirm-payment", unpaidOrder)
                        .header(HttpHeaders.AUTHORIZATION, forgedEmployeeFromCustomer))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));

        mockMvc.perform(post("/orders/{id}/confirm-payment", unpaidOrder)
                        .header(HttpHeaders.AUTHORIZATION, forgedManagerFromEmployee))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));

        // Forged EMPLOYEE/MANAGER token cannot cancel
        mockMvc.perform(post("/orders/{id}/cancel", unpaidOrder)
                        .header(HttpHeaders.AUTHORIZATION, forgedEmployeeFromCustomer))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));

        mockMvc.perform(post("/orders/{id}/cancel", unpaidOrder)
                        .header(HttpHeaders.AUTHORIZATION, forgedManagerFromEmployee))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));

        // Forged MANAGER token (from customer or employee) cannot confirm delivery
        UUID deliveryReady = createReadyDeliveryOrder();
        assignDelivery(driver1Token(), deliveryReady);

        mockMvc.perform(post("/orders/{id}/deliver", deliveryReady)
                        .header(HttpHeaders.AUTHORIZATION, forgedManagerFromCustomer))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));

        mockMvc.perform(post("/orders/{id}/deliver", deliveryReady)
                        .header(HttpHeaders.AUTHORIZATION, forgedManagerFromEmployee))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));
    }

    @Test
    void nonExistentManagerAndEmployeeTokensAreRejectedAcrossOrderActions() throws Exception {
        String nonExistentManager = bearerToken(UUID.randomUUID(), UserRole.MANAGER);
        String nonExistentEmployee = bearerToken(UUID.randomUUID(), UserRole.EMPLOYEE);

        UUID orderId = createOrderAndGetId(customerToken(), orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))));

        // Non-existent MANAGER attempting administrative operations
        mockMvc.perform(post("/orders/{id}/confirm-payment", orderId)
                        .header(HttpHeaders.AUTHORIZATION, nonExistentManager))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));

        mockMvc.perform(post("/orders/{id}/accept", orderId)
                        .header(HttpHeaders.AUTHORIZATION, nonExistentManager))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));

        mockMvc.perform(post("/orders/{id}/cancel", orderId)
                        .header(HttpHeaders.AUTHORIZATION, nonExistentManager))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));

        // Non-existent EMPLOYEE attempting to cancel an order
        mockMvc.perform(post("/orders/{id}/cancel", orderId)
                        .header(HttpHeaders.AUTHORIZATION, nonExistentEmployee))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));

        // Non-existent MANAGER attempting to deliver a READY/OUT_FOR_DELIVERY order
        UUID deliveryReady = createReadyDeliveryOrder();
        assignDelivery(driver1Token(), deliveryReady);
        mockMvc.perform(post("/orders/{id}/deliver", deliveryReady)
                        .header(HttpHeaders.AUTHORIZATION, nonExistentManager))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));
    }

    @Test
    void deliveryDriverCannotConfirmAnonymousTotemPayment() throws Exception {
        UUID totemOrderId = createOrderAndGetId(null, orderPayload(
                OrderType.PICKUP, OrderChannel.TOTEM, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))));

        mockMvc.perform(post("/orders/{id}/confirm-payment", totemOrderId)
                        .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));
    }

    @Test
    void posAndWaiterOrdersWithoutCustomerDoNotReceiveClienteTotemLabel() throws Exception {
        // POS order without customer
        MvcResult posCreate = mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, employeeToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(orderPayload(
                                OrderType.PICKUP, OrderChannel.POS, PaymentMethod.CASH,
                                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))))))
                .andExpect(status().isCreated())
                .andReturn();
        UUID posOrderId = UUID.fromString(readJson(posCreate).get("id").asText());
        assertEquals(true, readJson(posCreate).get("customerName").isNull());

        // WAITER order without customer
        Map<String, Object> waiterPayload = orderPayload(
                OrderType.TABLE, OrderChannel.WAITER, PaymentMethod.CASH,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1)));
        waiterPayload.put("tableId", table1.getId());
        MvcResult waiterCreate = mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, employeeToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(waiterPayload)))
                .andExpect(status().isCreated())
                .andReturn();
        UUID waiterOrderId = UUID.fromString(readJson(waiterCreate).get("id").asText());
        assertEquals(true, readJson(waiterCreate).get("customerName").isNull());

        // Advance both to PREPARING so they appear on /orders/display
        mockMvc.perform(post("/orders/{id}/accept", posOrderId).header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk());
        startPreparing(posOrderId);
        mockMvc.perform(post("/orders/{id}/accept", waiterOrderId).header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk());
        startPreparing(waiterOrderId);

        MvcResult displayResult = mockMvc.perform(get("/orders/display"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode displayArray = readJson(displayResult);
        for (JsonNode node : displayArray) {
            UUID id = UUID.fromString(node.get("id").asText());
            if (id.equals(posOrderId) || id.equals(waiterOrderId)) {
                assertEquals(true, node.get("customerName").isNull());
            }
        }
    }

    // =========================================================================
    // 7. REVIEWS (TC-REV-01 to TC-REV-05)
    // =========================================================================

    @Test
    void tcRev01_to_tcRev05_reviewValidationAndAuth() throws Exception {
        String customerBToken = registerCustomer("Gabi G", "gabi.rev@email.com");
        UUID pickupId = createOrderAndGetId(customerToken(), orderPayload(
                OrderType.PICKUP, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))));

        // TC-REV-02: Non-completed order blocked
        mockMvc.perform(post("/orders/{id}/review", pickupId)
                        .header(HttpHeaders.AUTHORIZATION, customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("rating", 5, "comment", "Cedo demais"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("ReviewNotAllowedException"));

        confirmPayment(customerToken(), pickupId);
        startPreparing(pickupId);
        markReady(pickupId);
        mockMvc.perform(post("/orders/{id}/complete", pickupId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk());

        // TC-REV-05: Other customer & internal roles blocked
        mockMvc.perform(post("/orders/{id}/review", pickupId)
                        .header(HttpHeaders.AUTHORIZATION, customerBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("rating", 5, "comment", "Outro cliente"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/orders/{id}/review", pickupId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("rating", 5, "comment", "Employee"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/orders/{id}/review", pickupId)
                        .header(HttpHeaders.AUTHORIZATION, managerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("rating", 5, "comment", "Manager"))))
                .andExpect(status().isForbidden());

        // TC-REV-04: Rating out of range (0 and 6) -> 400 InvalidDataException
        mockMvc.perform(post("/orders/{id}/review", pickupId)
                        .header(HttpHeaders.AUTHORIZATION, customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("rating", 0, "comment", "Nota zero"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidDataException"));

        mockMvc.perform(post("/orders/{id}/review", pickupId)
                        .header(HttpHeaders.AUTHORIZATION, customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("rating", 6, "comment", "Nota seis"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidDataException"));

        // TC-REV-01: Valid review -> 201 Created
        mockMvc.perform(post("/orders/{id}/review", pickupId)
                        .header(HttpHeaders.AUTHORIZATION, customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("rating", 5, "comment", "Excelente"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rating").value(5))
                .andExpect(jsonPath("$.comment").value("Excelente"))
                .andExpect(jsonPath("$.createdAt", notNullValue()));

        // TC-REV-03: Second review -> 400 ReviewNotAllowedException
        mockMvc.perform(post("/orders/{id}/review", pickupId)
                        .header(HttpHeaders.AUTHORIZATION, customerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of("rating", 4, "comment", "Segunda"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("ReviewNotAllowedException"));
    }

    // =========================================================================
    // 8. REPORTS (TC-REP-01 to TC-REP-02)
    // =========================================================================

    @Test
    void tcRep01_and_tcRep02_reportSummaryAggregatesAndAuthorization() throws Exception {
        // TC-REP-02: Non-managers blocked
        mockMvc.perform(get("/reports/summary")
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("AccessDeniedException"));
        mockMvc.perform(get("/reports/summary")
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/reports/summary")
                        .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                .andExpect(status().isForbidden());

        UUID item50Id = createMenuItem(50.00, true);

        // 1. Paid completed DeliveryOrder via APP (50 + 10 = 60.00)
        Map<String, Object> del1 = orderPayload(OrderType.DELIVERY, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item50Id, "quantity", 1)));
        del1.put("deliveryZone", DeliveryZone.ZONA_SUL);
        del1.put("deliveryAddress", "Rua 1");
        UUID del1Id = createOrderAndGetId(customerToken(), del1);
        confirmPayment(customerToken(), del1Id);
        startPreparing(del1Id);
        markReady(del1Id);
        assignDelivery(driver1Token(), del1Id);
        mockMvc.perform(post("/orders/{id}/deliver", del1Id)
                        .header(HttpHeaders.AUTHORIZATION, customerToken()))
                .andExpect(status().isOk());

        // 2. Paid failed DeliveryOrder via APP (50 + 5 = 55.00)
        Map<String, Object> del2 = orderPayload(OrderType.DELIVERY, OrderChannel.APP, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item50Id, "quantity", 1)));
        del2.put("deliveryZone", DeliveryZone.CENTRO);
        del2.put("deliveryAddress", "Rua 2");
        UUID del2Id = createOrderAndGetId(customerToken(), del2);
        confirmPayment(customerToken(), del2Id);
        startPreparing(del2Id);
        markReady(del2Id);
        assignDelivery(driver1Token(), del2Id);
        mockMvc.perform(post("/orders/{id}/fail-delivery", del2Id)
                        .header(HttpHeaders.AUTHORIZATION, driver1Token()))
                .andExpect(status().isOk());

        // 3. Paid PickupOrder via TOTEM (50.00)
        UUID totemId = createOrderAndGetId(null, orderPayload(OrderType.PICKUP, OrderChannel.TOTEM, PaymentMethod.PIX,
                List.of(Map.of("menuItemId", item50Id, "quantity", 1))));
        confirmPayment(null, totemId);

        // 4. Paid TableOrder via WAITER (50.00)
        Map<String, Object> waiterOrder = orderPayload(OrderType.TABLE, OrderChannel.WAITER, PaymentMethod.CASH,
                List.of(Map.of("menuItemId", item50Id, "quantity", 1)));
        waiterOrder.put("tableId", table1.getId());
        UUID waiterOrderId = createOrderAndGetId(employeeToken(), waiterOrder);
        confirmPayment(employeeToken(), waiterOrderId);

        // 5. Unpaid order (must NOT count in revenue)
        createOrderAndGetId(employeeToken(), orderPayload(OrderType.PICKUP, OrderChannel.POS, PaymentMethod.CASH,
                List.of(Map.of("menuItemId", item50Id, "quantity", 1))));

        // TC-REP-01: Verify exact aggregates (60 + 55 + 50 + 50 = 215.00 across 4 confirmed orders)
        mockMvc.perform(get("/reports/summary")
                        .header(HttpHeaders.AUTHORIZATION, managerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRevenue").value(215.0))
                .andExpect(jsonPath("$.totalOrders").value(4))
                .andExpect(jsonPath("$.revenueByChannel.APP").value(115.0))
                .andExpect(jsonPath("$.revenueByChannel.TOTEM").value(50.0))
                .andExpect(jsonPath("$.revenueByChannel.WAITER").value(50.0))
                .andExpect(jsonPath("$.revenueByChannel.POS").value(0.0))
                .andExpect(jsonPath("$.revenueByOrderType.DELIVERY").value(115.0))
                .andExpect(jsonPath("$.revenueByOrderType.PICKUP").value(50.0))
                .andExpect(jsonPath("$.revenueByOrderType.TABLE").value(50.0))
                .andExpect(jsonPath("$.completedDeliveries").value(1))
                .andExpect(jsonPath("$.failedDeliveries").value(1));
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    private String managerToken() {
        return bearerToken(manager.getId(), UserRole.MANAGER);
    }

    private String employeeToken() {
        return bearerToken(employee.getId(), UserRole.EMPLOYEE);
    }

    private String driver1Token() {
        return bearerToken(driver1.getId(), UserRole.DELIVERY_DRIVER);
    }

    private String driver2Token() {
        return bearerToken(driver2.getId(), UserRole.DELIVERY_DRIVER);
    }

    private String customerToken() {
        return bearerToken(seededCustomer.getId(), UserRole.CUSTOMER);
    }

    private String registerCustomer(String name, String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of(
                                "name", name,
                                "email", email,
                                "password", "123456",
                                "phone", "11999991111"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return "Bearer " + readJson(result).get("token").asText();
    }

    private UUID createMenuItem(double price, boolean available) throws Exception {
        MvcResult result = mockMvc.perform(post("/menu")
                        .header(HttpHeaders.AUTHORIZATION, managerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(Map.of(
                                "name", "Item " + price,
                                "description", "Item de teste",
                                "price", price,
                                "category", MenuCategory.BURGER,
                                "available", available
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(readJson(result).get("id").asText());
    }

    private Map<String, Object> orderPayload(OrderType type, OrderChannel channel,
                                             PaymentMethod method, List<Map<String, Object>> items) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("orderType", type);
        payload.put("channel", channel);
        payload.put("paymentMethod", method);
        payload.put("items", items);
        return payload;
    }

    private Map<String, Object> deliveryPayload(DeliveryZone zone) {
        Map<String, Object> payload = orderPayload(
                OrderType.DELIVERY,
                OrderChannel.APP,
                PaymentMethod.PIX,
                List.of(Map.of("menuItemId", burgerItem.getId(), "quantity", 1))
        );
        payload.put("deliveryZone", zone);
        payload.put("deliveryAddress", "Rua Teste Delivery");
        return payload;
    }

    private UUID createOrderAndGetId(String authHeader, Map<String, Object> payload) throws Exception {
        var req = post("/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(payload));
        if (authHeader != null) {
            req.header(HttpHeaders.AUTHORIZATION, authHeader);
        }
        MvcResult result = mockMvc.perform(req)
                .andExpect(status().isCreated())
                .andReturn();
        UUID id = UUID.fromString(readJson(result).get("id").asText());
        assertNotNull(id);
        return id;
    }

    private UUID createReadyDeliveryOrder() throws Exception {
        UUID id = createOrderAndGetId(customerToken(), deliveryPayload(DeliveryZone.CENTRO));
        confirmPayment(customerToken(), id);
        startPreparing(id);
        markReady(id);
        return id;
    }

    private void confirmPayment(String authHeader, UUID orderId) throws Exception {
        var req = post("/orders/{id}/confirm-payment", orderId);
        if (authHeader != null) {
            req.header(HttpHeaders.AUTHORIZATION, authHeader);
        }
        mockMvc.perform(req).andExpect(status().isOk());
    }

    private void startPreparing(UUID orderId) throws Exception {
        mockMvc.perform(post("/orders/{id}/start-preparing", orderId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk());
    }

    private void markReady(UUID orderId) throws Exception {
        mockMvc.perform(post("/orders/{id}/mark-ready", orderId)
                        .header(HttpHeaders.AUTHORIZATION, employeeToken()))
                .andExpect(status().isOk());
    }

    private void assignDelivery(String driverToken, UUID orderId) throws Exception {
        mockMvc.perform(post("/orders/{id}/assign-delivery", orderId)
                        .header(HttpHeaders.AUTHORIZATION, driverToken))
                .andExpect(status().isOk());
    }

    private JsonNode readJson(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
