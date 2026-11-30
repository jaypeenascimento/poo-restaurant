import { useState } from "react";
import { api, ApiError } from "../../services/api";
import type { OrderResponse } from "../ops/types";
import { OrderStatusBadge } from "../checkout/OrderStatusBadge";
import { formatCurrency } from "../checkout/types";

interface PosOrdersPanelProps {
  orders: OrderResponse[];
  loading: boolean;
  onChanged: () => Promise<void>;
  onNotify: (message: string | null) => void;
}

type PosAction = "accept" | "confirm-payment" | "complete";

const ACTION_LABELS: Record<PosAction, string> = {
  accept: "Aceitar sem Pagamento",
  "confirm-payment": "Confirmar Pagamento",
  complete: "Concluir Entrega Local",
};

export function PosOrdersPanel({ orders, loading, onChanged, onNotify }: PosOrdersPanelProps) {
  const [busyKey, setBusyKey] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [showClosed, setShowClosed] = useState(false);

  const visibleOrders = showClosed
    ? orders
    : orders.filter((order) => order.status !== "COMPLETED" && order.status !== "CANCELLED");

  async function runAction(order: OrderResponse, action: PosAction) {
    const key = `${order.id}:${action}`;
    setBusyKey(key);
    setError(null);
    onNotify(null);

    try {
      await api.post<OrderResponse>(`/orders/${order.id}/${action}`);
      await onChanged();
      onNotify(`${ACTION_LABELS[action]} — ${order.orderCode}: ação concluída.`);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível executar a ação.");
    } finally {
      setBusyKey(null);
    }
  }

  async function cancelOrder(order: OrderResponse) {
    const key = `${order.id}:cancel`;
    setBusyKey(key);
    setError(null);
    try {
      await api.post<OrderResponse>(`/orders/${order.id}/cancel`);
      await onChanged();
      onNotify(`Pedido ${order.orderCode} cancelado.`);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível cancelar o pedido.");
    } finally {
      setBusyKey(null);
    }
  }

  return (
    <section className="space-y-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-lg font-bold text-slate-900">Pedidos ativos</h2>
        <label className="flex items-center gap-2 text-xs font-medium text-slate-600">
          <input
            type="checkbox"
            checked={showClosed}
            onChange={(event) => setShowClosed(event.target.checked)}
            className="accent-amber-600"
          />
          Mostrar concluídos/cancelados
        </label>
      </div>

      {error && (
        <div
          role="alert"
          className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700"
        >
          {error}
        </div>
      )}

      {loading && orders.length === 0 ? (
        <div className="rounded-2xl border border-slate-200 bg-white py-12 text-center text-sm text-slate-500">
          Carregando pedidos...
        </div>
      ) : visibleOrders.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-500">
          Nenhum pedido ativo no momento.
        </div>
      ) : (
        <div className="grid gap-3 lg:grid-cols-2">
          {visibleOrders.map((order) => {
            const paymentPending = order.payment?.status === "PENDING";
            const canComplete = order.orderType !== "DELIVERY" && order.status === "READY";
            const canCancel = ["CREATED", "ACCEPTED", "PREPARING"].includes(order.status);

            return (
              <article
                key={order.id}
                className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm"
              >
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <h3 className="text-sm font-bold text-slate-900">{order.orderCode}</h3>
                      <OrderStatusBadge status={order.status} />
                    </div>
                    <p className="mt-1 text-xs text-slate-500">
                      {order.orderType === "TABLE"
                        ? `Mesa ${order.tableNumber ?? "?"}`
                        : order.orderType === "PICKUP"
                          ? `Balcão • senha ${order.pickupCode ?? "—"}`
                          : "Delivery"}{" "}
                      • {order.customerName ?? "Cliente"}
                    </p>
                  </div>
                  <div className="text-right">
                    <p className="text-sm font-black text-slate-900">
                      {formatCurrency(order.finalTotal)}
                    </p>
                    <p className="text-[11px] text-slate-500">
                      {order.payment?.method ?? "—"} • {order.payment?.status ?? "—"}
                    </p>
                  </div>
                </div>

                <ul className="mt-2 flex flex-wrap gap-1 text-[11px] text-slate-600">
                  {order.items.map((item) => (
                    <li key={item.id} className="rounded bg-slate-100 px-2 py-0.5">
                      {item.quantity}× {item.menuItemName}
                    </li>
                  ))}
                </ul>

                <div className="mt-3 flex flex-wrap gap-2">
                  {order.status === "CREATED" && (
                    <button
                      type="button"
                      disabled={busyKey !== null}
                      onClick={() => void runAction(order, "accept")}
                      className="rounded-lg bg-sky-600 px-3 py-1.5 text-xs font-bold text-white hover:bg-sky-700 disabled:opacity-60"
                    >
                      Aceitar sem Pagamento
                    </button>
                  )}
                  {paymentPending && order.status !== "CANCELLED" && (
                    <button
                      type="button"
                      disabled={busyKey !== null}
                      onClick={() => void runAction(order, "confirm-payment")}
                      className="rounded-lg bg-emerald-600 px-3 py-1.5 text-xs font-bold text-white hover:bg-emerald-700 disabled:opacity-60"
                    >
                      Confirmar Pagamento
                    </button>
                  )}
                  {canComplete && (
                    <button
                      type="button"
                      disabled={busyKey !== null}
                      onClick={() => void runAction(order, "complete")}
                      className="rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-bold text-white hover:bg-slate-800 disabled:opacity-60"
                    >
                      Concluir Entrega Local
                    </button>
                  )}
                  {canCancel && (
                    <button
                      type="button"
                      disabled={busyKey !== null}
                      onClick={() => void cancelOrder(order)}
                      className="rounded-lg border border-red-200 bg-red-50 px-3 py-1.5 text-xs font-bold text-red-700 hover:bg-red-100 disabled:opacity-60"
                    >
                      Cancelar
                    </button>
                  )}
                </div>
              </article>
            );
          })}
        </div>
      )}
    </section>
  );
}
