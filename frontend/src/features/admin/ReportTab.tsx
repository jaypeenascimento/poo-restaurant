import { useCallback, useEffect, useState } from "react";
import { api, ApiError } from "../../services/api";
import { formatCurrency, type ReportSummaryResponse } from "../checkout/types";

const CHANNEL_LABELS: Record<string, string> = {
  APP: "Aplicativo",
  TOTEM: "Totem",
  POS: "PDV",
  WAITER: "Garçom",
};

const ORDER_TYPE_LABELS: Record<string, string> = {
  DELIVERY: "Delivery",
  PICKUP: "Retirada",
  TABLE: "Mesa",
};

export function ReportTab() {
  const [summary, setSummary] = useState<ReportSummaryResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const data = await api.get<ReportSummaryResponse>("/reports/summary");
      setSummary(data);
      setError(null);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível carregar o relatório.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <section className="space-y-4">
      <div className="flex items-center justify-between">
        <h2 className="text-lg font-bold text-slate-900">Relatório Gerencial</h2>
        <button
          type="button"
          onClick={() => void load()}
          className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100"
        >
          Atualizar
        </button>
      </div>

      {error && (
        <div
          role="alert"
          className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700"
        >
          {error}
        </div>
      )}

      {loading && !summary ? (
        <div className="rounded-2xl border border-slate-200 bg-white py-12 text-center text-sm text-slate-500">
          Carregando relatório...
        </div>
      ) : summary ? (
        <>
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                Faturamento
              </p>
              <p className="mt-2 text-2xl font-black text-slate-900">
                {formatCurrency(summary.totalRevenue)}
              </p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                Pedidos pagos
              </p>
              <p className="mt-2 text-2xl font-black text-slate-900">{summary.totalOrders}</p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                Entregas concluídas
              </p>
              <p className="mt-2 text-2xl font-black text-emerald-700">
                {summary.completedDeliveries}
              </p>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                Falhas de entrega
              </p>
              <p className="mt-2 text-2xl font-black text-red-600">{summary.failedDeliveries}</p>
            </div>
          </div>

          <div className="grid gap-4 lg:grid-cols-2">
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <h3 className="text-sm font-bold text-slate-900">Receita por canal</h3>
              <ul className="mt-3 space-y-2">
                {Object.entries(summary.revenueByChannel).map(([channel, value]) => (
                  <li key={channel} className="flex items-center justify-between text-sm">
                    <span className="text-slate-600">{CHANNEL_LABELS[channel] ?? channel}</span>
                    <span className="font-semibold text-slate-900">{formatCurrency(value)}</span>
                  </li>
                ))}
                {Object.keys(summary.revenueByChannel).length === 0 && (
                  <li className="text-sm text-slate-400">Sem vendas confirmadas.</li>
                )}
              </ul>
            </div>
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <h3 className="text-sm font-bold text-slate-900">Receita por tipo de pedido</h3>
              <ul className="mt-3 space-y-2">
                {Object.entries(summary.revenueByOrderType).map(([type, value]) => (
                  <li key={type} className="flex items-center justify-between text-sm">
                    <span className="text-slate-600">{ORDER_TYPE_LABELS[type] ?? type}</span>
                    <span className="font-semibold text-slate-900">{formatCurrency(value)}</span>
                  </li>
                ))}
                {Object.keys(summary.revenueByOrderType).length === 0 && (
                  <li className="text-sm text-slate-400">Sem vendas confirmadas.</li>
                )}
              </ul>
            </div>
          </div>
        </>
      ) : null}
    </section>
  );
}
