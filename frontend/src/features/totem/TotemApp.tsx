import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { api, ApiError } from "../../services/api";
import { CartPanel } from "../checkout/CartPanel";
import { MenuGrid } from "../checkout/MenuGrid";
import { PaymentConfirmPanel } from "../checkout/PaymentConfirmPanel";
import type { OrderResponse } from "../ops/types";
import {
  cartSubtotal,
  DIGITAL_PAYMENT_METHODS,
  formatCurrency,
  PAYMENT_METHOD_LABELS,
  type CartLine,
  type CheckoutPaymentMethod,
  type CreateOrderPayload,
  type MenuItemResponse,
} from "../checkout/types";

type TotemOrderType = "PICKUP" | "TABLE";

const TOTEM_ID = "TOTEM-01";

export function TotemApp() {
  const [menu, setMenu] = useState<MenuItemResponse[]>([]);
  const [cart, setCart] = useState<CartLine[]>([]);
  const [orderType, setOrderType] = useState<TotemOrderType>("PICKUP");
  const [tableNumber, setTableNumber] = useState("1");
  const [paymentMethod, setPaymentMethod] = useState<CheckoutPaymentMethod>("PIX");
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [pendingOrder, setPendingOrder] = useState<OrderResponse | null>(null);
  const [completedOrder, setCompletedOrder] = useState<OrderResponse | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [paymentError, setPaymentError] = useState<string | null>(null);

  const loadMenu = useCallback(async () => {
    setLoading(true);
    try {
      const items = await api.get<MenuItemResponse[]>("/menu?available=true", {
        skipAuth: true,
      });
      setMenu(items ?? []);
      setError(null);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível carregar o cardápio.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadMenu();
  }, [loadMenu]);

  function addToCart(item: MenuItemResponse) {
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

  async function placeOrder() {
    setError(null);

    if (cart.length === 0) {
      setError("Escolha pelo menos um item para continuar.");
      return;
    }

    const parsedTableNumber = Number.parseInt(tableNumber, 10);
    if (orderType === "TABLE" && (!Number.isInteger(parsedTableNumber) || parsedTableNumber <= 0)) {
      setError("Informe o número da mesa.");
      return;
    }

    setBusy(true);
    try {
      const payload: CreateOrderPayload = {
        orderType,
        channel: "TOTEM",
        paymentMethod,
        items: cart.map((line) => ({
          menuItemId: line.menuItem.id,
          quantity: line.quantity,
          notes: line.notes.trim() || undefined,
        })),
        deliveryZone: null,
        deliveryAddress: null,
        tableId: null,
        tableNumber: orderType === "TABLE" ? parsedTableNumber : null,
        totemId: TOTEM_ID,
        couponCode: null,
        pointsToRedeem: null,
      };

      const order = await api.post<OrderResponse>("/orders", payload, { skipAuth: true });
      setPendingOrder(order);
      setPaymentError(null);
      window.scrollTo({ top: 0, behavior: "smooth" });
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível criar o pedido.");
    } finally {
      setBusy(false);
    }
  }

  async function confirmPayment() {
    if (!pendingOrder) {
      return;
    }
    setConfirming(true);
    setPaymentError(null);
    try {
      const updated = await api.post<OrderResponse>(
        `/orders/${pendingOrder.id}/confirm-payment`,
        undefined,
        { skipAuth: true }
      );
      setPendingOrder(updated);
    } catch (err) {
      setPaymentError(
        err instanceof ApiError ? err.message : "Não foi possível confirmar o pagamento."
      );
    } finally {
      setConfirming(false);
    }
  }

  function finish() {
    setCompletedOrder(pendingOrder);
    setPendingOrder(null);
    setCart([]);
    setOrderType("PICKUP");
    setPaymentMethod("PIX");
  }

  function restart() {
    setCompletedOrder(null);
    setError(null);
    setPaymentError(null);
  }

  if (completedOrder) {
    return (
      <div className="min-h-screen bg-slate-950 px-6 py-10 text-slate-100">
        <div className="mx-auto max-w-3xl text-center">
          <p className="text-sm font-bold uppercase tracking-[0.3em] text-emerald-400">
            Pedido confirmado
          </p>
          <h1 className="mt-4 text-4xl font-black text-white sm:text-5xl">
            Obrigado! Já estamos preparando.
          </h1>

          <div className="mt-10 rounded-3xl bg-emerald-500 p-10 text-slate-950">
            <p className="text-sm font-bold uppercase tracking-widest">Sua senha / código</p>
            <p className="mt-3 text-6xl font-black tracking-wider">
              {completedOrder.pickupCode ?? completedOrder.orderCode}
            </p>
            <p className="mt-4 font-mono text-lg">Pedido {completedOrder.orderCode}</p>
          </div>

          <div className="mt-8 rounded-2xl bg-slate-900 p-6 text-left ring-1 ring-slate-800">
            <h2 className="text-lg font-bold text-white">Resumo</h2>
            <ul className="mt-3 space-y-2 text-sm text-slate-300">
              {completedOrder.items.map((item) => (
                <li key={item.id} className="flex justify-between">
                  <span>
                    {item.quantity} × {item.menuItemName}
                  </span>
                  <span>{formatCurrency(item.subtotal)}</span>
                </li>
              ))}
            </ul>
            <div className="mt-3 flex justify-between border-t border-slate-800 pt-3 text-lg font-black text-white">
              <span>Total</span>
              <span>{formatCurrency(completedOrder.finalTotal)}</span>
            </div>
          </div>

          <button
            type="button"
            onClick={restart}
            className="mt-8 rounded-2xl bg-amber-500 px-8 py-4 text-lg font-black text-slate-950 transition hover:bg-amber-400"
          >
            Fazer novo pedido
          </button>
          <p className="mt-4 text-xs text-slate-500">
            Acompanhe a chamada no telão <code className="font-mono">/display</code>.
          </p>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-slate-950 px-4 py-6 text-slate-100 sm:px-8">
      <div className="mx-auto max-w-7xl space-y-6">
        <header className="flex flex-wrap items-center justify-between gap-4 border-b border-slate-800 pb-5">
          <div>
            <span className="inline-block rounded-full bg-amber-500/20 px-3 py-1 text-xs font-bold uppercase tracking-wider text-amber-300">
              Totem • {TOTEM_ID} • sem login
            </span>
            <h1 className="mt-2 text-3xl font-black tracking-tight text-white sm:text-4xl">
              Faça seu pedido
            </h1>
          </div>
          <Link
            to="/"
            className="rounded-lg border border-slate-700 px-3 py-2 text-xs font-semibold text-slate-300 transition hover:bg-slate-800"
          >
            ← Hub
          </Link>
        </header>

        {error && (
          <div
            role="alert"
            className="rounded-xl border border-red-500/40 bg-red-500/10 px-4 py-3 text-sm text-red-200"
          >
            {error}
          </div>
        )}

        {pendingOrder ? (
          <div className="text-slate-900">
            <PaymentConfirmPanel
              order={pendingOrder}
              busy={confirming}
              error={paymentError}
              onConfirm={() => void confirmPayment()}
              onDone={finish}
              doneLabel="Ver senha de retirada"
              highlightCode
            />
          </div>
        ) : (
          <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_380px]">
            <section>
              <div className="mb-4 flex items-end justify-between">
                <h2 className="text-xl font-bold text-white">Cardápio</h2>
                <button
                  type="button"
                  onClick={() => void loadMenu()}
                  className="rounded-lg border border-slate-700 px-3 py-1.5 text-xs font-semibold text-slate-300 hover:bg-slate-800"
                >
                  Atualizar
                </button>
              </div>
              {loading ? (
                <div className="rounded-2xl border border-slate-800 bg-slate-900 py-20 text-center text-slate-400">
                  Carregando cardápio...
                </div>
              ) : (
                <div className="text-slate-900">
                  <MenuGrid items={menu} cart={cart} onAdd={addToCart} onRemove={removeFromCart} />
                </div>
              )}
            </section>

            <aside className="space-y-4">
              <div className="text-slate-900">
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
              </div>

              <div className="rounded-2xl border border-slate-800 bg-slate-900 p-5">
                <h2 className="text-lg font-bold text-white">Como você vai receber?</h2>
                <div className="mt-3 grid grid-cols-2 gap-2">
                  <button
                    type="button"
                    onClick={() => setOrderType("PICKUP")}
                    className={`rounded-xl px-4 py-3 text-sm font-black transition ${
                      orderType === "PICKUP"
                        ? "bg-amber-500 text-slate-950"
                        : "bg-slate-800 text-slate-300 hover:bg-slate-700"
                    }`}
                  >
                    Retirada no balcão
                  </button>
                  <button
                    type="button"
                    onClick={() => setOrderType("TABLE")}
                    className={`rounded-xl px-4 py-3 text-sm font-black transition ${
                      orderType === "TABLE"
                        ? "bg-amber-500 text-slate-950"
                        : "bg-slate-800 text-slate-300 hover:bg-slate-700"
                    }`}
                  >
                    Consumo na mesa
                  </button>
                </div>

                {orderType === "TABLE" && (
                  <div className="mt-4">
                    <label
                      htmlFor="totem-table"
                      className="block text-xs font-bold uppercase tracking-wider text-slate-400"
                    >
                      Número da mesa
                    </label>
                    <input
                      id="totem-table"
                      type="number"
                      min={1}
                      max={5}
                      value={tableNumber}
                      onChange={(event) => setTableNumber(event.target.value)}
                      className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-4 py-3 text-lg font-bold text-white focus:border-amber-500 focus:outline-none"
                    />
                  </div>
                )}

                <div className="mt-4">
                  <label
                    htmlFor="totem-payment"
                    className="block text-xs font-bold uppercase tracking-wider text-slate-400"
                  >
                    Pagamento (sem dinheiro)
                  </label>
                  <select
                    id="totem-payment"
                    value={paymentMethod}
                    onChange={(event) =>
                      setPaymentMethod(event.target.value as CheckoutPaymentMethod)
                    }
                    className="mt-1 w-full rounded-xl border border-slate-700 bg-slate-950 px-4 py-3 text-sm font-semibold text-white focus:border-amber-500 focus:outline-none"
                  >
                    {DIGITAL_PAYMENT_METHODS.map((method) => (
                      <option key={method} value={method}>
                        {PAYMENT_METHOD_LABELS[method]}
                      </option>
                    ))}
                  </select>
                </div>

                <div className="mt-5 flex items-center justify-between border-t border-slate-800 pt-4">
                  <span className="text-sm text-slate-400">Subtotal</span>
                  <span className="text-xl font-black text-white">
                    {formatCurrency(cartSubtotal(cart))}
                  </span>
                </div>

                <button
                  type="button"
                  onClick={() => void placeOrder()}
                  disabled={busy || cart.length === 0}
                  className="mt-4 w-full rounded-2xl bg-emerald-500 px-6 py-4 text-base font-black text-slate-950 transition hover:bg-emerald-400 disabled:cursor-not-allowed disabled:opacity-50"
                >
                  {busy ? "Criando pedido..." : "Ir para pagamento"}
                </button>
              </div>
            </aside>
          </div>
        )}
      </div>
    </div>
  );
}
