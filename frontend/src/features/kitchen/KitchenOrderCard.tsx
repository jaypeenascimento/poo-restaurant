import {
  ORDER_STATUS_LABELS,
  ORDER_TYPE_LABELS,
  type OrderResponse,
} from "../ops/types";

interface KitchenOrderCardProps {
  order: OrderResponse;
  submitting: boolean;
  onStartPreparing: (orderId: string) => void;
  onMarkReady: (orderId: string) => void;
}

export function KitchenOrderCard({
  order,
  submitting,
  onStartPreparing,
  onMarkReady,
}: KitchenOrderCardProps) {
  const isAccepted = order.status === "ACCEPTED";
  const isPreparing = order.status === "PREPARING";
  const customerLabel =
    order.customerName?.trim() ||
    (order.channel === "TOTEM"
      ? "Cliente Totem"
      : order.tableNumber !== null
        ? `Mesa ${order.tableNumber}`
        : "Atendimento Presencial");

  const createdTime = new Date(order.createdAt).toLocaleTimeString("pt-BR", {
    hour: "2-digit",
    minute: "2-digit",
  });

  return (
    <article
      className={`flex flex-col justify-between rounded-2xl border bg-white p-5 shadow-sm transition ${
        isPreparing ? "border-amber-300 ring-1 ring-amber-200" : "border-slate-200"
      }`}
    >
      <div>
        <div className="flex flex-wrap items-start justify-between gap-2 border-b border-slate-100 pb-3">
          <div>
            <div className="flex items-center gap-2">
              <span className="font-mono text-lg font-extrabold text-slate-900">
                {order.orderCode}
              </span>
              {order.pickupCode && (
                <span className="rounded bg-slate-100 px-2 py-0.5 font-mono text-xs font-semibold text-slate-700">
                  Senha {order.pickupCode}
                </span>
              )}
            </div>
            <p className="mt-1 text-xs text-slate-500">
              {ORDER_TYPE_LABELS[order.orderType]}
              {order.tableNumber !== null ? ` • Mesa ${order.tableNumber}` : ""} • Canal{" "}
              {order.channel} • {createdTime}
            </p>
            <p className="mt-0.5 text-sm font-medium text-slate-700">{customerLabel}</p>
          </div>

          <span
            className={`rounded-full px-2.5 py-1 text-xs font-semibold ${
              isPreparing
                ? "bg-amber-100 text-amber-800"
                : "bg-sky-100 text-sky-800"
            }`}
          >
            {ORDER_STATUS_LABELS[order.status]}
          </span>
        </div>

        <ul className="mt-4 space-y-2.5">
          {order.items.map((item) => (
            <li
              key={item.id}
              className="rounded-xl bg-slate-50 px-3 py-2 text-sm text-slate-800"
            >
              <div className="flex items-baseline justify-between gap-2">
                <span className="font-semibold">
                  {item.quantity}x {item.menuItemName}
                </span>
              </div>
              {item.notes && item.notes.trim() !== "" && (
                <p className="mt-1 rounded bg-amber-50 px-2 py-1 text-xs font-medium text-amber-900">
                  Obs.: {item.notes}
                </p>
              )}
            </li>
          ))}
        </ul>
      </div>

      <div className="mt-5 border-t border-slate-100 pt-4">
        {isAccepted && (
          <button
            type="button"
            disabled={submitting}
            onClick={() => onStartPreparing(order.id)}
            className="w-full rounded-xl bg-amber-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-amber-700 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {submitting ? "Atualizando..." : "Iniciar Preparo"}
          </button>
        )}

        {isPreparing && (
          <button
            type="button"
            disabled={submitting}
            onClick={() => onMarkReady(order.id)}
            className="w-full rounded-xl bg-emerald-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-emerald-700 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {submitting ? "Atualizando..." : "Marcar Pronto"}
          </button>
        )}
      </div>
    </article>
  );
}
