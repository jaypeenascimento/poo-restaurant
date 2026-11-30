import { useState } from "react";
import { api, ApiError } from "../../services/api";
import type { OrderResponse, ReviewResponse } from "../ops/types";
import { OrderStatusBadge } from "../checkout/OrderStatusBadge";
import { formatCurrency } from "../checkout/types";

interface MyOrdersPanelProps {
  orders: OrderResponse[];
  loading: boolean;
  onRefresh: () => Promise<void>;
  onNotify: (message: string | null) => void;
}

const CANCELLABLE_STATUSES = new Set(["CREATED", "ACCEPTED", "PREPARING"]);

export function MyOrdersPanel({ orders, loading, onRefresh, onNotify }: MyOrdersPanelProps) {
  const [busyId, setBusyId] = useState<string | null>(null);
  const [reviewingId, setReviewingId] = useState<string | null>(null);
  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState("");
  const [error, setError] = useState<string | null>(null);

  async function runAction(orderId: string, path: string, successMessage: string) {
    setBusyId(orderId);
    setError(null);
    onNotify(null);

    try {
      await api.post<OrderResponse>(path);
      await onRefresh();
      onNotify(successMessage);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível concluir a ação.");
    } finally {
      setBusyId(null);
    }
  }

  async function submitReview(orderId: string) {
    setBusyId(orderId);
    setError(null);

    try {
      await api.post<ReviewResponse>(`/orders/${orderId}/review`, {
        rating,
        comment: comment.trim() || null,
      });
      setReviewingId(null);
      setComment("");
      setRating(5);
      await onRefresh();
      onNotify("Avaliação registrada com sucesso!");
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível registrar a avaliação.");
    } finally {
      setBusyId(null);
    }
  }

  if (loading && orders.length === 0) {
    return (
      <div className="rounded-2xl border border-slate-200 bg-white py-16 text-center text-sm text-slate-500">
        Carregando seus pedidos...
      </div>
    );
  }

  if (orders.length === 0) {
    return (
      <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-10 text-center text-sm text-slate-500">
        Você ainda não fez pedidos. Monte seu carrinho na aba Cardápio.
      </div>
    );
  }

  return (
    <div className="space-y-4">
      {error && (
        <div
          role="alert"
          className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700"
        >
          {error}
        </div>
      )}

      {orders.map((order) => (
        <article
          key={order.id}
          className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"
        >
          <div className="flex flex-wrap items-start justify-between gap-3">
            <div>
              <div className="flex items-center gap-2">
                <h3 className="text-base font-bold text-slate-900">{order.orderCode}</h3>
                <OrderStatusBadge status={order.status} />
              </div>
              <p className="mt-1 text-xs text-slate-500">
                {order.orderType}
                {order.tableNumber ? ` • Mesa ${order.tableNumber}` : ""}
                {order.pickupCode ? ` • Senha ${order.pickupCode}` : ""}
                {" • "}
                {new Date(order.createdAt).toLocaleString("pt-BR")}
              </p>
            </div>
            <div className="text-right">
              <p className="text-lg font-black text-slate-900">{formatCurrency(order.finalTotal)}</p>
              <p className="text-xs text-slate-500">
                Pagamento: {order.payment?.status ?? "—"}
              </p>
            </div>
          </div>

          <ul className="mt-3 flex flex-wrap gap-2 text-xs text-slate-600">
            {order.items.map((item) => (
              <li key={item.id} className="rounded bg-slate-100 px-2 py-1">
                {item.quantity}× {item.menuItemName}
              </li>
            ))}
          </ul>

          {order.deliveryAddress && (
            <p className="mt-3 text-xs text-slate-500">
              Entrega: {order.deliveryAddress}
              {order.deliveryZone ? ` (${order.deliveryZone})` : ""}
            </p>
          )}

          <div className="mt-4 flex flex-wrap gap-2">
            {order.orderType === "DELIVERY" && order.status === "OUT_FOR_DELIVERY" && (
              <button
                type="button"
                disabled={busyId === order.id}
                onClick={() =>
                  void runAction(order.id, `/orders/${order.id}/deliver`, "Recebimento confirmado!")
                }
                className="rounded-lg bg-emerald-600 px-3 py-1.5 text-xs font-bold text-white transition hover:bg-emerald-700 disabled:opacity-60"
              >
                Confirmar Recebimento
              </button>
            )}

            {CANCELLABLE_STATUSES.has(order.status) && (
              <button
                type="button"
                disabled={busyId === order.id}
                onClick={() =>
                  void runAction(order.id, `/orders/${order.id}/cancel`, "Pedido cancelado.")
                }
                className="rounded-lg border border-red-200 bg-red-50 px-3 py-1.5 text-xs font-bold text-red-700 transition hover:bg-red-100 disabled:opacity-60"
              >
                Cancelar
              </button>
            )}

            {order.status === "COMPLETED" && !order.review && (
              <button
                type="button"
                onClick={() => {
                  setReviewingId(reviewingId === order.id ? null : order.id);
                  setError(null);
                }}
                className="rounded-lg border border-amber-300 bg-amber-50 px-3 py-1.5 text-xs font-bold text-amber-800 transition hover:bg-amber-100"
              >
                {reviewingId === order.id ? "Fechar avaliação" : "Avaliar 1–5 estrelas"}
              </button>
            )}

            {order.review && (
              <span className="rounded-lg bg-emerald-50 px-3 py-1.5 text-xs font-semibold text-emerald-700">
                Avaliado com {order.review.rating}★
              </span>
            )}
          </div>

          {reviewingId === order.id && (
            <div className="mt-4 rounded-xl bg-slate-50 p-4">
              <p className="text-sm font-semibold text-slate-700">Sua avaliação</p>
              <div className="mt-2 flex gap-1">
                {[1, 2, 3, 4, 5].map((star) => (
                  <button
                    key={star}
                    type="button"
                    onClick={() => setRating(star)}
                    aria-label={`${star} estrelas`}
                    className={`text-2xl leading-none transition ${
                      star <= rating ? "text-amber-500" : "text-slate-300"
                    }`}
                  >
                    ★
                  </button>
                ))}
              </div>
              <textarea
                value={comment}
                onChange={(event) => setComment(event.target.value)}
                placeholder="Conte como foi sua experiência (opcional)"
                rows={2}
                className="mt-3 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
              />
              <button
                type="button"
                disabled={busyId === order.id}
                onClick={() => void submitReview(order.id)}
                className="mt-3 rounded-lg bg-amber-600 px-4 py-2 text-xs font-bold text-white transition hover:bg-amber-700 disabled:opacity-60"
              >
                {busyId === order.id ? "Enviando..." : "Enviar avaliação"}
              </button>
            </div>
          )}
        </article>
      ))}
    </div>
  );
}
