package com.restaurant;

import com.restaurant.config.RequireRoles;
import com.restaurant.domain.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * "Checagem de rotas": guarantees that the running Spring context exposes exactly
 * the 32 endpoints from API_CONTRACT.md with the expected HTTP methods, and that
 * every protected endpoint declares the roles from the contract.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RouteContractIntegrationTest {

    private static final List<Endpoint> CONTRACT_ROUTES = List.of(
            new Endpoint(HttpMethod.POST, "/auth/register"),
            new Endpoint(HttpMethod.POST, "/auth/login"),
            new Endpoint(HttpMethod.GET, "/users/me"),

            new Endpoint(HttpMethod.GET, "/menu"),
            new Endpoint(HttpMethod.POST, "/menu"),
            new Endpoint(HttpMethod.PUT, "/menu/{id}"),
            new Endpoint(HttpMethod.PATCH, "/menu/{id}/availability"),
            new Endpoint(HttpMethod.DELETE, "/menu/{id}"),

            new Endpoint(HttpMethod.GET, "/tables"),
            new Endpoint(HttpMethod.POST, "/tables"),
            new Endpoint(HttpMethod.DELETE, "/tables/{id}"),
            new Endpoint(HttpMethod.POST, "/tables/{id}/release"),

            new Endpoint(HttpMethod.GET, "/coupons"),
            new Endpoint(HttpMethod.GET, "/coupons/{code}"),
            new Endpoint(HttpMethod.POST, "/coupons"),
            new Endpoint(HttpMethod.PATCH, "/coupons/{id}/deactivate"),
            new Endpoint(HttpMethod.DELETE, "/coupons/{id}"),

            new Endpoint(HttpMethod.POST, "/orders"),
            new Endpoint(HttpMethod.GET, "/orders"),
            new Endpoint(HttpMethod.GET, "/orders/display"),
            new Endpoint(HttpMethod.GET, "/orders/{id}"),
            new Endpoint(HttpMethod.POST, "/orders/{id}/confirm-payment"),
            new Endpoint(HttpMethod.POST, "/orders/{id}/accept"),
            new Endpoint(HttpMethod.POST, "/orders/{id}/start-preparing"),
            new Endpoint(HttpMethod.POST, "/orders/{id}/mark-ready"),
            new Endpoint(HttpMethod.POST, "/orders/{id}/complete"),
            new Endpoint(HttpMethod.POST, "/orders/{id}/assign-delivery"),
            new Endpoint(HttpMethod.POST, "/orders/{id}/deliver"),
            new Endpoint(HttpMethod.POST, "/orders/{id}/fail-delivery"),
            new Endpoint(HttpMethod.POST, "/orders/{id}/cancel"),
            new Endpoint(HttpMethod.POST, "/orders/{id}/review"),

            new Endpoint(HttpMethod.GET, "/reports/summary")
    );

    private static final List<Endpoint> PUBLIC_ROUTES = List.of(
            new Endpoint(HttpMethod.POST, "/auth/register"),
            new Endpoint(HttpMethod.POST, "/auth/login"),
            new Endpoint(HttpMethod.GET, "/menu"),
            new Endpoint(HttpMethod.GET, "/orders/display"),
            new Endpoint(HttpMethod.POST, "/orders"),
            new Endpoint(HttpMethod.POST, "/orders/{id}/confirm-payment")
    );

    private static final Map<Endpoint, Set<UserRole>> PROTECTED_ROUTES = protectedRoutes();

    @Autowired
    private RequestMappingHandlerMapping handlerMapping;

    @Test
    void exposesAll32ContractRoutesWithExpectedHttpMethods() {
        Map<Endpoint, HandlerMethod> handlers = registeredHandlers();

        List<Endpoint> missing = CONTRACT_ROUTES.stream()
                .filter(endpoint -> !handlers.containsKey(endpoint))
                .toList();

        assertTrue(missing.isEmpty(), "Rotas ausentes no Spring MVC: " + missing);
        assertEquals(32, CONTRACT_ROUTES.size(), "API_CONTRACT.md define 32 rotas de negócio");

        // The 6 mixed/public routes must not require a specific role.
        for (Endpoint endpoint : PUBLIC_ROUTES) {
            RequireRoles annotation = handlers.get(endpoint).getMethodAnnotation(RequireRoles.class);
            if (endpoint.equals(new Endpoint(HttpMethod.POST, "/orders"))
                    || endpoint.equals(new Endpoint(HttpMethod.POST, "/orders/{id}/confirm-payment"))) {
                assertNull(annotation, "Rota mista deve ser anotada sem @RequireRoles: " + endpoint);
            } else {
                assertNull(annotation, "Rota pública não deve exigir role: " + endpoint);
            }
        }
    }

    @Test
    void protectedRoutesDeclareTheRolesFromTheContract() {
        Map<Endpoint, HandlerMethod> handlers = registeredHandlers();

        for (Map.Entry<Endpoint, Set<UserRole>> entry : PROTECTED_ROUTES.entrySet()) {
            Endpoint endpoint = entry.getKey();
            HandlerMethod handler = handlers.get(endpoint);
            assertNotNull(handler, "Handler não encontrado para " + endpoint);

            RequireRoles annotation = handler.getMethodAnnotation(RequireRoles.class);
            assertNotNull(annotation, "Rota protegida sem @RequireRoles: " + endpoint);

            Set<UserRole> actual = new LinkedHashSet<>(Arrays.asList(annotation.value()));
            assertEquals(
                    new TreeSet<>(entry.getValue()),
                    new TreeSet<>(actual),
                    "Roles divergentes em " + endpoint
            );
        }
    }

    @Test
    void everyRegisteredBusinessRouteIsCoveredByTheContractAudit() {
        Map<Endpoint, HandlerMethod> handlers = registeredHandlers();
        Set<String> businessPrefixes = Set.of(
                "com.restaurant.controller.AuthController",
                "com.restaurant.controller.MenuController",
                "com.restaurant.controller.TableController",
                "com.restaurant.controller.CouponController",
                "com.restaurant.controller.OrderController",
                "com.restaurant.controller.ReportController"
        );

        List<String> notAudited = new ArrayList<>();
        for (Map.Entry<Endpoint, HandlerMethod> entry : handlers.entrySet()) {
            String declaringClass = entry.getValue().getBeanType().getName();
            if (businessPrefixes.contains(declaringClass)
                    && !CONTRACT_ROUTES.contains(entry.getKey())) {
                notAudited.add(entry.getKey().toString());
            }
        }

        assertTrue(
                notAudited.isEmpty(),
                "Endpoints de negócio fora do API_CONTRACT.md: " + notAudited
        );
    }

    private Map<Endpoint, HandlerMethod> registeredHandlers() {
        Map<Endpoint, HandlerMethod> handlers = new LinkedHashMap<>();

        for (Map.Entry<RequestMappingInfo, HandlerMethod> entry : handlerMapping.getHandlerMethods().entrySet()) {
            RequestMappingInfo info = entry.getKey();
            Set<RequestMethod> methods = info.getMethodsCondition().getMethods();

            for (String pattern : info.getPatternValues()) {
                if (methods.isEmpty()) {
                    for (HttpMethod httpMethod : HttpMethod.values()) {
                        handlers.put(new Endpoint(httpMethod, pattern), entry.getValue());
                    }
                } else {
                    for (RequestMethod method : methods) {
                        handlers.put(
                                new Endpoint(HttpMethod.valueOf(method.name()), pattern),
                                entry.getValue()
                        );
                    }
                }
            }
        }

        return handlers;
    }

    private static Map<Endpoint, Set<UserRole>> protectedRoutes() {
        Map<Endpoint, Set<UserRole>> routes = new LinkedHashMap<>();

        routes.put(new Endpoint(HttpMethod.GET, "/users/me"), Set.of());
        routes.put(new Endpoint(HttpMethod.GET, "/coupons/{code}"), Set.of());
        routes.put(new Endpoint(HttpMethod.GET, "/orders"), Set.of());
        routes.put(new Endpoint(HttpMethod.GET, "/orders/{id}"), Set.of());

        routes.put(new Endpoint(HttpMethod.POST, "/menu"), Set.of(UserRole.MANAGER));
        routes.put(new Endpoint(HttpMethod.PUT, "/menu/{id}"), Set.of(UserRole.MANAGER));
        routes.put(new Endpoint(HttpMethod.PATCH, "/menu/{id}/availability"), Set.of(UserRole.MANAGER));
        routes.put(new Endpoint(HttpMethod.DELETE, "/menu/{id}"), Set.of(UserRole.MANAGER));

        routes.put(new Endpoint(HttpMethod.GET, "/tables"), Set.of(UserRole.EMPLOYEE, UserRole.MANAGER));
        routes.put(new Endpoint(HttpMethod.POST, "/tables"), Set.of(UserRole.MANAGER));
        routes.put(new Endpoint(HttpMethod.DELETE, "/tables/{id}"), Set.of(UserRole.MANAGER));
        routes.put(new Endpoint(HttpMethod.POST, "/tables/{id}/release"), Set.of(UserRole.EMPLOYEE, UserRole.MANAGER));

        routes.put(new Endpoint(HttpMethod.GET, "/coupons"), Set.of(UserRole.MANAGER));
        routes.put(new Endpoint(HttpMethod.POST, "/coupons"), Set.of(UserRole.MANAGER));
        routes.put(new Endpoint(HttpMethod.PATCH, "/coupons/{id}/deactivate"), Set.of(UserRole.MANAGER));
        routes.put(new Endpoint(HttpMethod.DELETE, "/coupons/{id}"), Set.of(UserRole.MANAGER));

        routes.put(new Endpoint(HttpMethod.POST, "/orders/{id}/accept"), Set.of(UserRole.EMPLOYEE, UserRole.MANAGER));
        routes.put(new Endpoint(HttpMethod.POST, "/orders/{id}/start-preparing"), Set.of(UserRole.EMPLOYEE, UserRole.MANAGER));
        routes.put(new Endpoint(HttpMethod.POST, "/orders/{id}/mark-ready"), Set.of(UserRole.EMPLOYEE, UserRole.MANAGER));
        routes.put(new Endpoint(HttpMethod.POST, "/orders/{id}/complete"), Set.of(UserRole.EMPLOYEE, UserRole.MANAGER));
        routes.put(new Endpoint(HttpMethod.POST, "/orders/{id}/assign-delivery"), Set.of(UserRole.DELIVERY_DRIVER));
        routes.put(new Endpoint(HttpMethod.POST, "/orders/{id}/deliver"), Set.of(UserRole.CUSTOMER, UserRole.MANAGER));
        routes.put(new Endpoint(HttpMethod.POST, "/orders/{id}/fail-delivery"), Set.of(UserRole.DELIVERY_DRIVER));
        routes.put(new Endpoint(HttpMethod.POST, "/orders/{id}/cancel"),
                Set.of(UserRole.CUSTOMER, UserRole.EMPLOYEE, UserRole.MANAGER));
        routes.put(new Endpoint(HttpMethod.POST, "/orders/{id}/review"), Set.of(UserRole.CUSTOMER));

        routes.put(new Endpoint(HttpMethod.GET, "/reports/summary"), Set.of(UserRole.MANAGER));

        return routes;
    }

    private record Endpoint(HttpMethod method, String pattern) {
        @Override
        public String toString() {
            return method + " " + pattern;
        }
    }
}
