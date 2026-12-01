package com.restaurant;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.restaurant.domain.enums.OrderChannel;
import com.restaurant.domain.enums.OrderStatus;
import com.restaurant.domain.enums.PaymentMethod;
import com.restaurant.domain.model.MenuItem;
import com.restaurant.domain.model.Table;
import com.restaurant.domain.model.TableOrder;
import com.restaurant.repository.MenuItemRepository;
import com.restaurant.repository.OrderRepository;
import com.restaurant.repository.TableRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** TC-AUTH-*, TC-MENU-*, TC-TAB-* and TC-CPN-* from TEST_SPEC.md. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class CatalogAndAuthIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;
    @Autowired OrderRepository orders;
    @Autowired TableRepository tables;
    @Autowired MenuItemRepository menu;
    @Autowired PlatformTransactionManager tm;

    private static final AtomicInteger NEXT_NUMBER = new AtomicInteger(1000);

    // ------------------------------------------------------------------ helpers

    private ResultActions call(HttpMethod method, String url, String token, Object body) throws Exception {
        MockHttpServletRequestBuilder b = request(method, url);
        if (token != null) {
            b.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            b.contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(body));
        }
        return mvc.perform(b);
    }

    private JsonNode json(ResultActions a) throws Exception {
        return om.readTree(a.andReturn().getResponse().getContentAsString());
    }

    private JsonNode login(String email) throws Exception {
        return json(call(HttpMethod.POST, "/auth/login", null, Map.of("email", email, "password", "123456"))
                .andExpect(status().isOk()));
    }

    private String token(String email) throws Exception {
        return login(email).get("token").asText();
    }

    private String manager() throws Exception { return token("manager@restaurant.com"); }
    private String employee() throws Exception { return token("employee@restaurant.com"); }
    private String driver() throws Exception { return token("driver1@restaurant.com"); }
    private String customer() throws Exception { return token("customer@restaurant.com"); }

    private Map<String, Object> menuBody(String name, double price) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", name);
        m.put("description", "desc");
        m.put("price", price);
        m.put("category", "BURGER");
        return m;
    }

    private String createMenuItem() throws Exception {
        return json(call(HttpMethod.POST, "/menu", manager(), menuBody("Item " + UUID.randomUUID(), 10.0))
                .andExpect(status().isCreated())).get("id").asText();
    }

    private Map<String, Object> couponBody(String code, double pct, double min, int maxUses) {
        Map<String, Object> m = new HashMap<>();
        m.put("code", code);
        m.put("discountPercentage", pct);
        m.put("minOrderValue", min);
        m.put("validUntil", LocalDateTime.now().plusDays(30).withNano(0).toString());
        m.put("maxUses", maxUses);
        return m;
    }

    private String uniqueCode() {
        return "T" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private String createCoupon() throws Exception {
        return json(call(HttpMethod.POST, "/coupons", manager(), couponBody(uniqueCode(), 10, 0, 5))
                .andExpect(status().isCreated())).get("id").asText();
    }

    private String createTable() throws Exception {
        Map<String, Object> body = Map.of("number", NEXT_NUMBER.incrementAndGet(), "capacity", 4);
        return json(call(HttpMethod.POST, "/tables", manager(), body).andExpect(status().isCreated())).get("id").asText();
    }

    /** Builds a TableOrder straight through the domain (the order API belongs to another task). */
    private void createTableOrder(String tableId, OrderStatus target, boolean paid) {
        new TransactionTemplate(tm).executeWithoutResult(s -> {
            Table table = tables.findById(UUID.fromString(tableId)).orElseThrow();
            LocalDateTime now = LocalDateTime.now();
            TableOrder o = new TableOrder(OrderChannel.WAITER, null, PaymentMethod.CASH, table, now);
            MenuItem item = menu.findByAvailableTrue().get(0);
            o.addItem(item, 1, null);
            if (paid) {
                o.confirmPayment(now);
            }
            for (OrderStatus step : List.of(OrderStatus.ACCEPTED, OrderStatus.PREPARING, OrderStatus.READY, OrderStatus.COMPLETED)) {
                if (o.getStatus() == target) {
                    break;
                }
                if (o.getStatus().ordinal() >= step.ordinal()) {
                    continue;
                }
                o.transitionTo(step);
            }
            orders.save(o);
            tables.save(table);
        });
    }

    private void forbiddenFor(HttpMethod m, String url, Object body, String... tokens) throws Exception {
        for (String t : tokens) {
            call(m, url, t, body).andExpect(status().isForbidden());
        }
    }

    // ------------------------------------------------------------------ AUTH

    @Test
    void TC_AUTH_01_register_creates_customer() throws Exception {
        String email = "u" + UUID.randomUUID() + "@mail.com";
        Map<String, Object> body = Map.of("name", "Maria", "email", email, "password", "123456", "phone", "11988887777");
        ResultActions r = call(HttpMethod.POST, "/auth/register", null, body).andExpect(status().isCreated());
        JsonNode n = json(r);
        assertTrue(n.get("token").asText().endsWith(":CUSTOMER"));
        assertEquals("CUSTOMER", n.get("role").asText());
        assertEquals(0, n.get("loyaltyPoints").asInt());
        assertEquals(n.get("userId").asText() + ":CUSTOMER", n.get("token").asText());
    }

    @Test
    void TC_AUTH_02_register_rejects_duplicate_email_and_missing_fields() throws Exception {
        call(HttpMethod.POST, "/auth/register", null,
                Map.of("name", "Dup", "email", "customer@restaurant.com", "password", "123456"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidDataException"));
        call(HttpMethod.POST, "/auth/register", null, Map.of("email", "x@y.com", "password", "123456"))
                .andExpect(status().isBadRequest());
        call(HttpMethod.POST, "/auth/register", null, Map.of("name", "N", "email", "x@y.com"))
                .andExpect(status().isBadRequest());
        call(HttpMethod.POST, "/auth/register", null, Map.of("name", "N", "password", "123456"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void TC_AUTH_03_login_success() throws Exception {
        JsonNode c = login("customer@restaurant.com");
        assertEquals("CUSTOMER", c.get("role").asText());
        assertTrue(c.get("token").asText().endsWith(":CUSTOMER"));
        assertTrue(c.hasNonNull("loyaltyPoints"));
        JsonNode m = login("manager@restaurant.com");
        assertEquals("MANAGER", m.get("role").asText());
        assertTrue(m.get("loyaltyPoints").isNull());
    }

    @Test
    void TC_AUTH_04_login_rejects_wrong_password_or_unknown_email() throws Exception {
        call(HttpMethod.POST, "/auth/login", null, Map.of("email", "customer@restaurant.com", "password", "wrong"))
                .andExpect(status().is4xxClientError());
        call(HttpMethod.POST, "/auth/login", null, Map.of("email", "nobody@restaurant.com", "password", "123456"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void TC_AUTH_05_me_returns_authenticated_user() throws Exception {
        JsonNode n = json(call(HttpMethod.GET, "/users/me", customer(), null).andExpect(status().isOk()));
        assertEquals("customer@restaurant.com", n.get("email").asText());
        assertEquals("CUSTOMER", n.get("role").asText());
        assertEquals("11999990000", n.get("phone").asText());
        JsonNode e = json(call(HttpMethod.GET, "/users/me", employee(), null).andExpect(status().isOk()));
        assertEquals("EMP-001", e.get("employeeCode").asText());
        JsonNode d = json(call(HttpMethod.GET, "/users/me", driver(), null).andExpect(status().isOk()));
        assertEquals(0, d.get("activeDeliveries").asInt());
    }

    @Test
    void TC_AUTH_06_me_rejects_missing_or_malformed_header() throws Exception {
        call(HttpMethod.GET, "/users/me", null, null).andExpect(status().is4xxClientError());
        call(HttpMethod.GET, "/users/me", "garbage", null).andExpect(status().is4xxClientError());
    }

    // ------------------------------------------------------------------ MENU

    @Test
    void TC_MENU_01_list_returns_available_and_unavailable() throws Exception {
        JsonNode all = json(call(HttpMethod.GET, "/menu", null, null).andExpect(status().isOk()));
        assertTrue(all.size() >= 8);
        boolean hasUnavailable = false;
        for (JsonNode i : all) {
            hasUnavailable |= !i.get("available").asBoolean();
        }
        assertTrue(hasUnavailable);
    }

    @Test
    void TC_MENU_02_list_filters_available_only() throws Exception {
        JsonNode available = json(call(HttpMethod.GET, "/menu?available=true", null, null).andExpect(status().isOk()));
        assertTrue(available.size() >= 1);
        for (JsonNode i : available) {
            assertTrue(i.get("available").asBoolean());
        }
    }

    @Test
    void TC_MENU_03_manager_creates_item() throws Exception {
        call(HttpMethod.POST, "/menu", manager(), menuBody("Novo Burger", 25.5))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.price").value(25.5))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void TC_MENU_04_create_rejects_invalid_price_or_name() throws Exception {
        call(HttpMethod.POST, "/menu", manager(), menuBody("Zero", 0)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidDataException"));
        call(HttpMethod.POST, "/menu", manager(), menuBody("Negativo", -5)).andExpect(status().isBadRequest());
        call(HttpMethod.POST, "/menu", manager(), menuBody("  ", 10)).andExpect(status().isBadRequest());
    }

    @Test
    void TC_MENU_05_create_forbidden_for_non_managers() throws Exception {
        forbiddenFor(HttpMethod.POST, "/menu", menuBody("X", 10), customer(), employee(), driver());
    }

    @Test
    void TC_MENU_06_manager_updates_item() throws Exception {
        String id = createMenuItem();
        Map<String, Object> body = menuBody("Renomeado", 44.9);
        body.put("category", "DRINK");
        call(HttpMethod.PUT, "/menu/" + id, manager(), body)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renomeado"))
                .andExpect(jsonPath("$.price").value(44.9))
                .andExpect(jsonPath("$.category").value("DRINK"));
    }

    @Test
    void TC_MENU_07_update_rejects_invalid_price() throws Exception {
        String id = createMenuItem();
        call(HttpMethod.PUT, "/menu/" + id, manager(), menuBody("Y", 0)).andExpect(status().isBadRequest());
    }

    @Test
    void TC_MENU_08_update_forbidden_for_non_managers() throws Exception {
        String id = createMenuItem();
        forbiddenFor(HttpMethod.PUT, "/menu/" + id, menuBody("Y", 10), customer(), employee(), driver());
    }

    @Test
    void TC_MENU_09_update_unknown_id_returns_404() throws Exception {
        call(HttpMethod.PUT, "/menu/" + UUID.randomUUID(), manager(), menuBody("Y", 10))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("ResourceNotFoundException"));
    }

    @Test
    void TC_MENU_10_manager_toggles_availability() throws Exception {
        String id = createMenuItem();
        call(HttpMethod.PATCH, "/menu/" + id + "/availability", manager(), Map.of("available", false))
                .andExpect(status().isOk()).andExpect(jsonPath("$.available").value(false));
        JsonNode available = json(call(HttpMethod.GET, "/menu?available=true", null, null));
        for (JsonNode i : available) {
            assertFalse(i.get("id").asText().equals(id));
        }
        call(HttpMethod.PATCH, "/menu/" + id + "/availability", manager(), Map.of("available", true))
                .andExpect(status().isOk()).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void TC_MENU_11_availability_forbidden_for_non_managers() throws Exception {
        String id = createMenuItem();
        forbiddenFor(HttpMethod.PATCH, "/menu/" + id + "/availability", Map.of("available", false),
                employee(), customer(), driver());
    }

    @Test
    void TC_MENU_12_manager_deletes_item() throws Exception {
        String id = createMenuItem();
        call(HttpMethod.DELETE, "/menu/" + id, manager(), null).andExpect(status().isNoContent());
        for (JsonNode i : json(call(HttpMethod.GET, "/menu", null, null))) {
            assertFalse(i.get("id").asText().equals(id));
        }
    }

    @Test
    void TC_MENU_13_delete_forbidden_for_non_managers() throws Exception {
        String id = createMenuItem();
        forbiddenFor(HttpMethod.DELETE, "/menu/" + id, null, customer(), employee(), driver());
    }

    @Test
    void TC_MENU_14_delete_unknown_id_returns_404() throws Exception {
        call(HttpMethod.DELETE, "/menu/" + UUID.randomUUID(), manager(), null).andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ TABLES

    @Test
    void TC_TAB_01_staff_lists_tables() throws Exception {
        for (String t : List.of(employee(), manager())) {
            JsonNode list = json(call(HttpMethod.GET, "/tables", t, null).andExpect(status().isOk()));
            assertTrue(list.size() >= 5);
            assertTrue(list.get(0).has("number") && list.get(0).has("capacity") && list.get(0).has("status"));
        }
    }

    @Test
    void TC_TAB_02_list_forbidden_for_customer_and_driver() throws Exception {
        forbiddenFor(HttpMethod.GET, "/tables", null, customer(), driver());
    }

    @Test
    void TC_TAB_03_manager_creates_free_table() throws Exception {
        call(HttpMethod.POST, "/tables", manager(), Map.of("number", NEXT_NUMBER.incrementAndGet(), "capacity", 6))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("FREE"))
                .andExpect(jsonPath("$.capacity").value(6));
    }

    @Test
    void TC_TAB_04_create_rejects_invalid_capacity_and_duplicate_number() throws Exception {
        call(HttpMethod.POST, "/tables", manager(), Map.of("number", NEXT_NUMBER.incrementAndGet(), "capacity", 0))
                .andExpect(status().isBadRequest());
        call(HttpMethod.POST, "/tables", manager(), Map.of("number", NEXT_NUMBER.incrementAndGet(), "capacity", -2))
                .andExpect(status().isBadRequest());
        call(HttpMethod.POST, "/tables", manager(), Map.of("number", 1, "capacity", 4))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidDataException"));
    }

    @Test
    void TC_TAB_05_create_forbidden_for_non_managers() throws Exception {
        forbiddenFor(HttpMethod.POST, "/tables", Map.of("number", NEXT_NUMBER.incrementAndGet(), "capacity", 4),
                employee(), customer(), driver());
    }

    @Test
    void TC_TAB_06_manager_deletes_free_table() throws Exception {
        String id = createTable();
        call(HttpMethod.DELETE, "/tables/" + id, manager(), null).andExpect(status().isNoContent());
    }

    @Test
    void TC_TAB_07_delete_occupied_table_returns_409() throws Exception {
        String id = createTable();
        createTableOrder(id, OrderStatus.CREATED, false);
        call(HttpMethod.DELETE, "/tables/" + id, manager(), null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("TableUnavailableException"));
    }

    @Test
    void TC_TAB_08_delete_forbidden_for_non_managers() throws Exception {
        String id = createTable();
        forbiddenFor(HttpMethod.DELETE, "/tables/" + id, null, employee(), customer(), driver());
    }

    @Test
    void TC_TAB_09_release_frees_table_when_all_orders_completed_and_paid() throws Exception {
        String id = createTable();
        createTableOrder(id, OrderStatus.COMPLETED, true);
        call(HttpMethod.POST, "/tables/" + id + "/release", employee(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FREE"));
    }

    @Test
    void TC_TAB_10_release_blocked_while_order_is_open() throws Exception {
        for (OrderStatus open : List.of(OrderStatus.CREATED, OrderStatus.ACCEPTED, OrderStatus.PREPARING, OrderStatus.READY)) {
            String id = createTable();
            createTableOrder(id, open, open != OrderStatus.CREATED);
            call(HttpMethod.POST, "/tables/" + id + "/release", employee(), null)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error").value("TableUnavailableException"));
        }
    }

    @Test
    void TC_TAB_11_release_blocked_when_completed_but_unpaid() throws Exception {
        String id = createTable();
        createTableOrder(id, OrderStatus.COMPLETED, false);
        call(HttpMethod.POST, "/tables/" + id + "/release", manager(), null).andExpect(status().isConflict());
    }

    @Test
    void TC_TAB_12_release_forbidden_for_customer_and_driver() throws Exception {
        String id = createTable();
        forbiddenFor(HttpMethod.POST, "/tables/" + id + "/release", null, customer(), driver());
    }

    // ------------------------------------------------------------------ COUPONS

    @Test
    void TC_CPN_01_manager_lists_coupons() throws Exception {
        JsonNode list = json(call(HttpMethod.GET, "/coupons", manager(), null).andExpect(status().isOk()));
        boolean hasWelcome = false;
        for (JsonNode c : list) {
            hasWelcome |= "BEMVINDO10".equals(c.get("code").asText());
        }
        assertTrue(list.size() >= 2 && hasWelcome);
    }

    @Test
    void TC_CPN_02_list_forbidden_for_non_managers() throws Exception {
        forbiddenFor(HttpMethod.GET, "/coupons", null, employee(), customer(), driver());
    }

    @Test
    void TC_CPN_03_any_logged_user_gets_coupon_by_code() throws Exception {
        call(HttpMethod.GET, "/coupons/BEMVINDO10", customer(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("BEMVINDO10"))
                .andExpect(jsonPath("$.discountPercentage").value(10.0))
                .andExpect(jsonPath("$.minOrderValue").value(20.0));
        call(HttpMethod.GET, "/coupons/bemvindo10", driver(), null).andExpect(status().isOk());
    }

    @Test
    void TC_CPN_04_unknown_coupon_code_returns_404() throws Exception {
        call(HttpMethod.GET, "/coupons/NOPE999", customer(), null).andExpect(status().isNotFound());
    }

    @Test
    void TC_CPN_05_manager_creates_coupon() throws Exception {
        String code = uniqueCode();
        call(HttpMethod.POST, "/coupons", manager(), couponBody(code.toLowerCase(), 15, 30, 10))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.currentUses").value(0))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void TC_CPN_06_create_rejects_invalid_rules_and_duplicate_code() throws Exception {
        call(HttpMethod.POST, "/coupons", manager(), couponBody(uniqueCode(), 0, 0, 5)).andExpect(status().isBadRequest());
        call(HttpMethod.POST, "/coupons", manager(), couponBody(uniqueCode(), -5, 0, 5)).andExpect(status().isBadRequest());
        call(HttpMethod.POST, "/coupons", manager(), couponBody(uniqueCode(), 101, 0, 5)).andExpect(status().isBadRequest());
        call(HttpMethod.POST, "/coupons", manager(), couponBody(uniqueCode(), 10, 0, 0)).andExpect(status().isBadRequest());
        call(HttpMethod.POST, "/coupons", manager(), couponBody(uniqueCode(), 10, -1, 5)).andExpect(status().isBadRequest());
        call(HttpMethod.POST, "/coupons", manager(), couponBody("BEMVINDO10", 10, 0, 5))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("InvalidDataException"));
    }

    @Test
    void TC_CPN_07_create_forbidden_for_non_managers() throws Exception {
        forbiddenFor(HttpMethod.POST, "/coupons", couponBody(uniqueCode(), 10, 0, 5), employee(), customer(), driver());
    }

    @Test
    void TC_CPN_08_manager_deactivates_coupon() throws Exception {
        String id = createCoupon();
        call(HttpMethod.PATCH, "/coupons/" + id + "/deactivate", manager(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void TC_CPN_09_deactivate_forbidden_for_non_managers() throws Exception {
        String id = createCoupon();
        forbiddenFor(HttpMethod.PATCH, "/coupons/" + id + "/deactivate", null, employee(), customer(), driver());
    }

    @Test
    void TC_CPN_10_manager_deletes_coupon() throws Exception {
        String id = createCoupon();
        call(HttpMethod.DELETE, "/coupons/" + id, manager(), null).andExpect(status().isNoContent());
        call(HttpMethod.DELETE, "/coupons/" + id, manager(), null).andExpect(status().isNotFound());
    }

    @Test
    void TC_CPN_11_delete_forbidden_for_non_managers() throws Exception {
        String id = createCoupon();
        forbiddenFor(HttpMethod.DELETE, "/coupons/" + id, null, employee(), customer(), driver());
    }
}
