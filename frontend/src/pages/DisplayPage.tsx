import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { DisplayColumn } from "../features/display/DisplayColumn";
import type { DisplayOrderResponse } from "../features/ops/types";
import { api, ApiError } from "../services/api";

const POLLING_INTERVAL_MS = 5000;

export function DisplayPage() {
  const [orders, setOrders] = useState<DisplayOrderResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [lastUpdated, setLastUpdated] = useState<Date | null>(null);

  const fetchDisplayOrders = useCallback(async () => {
    try {
      const data = await api.get<DisplayOrderResponse[]>("/orders/display", {
        skipAuth: true,
      });
      setOrders(data ?? []);
      setError(null);
      setLastUpdated(new Date());
    } catch (err) {
      if (err instanceof ApiError) {
        setError(`Erro ao carregar painel (${err.status}): ${err.message}`);
      } else {
        setError("Sem conexão com o servidor. Tentando novamente em 5 segundos...");
      }
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void fetchDisplayOrders();
    const timer = window.setInterval(() => {
      void fetchDisplayOrders();
    }, POLLING_INTERVAL_MS);

    return () => {
      window.clearInterval(timer);
    };
  }, [fetchDisplayOrders]);

  const preparingOrders = orders.filter((order) => order.status === "PREPARING");
  const readyOrders = orders.filter((order) => order.status === "READY");

  return (
    <div className="min-h-screen bg-slate-950 px-6 py-6 text-slate-100">
      <div className="mx-auto flex max-w-7xl flex-col gap-6">
        <header className="flex flex-wrap items-center justify-between gap-4 border-b border-slate-800 pb-5">
          <div>
            <span className="inline-block rounded-full bg-amber-500/20 px-3 py-1 text-xs font-semibold uppercase tracking-wider text-amber-300">
              Telão de Chamada — Atualização a cada 5s
            </span>
            <h1 className="mt-2 text-3xl font-black tracking-tight text-white sm:text-4xl">
              Acompanhamento de Pedidos
            </h1>
          </div>

          <div className="flex items-center gap-4">
            {lastUpdated && (
              <span className="text-xs text-slate-400">
                Atualizado às{" "}
                {lastUpdated.toLocaleTimeString("pt-BR", {
                  hour: "2-digit",
                  minute: "2-digit",
                  second: "2-digit",
                })}
              </span>
            )}
            <Link
              to="/"
              className="rounded-lg border border-slate-700 px-3 py-1.5 text-xs font-medium text-slate-300 transition hover:bg-slate-800"
            >
              ← Hub
            </Link>
          </div>
        </header>

        {error && (
          <div
            role="alert"
            className="rounded-xl border border-red-500/40 bg-red-950/60 px-4 py-3 text-sm text-red-200"
          >
            {error}
          </div>
        )}

        {loading && orders.length === 0 ? (
          <div className="flex items-center justify-center rounded-2xl border border-slate-800 bg-slate-900/50 py-24 text-slate-400">
            Carregando pedidos do telão...
          </div>
        ) : (
          <main className="grid gap-6 lg:grid-cols-2">
            <DisplayColumn
              title="Em Preparo"
              subtitle="Pedidos sendo preparados na cozinha"
              orders={preparingOrders}
              variant="preparing"
              emptyMessage="Nenhum pedido em preparo no momento."
            />
            <DisplayColumn
              title="Prontos para Retirada"
              subtitle="Retire no balcão ou aguarde na mesa"
              orders={readyOrders}
              variant="ready"
              emptyMessage="Nenhum pedido pronto para retirada no momento."
            />
          </main>
        )}
      </div>
    </div>
  );
}
