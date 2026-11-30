import { OrderStatusBadge } from "./OrderStatusBadge";
import { formatCurrency, PAYMENT_METHOD_LABELS } from "./types";
import type { OrderResponse } from "../ops/types";

interface PaymentConfirmPanelProps {
  order: OrderResponse;
  busy: boolean;
  error: string | null;
  onConfirm: () => void;
  onDone: () => void;
  doneLabel?: string;
  highlightCode?: boolean;
}

/**
 * Single-action payment confirmation screen required by the UX guardrail:
 * after POST /orders returns 201 the customer/totem is taken straight here and
 * confirms with one button that calls POST /orders/{id}/confirm-payment.
 */
export function PaymentConfirmPanel({
  order,
  busy,
  error,
  onConfirm,
  onDone,
  doneLabel = "Continuar",
  highlightCode = false,
}: PaymentConfirmPanelProps) {
  const paid = order.payment?.status === "CONFIRMED";

  return (
    <div className="mx-auto max-w-2xl rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
      <div className="flex flex-wrap items-start justify-between gap-3 border-b border-slate-100 pb-5">
        <div>
          <span className="inline-block rounded-full bg-amber-100 px-3 py-1 text-xs font-semibold text-amber-800">
            {paid ? "Pagamento confirmado" : "Confirmar Pagamento"}
          </span>
          <h2 className="mt-2 text-2xl font-extrabold text-slate-900">
            Pedido {order.orderCode}
          </h2>
          <p className="mt-1 text-sm text-slate-500">
            Status atual: <OrderStatusBadge status={order.status} />
          </p>
        </div>
        {highlightCode && order.pickupCode && (
          <div className="rounded-xl bg-emerald-50 px-4 py-3 text-center ring-1 ring-emerald-200">
            <p className="text-xs font-semibold uppercase tracking-wider text-emerald-700">
              Senha de retirada
            </p>
            <p className="text-2xl font-black text-emerald-800">{order.pickupCode}</p>
          </div>
        )}
      </div>

      <ul className="mt-5 space-y-2">
        {order.items.map((item) => (
          <li key={item.id} className="flex items-center justify-between text-sm">
            <span className="text-slate-700">
              {item.quantity} × {item.menuItemName}
            </span>
            <span className="font-semibold text-slate-900">{formatCurrency(item.subtotal)}</span>
          </li>
        ))}
      </ul>

      <dl className="mt-5 space-y-2 border-t border-slate-100 pt-4 text-sm">
        <div className="flex justify-between">
          <dt className="text-slate-500">Subtotal</dt>
          <dd className="font-semibold text-slate-900">{formatCurrency(order.subtotal)}</dd>
        </div>
        {order.deliveryFee > 0 && (
          <div className="flex justify-between">
            <dt className="text-slate-500">Taxa de entrega</dt>
            <dd className="font-semibold text-slate-900">{formatCurrency(order.deliveryFee)}</dd>
          </div>
        )}
        {order.discountAmount > 0 && (
          <div className="flex justify-between text-emerald-700">
            <dt>
              Desconto
              {order.couponCode ? ` (${order.couponCode})` : ""}
              {order.pointsRedeemed > 0 ? ` (${order.pointsRedeemed} pontos)` : ""}
            </dt>
            <dd className="font-semibold">− {formatCurrency(order.discountAmount)}</dd>
          </div>
        )}
        <div className="flex justify-between border-t border-slate-100 pt-2 text-base">
          <dt className="font-bold text-slate-900">Total</dt>
          <dd className="font-black text-slate-900">{formatCurrency(order.finalTotal)}</dd>
        </div>
        {order.payment && (
          <div className="flex justify-between text-slate-500">
            <dt>Forma de pagamento</dt>
            <dd className="font-semibold">
              {PAYMENT_METHOD_LABELS[order.payment.method]}
            </dd>
          </div>
        )}
      </dl>

      {error && (
        <div
          role="alert"
          className="mt-5 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700"
        >
          {error}
        </div>
      )}

      <div className="mt-6">
        {paid ? (
          <button
            type="button"
            onClick={onDone}
            className="w-full rounded-xl bg-emerald-600 px-4 py-3 text-sm font-bold text-white transition hover:bg-emerald-700"
          >
            {doneLabel}
          </button>
        ) : (
          <button
            type="button"
            onClick={onConfirm}
            disabled={busy}
            className="w-full rounded-xl bg-amber-600 px-4 py-3 text-sm font-bold text-white transition hover:bg-amber-700 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {busy ? "Confirmando..." : "Confirmar Pagamento"}
          </button>
        )}
      </div>

      <p className="mt-3 text-center text-xs text-slate-400">
        A confirmação chama <code className="font-mono">POST /orders/{order.id}/confirm-payment</code>.
      </p>
    </div>
  );
}
