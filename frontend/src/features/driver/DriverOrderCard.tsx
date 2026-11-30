import { useState } from "react";
import {
  DELIVERY_ZONE_LABELS,
  ORDER_STATUS_LABELS,
  type OrderResponse,
} from "../ops/types";

interface DriverOrderCardProps {
  order: OrderResponse;
  mode: "available" | "assigned";
  submitting: boolean;
  onAssign?: (orderId: string) => void;
  onFailDelivery?: (orderId: string, reason?: string) => void;
}

const currencyFormatter = new Intl.NumberFormat("pt-BR", {
  style: "currency",
  currency: "BRL",
});

export function DriverOrderCard({
  order,
  mode,
  submitting,
  onAssign,
  onFailDelivery,
}: DriverOrderCardProps) {
  const [showFailForm, setShowFailForm] = useState(false);
  const [reason, setReason] = useState("");

  const isFailedBefore = order.status === "DELIVERY_FAILED";
  const zoneLabel = order.deliveryZone
    ? DELIVERY_ZONE_LABELS[order.deliveryZone] ?? order.deliveryZone
    : "Zona não informada";
  const estimatedTime = order.estimatedDeliveryTime
    ? new Date(order.estimatedDeliveryTime).toLocaleTimeString("pt-BR", {
        hour: "2-digit",
        minute: "2-digit",
      })
    : null;

  function handleConfirmFail() {
    if (!onFailDelivery) {
      return;
    }
    const trimmed = reason.trim();
    onFailDelivery(order.id, trimmed.length > 0 ? trimmed : undefined);
  }

  return (
    <article
      className={`flex flex-col justify-between rounded-2xl border bg-white p-5 shadow-sm ${
        isFailedBefore ? "border-rose-300 ring-1 ring-rose-100" : "border-slate-200"
      }`}
    >
      <div className="space-y-3">
        <div className="flex flex-wrap items-start justify-between gap-2 border-b border-slate-100 pb-3">
          <div>
            <div className="flex items-center gap-2">
              <span className="font-mono text-lg font-extrabold text-slate-900">
                {order.orderCode}
              </span>
              <span className="rounded-md bg-amber-100 px-2 py-0.5 text-xs font-semibold text-amber-900">
                {zoneLabel}
              </span>
            </div>
            <p className="mt-1 text-sm font-medium text-slate-700">
              Cliente: {order.customerName?.trim() || "Cliente"}
            </p>
          </div>

          <span
            className={`rounded-full px-2.5 py-1 text-xs font-semibold ${
              isFailedBefore
                ? "bg-rose-100 text-rose-800"
                : mode === "assigned"
                  ? "bg-indigo-100 text-indigo-800"
                  : "bg-emerald-100 text-emerald-800"
            }`}
          >
            {ORDER_STATUS_LABELS[order.status]}
          </span>
        </div>

        <div className="rounded-xl bg-slate-50 p-3 text-sm">
          <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
            Endereço de Entrega
          </p>
          <p className="mt-1 font-medium text-slate-900">
            {order.deliveryAddress?.trim() || "Endereço não informado"}
          </p>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-600">
          <span>
            Itens:{" "}
            <strong className="text-slate-800">
              {order.items.reduce((total, item) => total + item.quantity, 0)}
            </strong>{" "}
            ({order.items.map((item) => `${item.quantity}x ${item.menuItemName}`).join(", ")})
          </span>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2 border-t border-slate-100 pt-2 text-xs text-slate-500">
          <span>
            Total:{" "}
            <strong className="text-slate-800">
              {currencyFormatter.format(order.finalTotal)}
            </strong>{" "}
            • Taxa {currencyFormatter.format(order.deliveryFee)}
          </span>
          {estimatedTime && <span>Previsão: {estimatedTime}</span>}
        </div>
      </div>

      <div className="mt-4 border-t border-slate-100 pt-4">
        {mode === "available" && onAssign && (
          <button
            type="button"
            disabled={submitting}
            onClick={() => onAssign(order.id)}
            className="w-full rounded-xl bg-amber-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-amber-700 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {submitting ? "Atribuindo..." : "Assumir Entrega"}
          </button>
        )}

        {mode === "assigned" && onFailDelivery && (
          <div className="space-y-3">
            <p className="text-xs text-slate-500">
              A conclusão da entrega é confirmada pelo cliente no aplicativo (ou pelo gerente).
            </p>

            {!showFailForm ? (
              <button
                type="button"
                disabled={submitting}
                onClick={() => setShowFailForm(true)}
                className="w-full rounded-xl border border-rose-300 bg-rose-50 px-4 py-2.5 text-sm font-semibold text-rose-700 transition hover:bg-rose-100 disabled:cursor-not-allowed disabled:opacity-60"
              >
                Registrar Falha
              </button>
            ) : (
              <div className="space-y-2 rounded-xl border border-rose-200 bg-rose-50/70 p-3">
                <label
                  htmlFor={`fail-reason-${order.id}`}
                  className="block text-xs font-semibold text-rose-900"
                >
                  Motivo da falha (opcional)
                </label>
                <input
                  id={`fail-reason-${order.id}`}
                  type="text"
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                  placeholder="Ex.: Endereço não localizado"
                  className="w-full rounded-lg border border-rose-200 bg-white px-3 py-1.5 text-sm text-slate-900 focus:border-rose-400 focus:outline-none"
                />
                <div className="flex gap-2">
                  <button
                    type="button"
                    disabled={submitting}
                    onClick={handleConfirmFail}
                    className="flex-1 rounded-lg bg-rose-600 px-3 py-2 text-xs font-semibold text-white transition hover:bg-rose-700 disabled:opacity-60"
                  >
                    {submitting ? "Registrando..." : "Confirmar Falha"}
                  </button>
                  <button
                    type="button"
                    disabled={submitting}
                    onClick={() => {
                      setShowFailForm(false);
                      setReason("");
                    }}
                    className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                  >
                    Cancelar
                  </button>
                </div>
              </div>
            )}
          </div>
        )}
      </div>
    </article>
  );
}
