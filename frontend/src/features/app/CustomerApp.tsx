import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { RoleLoginBox, type RoleLoginQuickUser } from "../../components/RoleLoginBox";
import { api, ApiError, clearAuth, getAuth, type AuthSession, type UserRole } from "../../services/api";
import { CartPanel } from "../checkout/CartPanel";
import { MenuGrid } from "../checkout/MenuGrid";
import { PaymentConfirmPanel } from "../checkout/PaymentConfirmPanel";
import type { OrderResponse } from "../ops/types";
import {
  cartSubtotal,
  formatCurrency,
  type CartLine,
  type MenuItemResponse,
  type UserMeResponse,
} from "../checkout/types";
import { CheckoutPanel } from "./CheckoutPanel";
import { MyOrdersPanel } from "./MyOrdersPanel";

const ALLOWED_ROLES: UserRole[] = ["CUSTOMER"];

const QUICK_USERS: RoleLoginQuickUser[] = [
  {
    label: "João Cliente (CUSTOMER)",
    email: "customer@restaurant.com",
    password: "123456",
    role: "CUSTOMER",
  },
];

function allowedSession(): AuthSession | null {
  const session = getAuth();
  return session && ALLOWED_ROLES.includes(session.role) ? session : null;
}

export function CustomerApp() {
  const [session, setSession] = useState<AuthSession | null>(() => allowedSession());
  const [me, setMe] = useState<UserMeResponse | null>(null);
  const [menu, setMenu] = useState<MenuItemResponse[]>([]);
  const [cart, setCart] = useState<CartLine[]>([]);
  const [orders, setOrders] = useState<OrderResponse[]>([]);
  const [tab, setTab] = useState<"menu" | "orders">("menu");
  const [pendingOrder, setPendingOrder] = useState<OrderResponse | null>(null);
  const [loadingMenu, setLoadingMenu] = useState(false);
  const [loadingOrders, setLoadingOrders] = useState(false);
  const [busy, setBusy] = useState(false);
  const [confirmingPayment, setConfirmingPayment] = useState(false);
  const [paymentError, setPaymentError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadProfile = useCallback(async () => {
    try {
      const profile = await api.get<UserMeResponse>("/users/me");
      setMe(profile);
    } catch (err) {
      if (err instanceof ApiError && (err.status === 401 || err.status === 403)) {
        clearAuth();
        setSession(null);
      }
    }
  }, []);

  const loadMenu = useCallback(async () => {
    setLoadingMenu(true);
    try {
      const items = await api.get<MenuItemResponse[]>("/menu?available=true");
      setMenu(items ?? []);
      setError(null);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível carregar o cardápio.");
    } finally {
      setLoadingMenu(false);
    }
  }, []);

  const loadOrders = useCallback(async () => {
    if (!allowedSession()) {
      return;
    }
    setLoadingOrders(true);
    try {
      const data = await api.get<OrderResponse[]>("/orders");
      setOrders(data ?? []);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível carregar seus pedidos.");
    } finally {
      setLoadingOrders(false);
    }
  }, []);

  useEffect(() => {
    if (!session) {
      return;
    }
    void loadProfile();
    void loadMenu();
    void loadOrders();
  }, [session, loadProfile, loadMenu, loadOrders]);

  function addToCart(item: MenuItemResponse) {
    setNotice(null);
    setCart((current) => {
      const existing = current.find((line) => line.menuItem.id === item.id);
      if (existing) {
        return current.map((line) =>
          line.menuItem.id === item.id ? { ...line, quantity: line.quantity + 1 } : line
        );
      }
      return [...current, { menuItem: item, quantity: 1, notes: "" }];
    });
  }

  function removeFromCart(itemId: string) {
    setCart((current) =>
      current
        .map((line) =>
          line.menuItem.id === itemId ? { ...line, quantity: line.quantity - 1 } : line
        )
        .filter((line) => line.quantity > 0)
    );
  }

  function handleOrderCreated(order: OrderResponse) {
    setPendingOrder(order);
    setPaymentError(null);
    setError(null);
    setNotice("Pedido criado! Confirme o pagamento abaixo para liberar o preparo.");
    window.scrollTo({ top: 0, behavior: "smooth" });
  }

  async function confirmPayment() {
    if (!pendingOrder) {
      return;
    }
    setConfirmingPayment(true);
    setPaymentError(null);

    try {
      const updated = await api.post<OrderResponse>(
        `/orders/${pendingOrder.id}/confirm-payment`
      );
      setPendingOrder(updated);
      setNotice("Pagamento confirmado com sucesso!");
      await loadProfile();
      await loadOrders();
    } catch (err) {
      setPaymentError(
        err instanceof ApiError ? err.message : "Não foi possível confirmar o pagamento."
      );
    } finally {
      setConfirmingPayment(false);
    }
  }

  function finishPaymentFlow() {
    setPendingOrder(null);
    setCart([]);
    setTab("orders");
    void loadOrders();
  }

  function logout() {
    clearAuth();
    setSession(null);
    setCart([]);
    setOrders([]);
    setMe(null);
    setPendingOrder(null);
  }

  if (!session) {
    return (
      <RoleLoginBox
        title="Aplicativo do Cliente"
        subtitle="Entre ou crie sua conta para pedir delivery, pedir na mesa, usar cupons e resgatar pontos."
        allowedRoles={ALLOWED_ROLES}
        quickFillUsers={QUICK_USERS}
        allowRegistration
        onAuthenticated={(newSession) => setSession(newSession)}
      />
    );
  }

  const cartCount = cart.reduce((total, line) => total + line.quantity, 0);
  const subtotal = cartSubtotal(cart);

  return (
    <div className="min-h-screen bg-slate-50 px-4 py-6 sm:px-6">
      <div className="mx-auto max-w-7xl space-y-6">
        <header className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
          <div>
            <span className="inline-block rounded-full bg-amber-100 px-3 py-1 text-xs font-semibold text-amber-800">
              /app • CUSTOMER
            </span>
            <h1 className="mt-2 text-2xl font-extrabold text-slate-900">
              Olá, {me?.name ?? session.name ?? "Cliente"}!
            </h1>
            <p className="mt-1 text-sm text-slate-500">
              Saldo de fidelidade:{" "}
              <strong className="text-amber-700">{me?.loyaltyPoints ?? 0} pontos</strong> • 1 ponto =
              R$ 1,00 (até 30% do subtotal)
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <Link
              to="/"
              className="rounded-lg border border-slate-300 px-3 py-2 text-xs font-semibold text-slate-700 transition hover:bg-slate-100"
            >
              ← Hub
            </Link>
            <button
              type="button"
              onClick={logout}
              className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs font-semibold text-red-700 transition hover:bg-red-100"
            >
              Sair
            </button>
          </div>
        </header>

        {notice && (
          <div
            role="status"
            className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-800"
          >
            {notice}
          </div>
        )}

        {error && (
          <div
            role="alert"
            className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700"
          >
            {error}
          </div>
        )}

        {pendingOrder ? (
          <PaymentConfirmPanel
            order={pendingOrder}
            busy={confirmingPayment}
            error={paymentError}
            onConfirm={() => void confirmPayment()}
            onDone={finishPaymentFlow}
            doneLabel="Ver meus pedidos"
          />
        ) : (
          <>
            <nav className="flex gap-2">
              <button
                type="button"
                onClick={() => setTab("menu")}
                className={`rounded-xl px-4 py-2 text-sm font-bold transition ${
                  tab === "menu"
                    ? "bg-slate-900 text-white"
                    : "bg-white text-slate-600 ring-1 ring-slate-200 hover:bg-slate-100"
                }`}
              >
                Cardápio {cartCount > 0 && `(${cartCount})`}
              </button>
              <button
                type="button"
                onClick={() => {
                  setTab("orders");
                  void loadOrders();
                }}
                className={`rounded-xl px-4 py-2 text-sm font-bold transition ${
                  tab === "orders"
                    ? "bg-slate-900 text-white"
                    : "bg-white text-slate-600 ring-1 ring-slate-200 hover:bg-slate-100"
                }`}
              >
                Meus Pedidos {orders.length > 0 && `(${orders.length})`}
              </button>
            </nav>

            {tab === "menu" ? (
              <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_360px]">
                <section>
                  <div className="mb-3 flex items-end justify-between">
                    <div>
                      <h2 className="text-xl font-bold text-slate-900">Cardápio disponível</h2>
                      <p className="text-sm text-slate-500">
                        Preços e disponibilidade vêm de <code className="font-mono text-xs">GET /menu?available=true</code>.
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => void loadMenu()}
                      className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100"
                    >
                      Atualizar
                    </button>
                  </div>

                  {loadingMenu ? (
                    <div className="rounded-2xl border border-slate-200 bg-white py-16 text-center text-sm text-slate-500">
                      Carregando cardápio...
                    </div>
                  ) : (
                    <MenuGrid items={menu} cart={cart} onAdd={addToCart} onRemove={removeFromCart} />
                  )}
                </section>

                <div className="space-y-6">
                  <CartPanel
                    lines={cart}
                    onIncrement={(itemId) => {
                      const item = cart.find((line) => line.menuItem.id === itemId)?.menuItem;
                      if (item) {
                        addToCart(item);
                      }
                    }}
                    onDecrement={removeFromCart}
                    onClear={() => setCart([])}
                  />

                  <CheckoutPanel
                    cart={cart}
                    loyaltyPoints={me?.loyaltyPoints ?? 0}
                    busy={busy}
                    setBusy={setBusy}
                    onOrderCreated={handleOrderCreated}
                  />

                  {cart.length > 0 && (
                    <p className="text-center text-xs text-slate-400">
                      Subtotal do carrinho: {formatCurrency(subtotal)}
                    </p>
                  )}
                </div>
              </div>
            ) : (
              <MyOrdersPanel
                orders={orders}
                loading={loadingOrders}
                onRefresh={loadOrders}
                onNotify={setNotice}
              />
            )}
          </>
        )}
      </div>
    </div>
  );
}
