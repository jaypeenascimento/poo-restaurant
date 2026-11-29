import {
  ORDER_STATUS_LABELS,
  ORDER_TYPE_LABELS,
  type DisplayOrderResponse,
} from "../ops/types";

interface DisplayColumnProps {
  title: string;
  subtitle: string;
  orders: DisplayOrderResponse[];
  variant: "preparing" | "ready";
  emptyMessage: string;
}

export function DisplayColumn({
  title,
  subtitle,
  orders,
  variant,
  emptyMessage,
}: DisplayColumnProps) {
  const isReady = variant === "ready";

  return (
    <section
      className={`flex flex-col rounded-2xl border p-6 shadow-lg ${
        isReady
          ? "border-emerald-500/40 bg-emerald-950/30"
          : "border-amber-500/40 bg-amber-950/25"
      }`}
    >
      <header className="flex items-center justify-between border-b border-slate-800 pb-4">
        <div>
          <h2
            className={`text-2xl font-extrabold tracking-tight sm:text-3xl ${
              isReady ? "text-emerald-300" : "text-amber-300"
            }`}
          >
            {title}
          </h2>
          <p className="mt-1 text-sm text-slate-400">{subtitle}</p>
        </div>
        <span
          className={`flex h-11 min-w-[2.75rem] items-center justify-center rounded-xl px-3 text-xl font-bold ${
            isReady
              ? "bg-emerald-500/20 text-emerald-200 ring-1 ring-emerald-400/40"
              : "bg-amber-500/20 text-amber-200 ring-1 ring-amber-400/40"
          }`}
        >
          {orders.length}
        </span>
      </header>

      {orders.length === 0 ? (
        <div className="flex flex-1 items-center justify-center py-16 text-center text-slate-500">
          <p className="text-lg">{emptyMessage}</p>
        </div>
      ) : (
        <ul className="mt-5 grid gap-4 sm:grid-cols-2">
          {orders.map((order) => {
            const customerLabel =
              order.customerName?.trim() ||
              (order.orderType === "TABLE" ? "Consumo na Mesa" : "Retirada Balcão");
            const statusLabel = ORDER_STATUS_LABELS[order.status] ?? order.status;

            return (
              <li
                key={order.id}
                className={`rounded-xl border p-4 transition ${
                  isReady
                    ? "border-emerald-400/40 bg-emerald-900/40"
                    : "border-slate-700 bg-slate-900/80"
                }`}
              >
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <span className="font-mono text-2xl font-black tracking-tight text-white">
                      {order.pickupCode || order.orderCode}
                    </span>
                    {order.pickupCode && order.pickupCode !== order.orderCode && (
                      <p className="mt-0.5 font-mono text-xs text-slate-400">
                        Pedido {order.orderCode}
                      </p>
                    )}
                  </div>
                  <span
                    className={`rounded-full px-2.5 py-1 text-xs font-semibold ${
                      isReady
                        ? "bg-emerald-500/25 text-emerald-200"
                        : "bg-amber-500/20 text-amber-200"
                    }`}
                  >
                    {statusLabel}
                  </span>
                </div>

                <div className="mt-3 flex items-center justify-between gap-2 border-t border-slate-800/80 pt-3">
                  <p className="truncate text-base font-semibold text-slate-100">
                    {customerLabel}
                  </p>
                  <span className="shrink-0 rounded bg-slate-800 px-2 py-0.5 text-xs font-medium text-slate-300">
                    {ORDER_TYPE_LABELS[order.orderType]}
                  </span>
                </div>
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}
