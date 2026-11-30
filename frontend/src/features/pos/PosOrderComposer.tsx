import { useState } from "react";
import { api, ApiError } from "../../services/api";
import type { OrderResponse } from "../ops/types";
import { CartPanel } from "../checkout/CartPanel";
import { MenuGrid } from "../checkout/MenuGrid";
import {
  cartSubtotal,
  formatCurrency,
  PAYMENT_METHOD_LABELS,
  type CartLine,
  type CheckoutPaymentMethod,
  type CreateOrderPayload,
  type MenuItemResponse,
  type TableResponse,
} from "../checkout/types";

interface PosOrderComposerProps {
  menu: MenuItemResponse[];
  tables: TableResponse[];
  onCreated: (order: OrderResponse) => void;
}

const POS_PAYMENT_METHODS: CheckoutPaymentMethod[] = [
  "CASH",
  "PIX",
  "CREDIT_CARD",
  "DEBIT_CARD",
];

export function PosOrderComposer({ menu, tables, onCreated }: PosOrderComposerProps) {
  const [cart, setCart] = useState<CartLine[]>([]);
  const [orderType, setOrderType] = useState<"TABLE" | "PICKUP">("TABLE");
  const [tableId, setTableId] = useState("");
  const [paymentMethod, setPaymentMethod] = useState<CheckoutPaymentMethod>("CASH");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const freeTables = tables.filter((table) => table.status === "FREE");
  const availableMenu = menu.filter((item) => item.available);

  function add(item: MenuItemResponse) {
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

  function remove(itemId: string) {
    setCart((current) =>
      current
        .map((line) =>
          line.menuItem.id === itemId ? { ...line, quantity: line.quantity - 1 } : line
        )
        .filter((line) => line.quantity > 0)
    );
  }

  async function submit() {
    setError(null);

    if (cart.length === 0) {
      setError("Selecione ao menos um item.");
      return;
    }
    if (orderType === "TABLE" && !tableId) {
      setError("Selecione uma mesa livre.");
      return;
    }

    setBusy(true);
    try {
      const payload: CreateOrderPayload = {
        orderType,
        channel: "POS",
        paymentMethod,
        items: cart.map((line) => ({
          menuItemId: line.menuItem.id,
          quantity: line.quantity,
          notes: line.notes.trim() || undefined,
        })),
        tableId: orderType === "TABLE" ? tableId : null,
        tableNumber: null,
        deliveryZone: null,
        deliveryAddress: null,
        totemId: null,
        couponCode: null,
        pointsToRedeem: null,
      };
      const order = await api.post<OrderResponse>("/orders", payload);
      onCreated(order);
      setCart([]);
      setTableId("");
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível abrir o pedido.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="space-y-4">
      <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-lg font-bold text-slate-900">Abertura rápida de pedido</h2>
            <p className="text-xs text-slate-500">
              Canal POS • dinheiro permitido neste canal (RN01)
            </p>
          </div>
          <div className="grid grid-cols-2 gap-1 rounded-lg bg-slate-100 p-1">
            <button
              type="button"
              onClick={() => setOrderType("TABLE")}
              className={`rounded-md px-3 py-1.5 text-xs font-bold transition ${
                orderType === "TABLE" ? "bg-white text-slate-900 shadow-sm" : "text-slate-500"
              }`}
            >
              Mesa
            </button>
            <button
              type="button"
              onClick={() => setOrderType("PICKUP")}
              className={`rounded-md px-3 py-1.5 text-xs font-bold transition ${
                orderType === "PICKUP" ? "bg-white text-slate-900 shadow-sm" : "text-slate-500"
              }`}
            >
              Balcão
            </button>
          </div>
        </div>

        <div className="mt-4 grid gap-3 sm:grid-cols-2">
          {orderType === "TABLE" && (
            <div>
              <label htmlFor="pos-table" className="block text-xs font-semibold text-slate-600">
                Mesa livre
              </label>
              <select
                id="pos-table"
                value={tableId}
                onChange={(event) => setTableId(event.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
              >
                <option value="">Selecione...</option>
                {freeTables.map((table) => (
                  <option key={table.id} value={table.id}>
                    Mesa {table.number} — {table.capacity} lugares
                  </option>
                ))}
              </select>
            </div>
          )}
          <div>
            <label htmlFor="pos-payment" className="block text-xs font-semibold text-slate-600">
              Pagamento
            </label>
            <select
              id="pos-payment"
              value={paymentMethod}
              onChange={(event) =>
                setPaymentMethod(event.target.value as CheckoutPaymentMethod)
              }
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
            >
              {POS_PAYMENT_METHODS.map((method) => (
                <option key={method} value={method}>
                  {PAYMENT_METHOD_LABELS[method]}
                </option>
              ))}
            </select>
          </div>
        </div>

        {error && (
          <div
            role="alert"
            className="mt-3 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-700"
          >
            {error}
          </div>
        )}
      </div>

      <div className="grid gap-4 xl:grid-cols-[minmax(0,1fr)_300px]">
        <MenuGrid
          items={availableMenu}
          cart={cart}
          onAdd={add}
          onRemove={remove}
          emptyMessage="Nenhum item disponível no cardápio."
        />
        <div className="space-y-4">
          <CartPanel
            lines={cart}
            onIncrement={(itemId) => {
              const item = cart.find((line) => line.menuItem.id === itemId)?.menuItem;
              if (item) {
                add(item);
              }
            }}
            onDecrement={remove}
            onClear={() => setCart([])}
          />
          <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <div className="flex items-center justify-between text-sm">
              <span className="text-slate-500">Total</span>
              <span className="text-lg font-black text-slate-900">
                {formatCurrency(cartSubtotal(cart))}
              </span>
            </div>
            <button
              type="button"
              onClick={() => void submit()}
              disabled={busy || cart.length === 0}
              className="mt-3 w-full rounded-xl bg-slate-900 px-4 py-3 text-sm font-bold text-white transition hover:bg-slate-800 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {busy ? "Abrindo pedido..." : "Abrir pedido no PDV"}
            </button>
          </div>
        </div>
      </div>
    </section>
  );
}
