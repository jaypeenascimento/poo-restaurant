import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { CustomerApp } from "../app/CustomerApp";
import { PosConsole } from "../pos/PosConsole";
import { TotemApp } from "../totem/TotemApp";
import type { OrderResponse } from "../ops/types";

const MENU = [
  {
    id: "menu-1",
    name: "Smash Burger",
    description: "Pão brioche e cheddar",
    price: 32.9,
    category: "BURGER",
    available: true,
  },
];

const TABLES = [{ id: "table-1", number: 1, capacity: 4, status: "FREE" }];

function orderFixture(overrides: Partial<OrderResponse> = {}): OrderResponse {
  return {
    id: "order-1",
    orderCode: "ORD-2001",
    orderType: "DELIVERY",
    channel: "APP",
    status: "CREATED",
    customerId: "customer-1",
    customerName: "João Cliente",
    subtotal: 32.9,
    deliveryFee: 10,
    discountType: "NONE",
    discountAmount: 0,
    finalTotal: 42.9,
    cancellationFee: 0,
    pointsCredited: false,
    pointsRedeemed: 0,
    couponCode: null,
    deliveryZone: "ZONA_SUL",
    deliveryAddress: "Rua das Flores, Casa 2",
    estimatedDeliveryTime: null,
    driverId: null,
    driverName: null,
    tableId: null,
    tableNumber: null,
    pickupCode: null,
    totemId: null,
    createdAt: "2026-11-30T18:00:00",
    items: [
      {
        id: "item-1",
        menuItemId: "menu-1",
        menuItemName: "Smash Burger",
        quantity: 1,
        unitPrice: 32.9,
        subtotal: 32.9,
        notes: null,
      },
    ],
    payment: {
      id: "payment-1",
      method: "PIX",
      status: "PENDING",
      amount: 42.9,
      refundedAmount: 0,
      paidAt: null,
    },
    review: null,
    ...overrides,
  };
}

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

function requestKey(input: RequestInfo | URL, init?: RequestInit): string {
  const raw = typeof input === "string" ? input : input instanceof URL ? input.toString() : input.url;
  const url = new URL(raw);
  return `${(init?.method ?? "GET").toUpperCase()} ${url.pathname}${url.search}`;
}

function authorizationOf(init?: RequestInit): string | null {
  return new Headers(init?.headers).get("Authorization");
}

function bodyOf(init?: RequestInit): Record<string, unknown> {
  return JSON.parse(String(init?.body ?? "{}")) as Record<string, unknown>;
}

