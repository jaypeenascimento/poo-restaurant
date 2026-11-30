import type { OrderStatus } from "../ops/types";

const STATUS_STYLES: Record<OrderStatus, string> = {
  CREATED: "bg-slate-100 text-slate-700",
  ACCEPTED: "bg-sky-100 text-sky-800",
  PREPARING: "bg-amber-100 text-amber-800",
  READY: "bg-emerald-100 text-emerald-800",
  OUT_FOR_DELIVERY: "bg-indigo-100 text-indigo-800",
  DELIVERY_FAILED: "bg-red-100 text-red-800",
  COMPLETED: "bg-emerald-600 text-white",
  CANCELLED: "bg-slate-300 text-slate-700",
};

const STATUS_LABELS: Record<OrderStatus, string> = {
  CREATED: "Criado",
  ACCEPTED: "Aceito",
  PREPARING: "Em Preparo",
  READY: "Pronto",
  OUT_FOR_DELIVERY: "Saiu para Entrega",
  DELIVERY_FAILED: "Falha na Entrega",
  COMPLETED: "Concluído",
  CANCELLED: "Cancelado",
};

export function OrderStatusBadge({ status }: { status: OrderStatus }) {
  return (
    <span
      className={`inline-block rounded-full px-2.5 py-0.5 text-xs font-bold ${STATUS_STYLES[status]}`}
    >
      {STATUS_LABELS[status]}
    </span>
  );
}

export function orderStatusLabel(status: OrderStatus): string {
  return STATUS_LABELS[status];
}