describe("checkout screens — integração com a API", () => {
  beforeEach(() => {
    sessionStorage.clear();
  });

  it("totem anônimo: monta carrinho, cria pedido sem Authorization e confirma o pagamento até a senha", async () => {
    const pending = orderFixture({
      id: "totem-order",
      orderCode: "ORD-3001",
      orderType: "PICKUP",
      channel: "TOTEM",
      customerId: null,
      customerName: "Cliente Totem",
      deliveryFee: 0,
      deliveryZone: null,
      deliveryAddress: null,
      pickupCode: "P-301",
      payment: {
        id: "payment-3",
        method: "PIX",
        status: "PENDING",
        amount: 32.9,
        refundedAmount: 0,
        paidAt: null,
      },
    });
    const paid = orderFixture({
      ...pending,
      status: "ACCEPTED",
      payment: {
        ...pending.payment!,
        status: "CONFIRMED",
        paidAt: "2026-11-30T18:01:00",
      },
    });

    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const key = requestKey(input, init);
      if (key === "GET /menu?available=true") return json(MENU);
      if (key === "POST /orders") return json(pending, 201);
      if (key === "POST /orders/totem-order/confirm-payment") return json(paid);
      return json({ error: "ResourceNotFoundException", message: key }, 404);
    });
    vi.stubGlobal("fetch", fetchMock);

    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <TotemApp />
      </MemoryRouter>
    );

    await screen.findByText("Smash Burger");
    await user.click(screen.getByRole("button", { name: "Adicionar uma unidade de Smash Burger" }));
    await user.click(screen.getByRole("button", { name: "Ir para pagamento" }));

    await screen.findByText("Pedido ORD-3001");
    const createCall = fetchMock.mock.calls.find(([input, init]) => requestKey(input, init) === "POST /orders");
    expect(createCall).toBeDefined();
    const payload = bodyOf(createCall?.[1]);
    expect(payload.channel).toBe("TOTEM");
    expect(payload.orderType).toBe("PICKUP");
    expect(payload.paymentMethod).toBe("PIX");
    expect(authorizationOf(createCall?.[1])).toBeNull();

    await user.click(screen.getByRole("button", { name: "Confirmar Pagamento" }));
    await user.click(await screen.findByRole("button", { name: "Ver senha de retirada" }));

    expect(await screen.findByText("P-301")).toBeInTheDocument();
    expect(screen.getByText("Pedido ORD-3001")).toBeInTheDocument();
  });

  it("app do cliente: checkout APP com sessão da aba, confirmação de pagamento e meus pedidos", async () => {
    sessionStorage.setItem(
      "restaurant.auth",
      JSON.stringify({
        token: "customer-1:CUSTOMER",
        userId: "customer-1",
        role: "CUSTOMER",
        name: "João Cliente",
      })
    );

    const created = orderFixture();
    const paid = orderFixture({
      status: "ACCEPTED",
      payment: {
        id: "payment-1",
        method: "PIX",
        status: "CONFIRMED",
        amount: 42.9,
        refundedAmount: 0,
        paidAt: "2026-11-30T18:01:00",
      },
    });

    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const key = requestKey(input, init);
      if (key === "GET /users/me") {
        return json({
          id: "customer-1",
          name: "João Cliente",
          email: "customer@restaurant.com",
          role: "CUSTOMER",
          phone: "11999990000",
          loyaltyPoints: 12,
          employeeCode: null,
          activeDeliveries: null,
        });
      }
      if (key === "GET /menu?available=true") return json(MENU);
      if (key === "GET /orders") return json([created]);
      if (key === "POST /orders") return json(created, 201);
      if (key === "POST /orders/order-1/confirm-payment") return json(paid);
      return json({ error: "ResourceNotFoundException", message: key }, 404);
    });
    vi.stubGlobal("fetch", fetchMock);

    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <CustomerApp />
      </MemoryRouter>
    );

    expect(await screen.findByText("12 pontos")).toBeInTheDocument();
    await screen.findByText("Smash Burger");
    await user.click(screen.getByRole("button", { name: "Adicionar uma unidade de Smash Burger" }));

    const addressInput = screen.getByLabelText("Endereço (texto livre)");
    await user.type(addressInput, "Rua das Flores, Casa 2");
    await user.click(screen.getByRole("button", { name: "Finalizar pedido → Confirmar Pagamento" }));

    await screen.findByText("Pedido ORD-2001");
    const createCall = fetchMock.mock.calls.find(([input, init]) => requestKey(input, init) === "POST /orders");
    expect(createCall).toBeDefined();
    expect(authorizationOf(createCall?.[1])).toBe("Bearer customer-1:CUSTOMER");
    const payload = bodyOf(createCall?.[1]);
    expect(payload.channel).toBe("APP");
    expect(payload.orderType).toBe("DELIVERY");
    expect(payload.deliveryAddress).toBe("Rua das Flores, Casa 2");
    expect(payload.deliveryZone).toBe("ZONA_SUL");

    await user.click(screen.getByRole("button", { name: "Confirmar Pagamento" }));
    await user.click(await screen.findByRole("button", { name: "Ver meus pedidos" }));

    await waitFor(() => {
      expect(screen.getByRole("button", { name: /Meus Pedidos/ })).toBeInTheDocument();
    });
    expect(await screen.findByText("ORD-2001")).toBeInTheDocument();
  });

  it("PDV: abre pedido de mesa com dinheiro (CASH) no canal POS", async () => {
    sessionStorage.setItem(
      "restaurant.auth",
      JSON.stringify({
        token: "employee-1:EMPLOYEE",
        userId: "employee-1",
        role: "EMPLOYEE",
        name: "Carlos Atendente",
      })
    );

    const created = orderFixture({
      id: "pos-order",
      orderCode: "ORD-4001",
      orderType: "TABLE",
      channel: "POS",
      tableId: "table-1",
      tableNumber: 1,
      deliveryZone: null,
      deliveryAddress: null,
      deliveryFee: 0,
      finalTotal: 32.9,
      payment: {
        id: "payment-4",
        method: "CASH",
        status: "PENDING",
        amount: 32.9,
        refundedAmount: 0,
        paidAt: null,
      },
    });

    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const key = requestKey(input, init);
      if (key === "GET /menu") return json(MENU);
      if (key === "GET /tables") return json(TABLES);
      if (key === "GET /orders") return json([]);
      if (key === "POST /orders") return json(created, 201);
      return json({ error: "ResourceNotFoundException", message: key }, 404);
    });
    vi.stubGlobal("fetch", fetchMock);

    const user = userEvent.setup();
    render(
      <MemoryRouter>
        <PosConsole />
      </MemoryRouter>
    );

    await screen.findByText("Abertura rápida de pedido");
    await screen.findByText("Smash Burger");
    await user.selectOptions(screen.getByLabelText("Mesa livre"), "table-1");
    await user.click(screen.getByRole("button", { name: "Adicionar uma unidade de Smash Burger" }));
    await user.click(screen.getByRole("button", { name: "Abrir pedido no PDV" }));

    const createCall = fetchMock.mock.calls.find(([input, init]) => requestKey(input, init) === "POST /orders");
    expect(createCall).toBeDefined();
    const payload = bodyOf(createCall?.[1]);
    expect(payload.channel).toBe("POS");
    expect(payload.orderType).toBe("TABLE");
    expect(payload.tableId).toBe("table-1");
    expect(payload.paymentMethod).toBe("CASH");
    expect(await screen.findByText(/Pedido ORD-4001 criado no PDV/)).toBeInTheDocument();
  });
});
