import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { KitchenOrderCard } from "../features/kitchen/KitchenOrderCard";
import { OpsLoginPanel, type QuickFillUser } from "../features/ops/OpsLoginPanel";
import type { OrderResponse } from "../features/ops/types";
import { api, ApiError, clearAuth, getAuth, type AuthSession, type UserRole } from "../services/api";

const POLLING_INTERVAL_MS = 5000;
const ALLOWED_ROLES: UserRole[] = ["EMPLOYEE", "MANAGER"];

const KITCHEN_QUICK_USERS: QuickFillUser[] = [
  {
    label: "Carlos Atendente (EMPLOYEE)",
    email: "employee@restaurant.com",
    password: "123456",
    role: "EMPLOYEE",
  },
  {
    label: "Ana Gerente (MANAGER)",
    email: "manager@restaurant.com",
    password: "123456",
    role: "MANAGER",
  },
];

function isAllowedSession(session: AuthSession | null): session is AuthSession {
  return session !== null && ALLOWED_ROLES.includes(session.role);
}

export function KitchenPage() {
  const [session, setSession] = useState<AuthSession | null>(() => {
    const current = getAuth();
    return isAllowedSession(current) ? current : null;
  });
  const [orders, setOrders] = useState<OrderResponse[]>([]);
  const [loading, setLoading] = useState(false);
  const [submittingId, setSubmittingId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [lastUpdated, setLastUpdated] = useState<Date | null>(null);

  const fetchKitchenOrders = useCallback(async () => {
    if (!isAllowedSession(getAuth())) {
      return;
    }

    try {
      const data = await api.get<OrderResponse[]>("/orders?status=ACCEPTED,PREPARING");
      setOrders(data ?? []);
      setError(null);
      setLastUpdated(new Date());
    } catch (err) {
      if (err instanceof ApiError) {
        if (err.status === 401 || err.status === 403) {
          clearAuth();
          setSession(null);
        }
        setError(err.message);
      } else {
        setError("Não foi possível atualizar a fila da cozinha.");
      }
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (!session) {
      return;
    }

    setLoading(true);
    void fetchKitchenOrders();

    const timer = window.setInterval(() => {
      void fetchKitchenOrders();
    }, POLLING_INTERVAL_MS);

    return () => {
      window.clearInterval(timer);
    };
  }, [session, fetchKitchenOrders]);

  async function handleTransition(orderId: string, action: "start-preparing" | "mark-ready") {
    setSubmittingId(orderId);
    setError(null);

    try {
      await api.post<OrderResponse>(`/orders/${orderId}/${action}`);
      await fetchKitchenOrders();
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
      } else {
        setError("Erro ao atualizar status do pedido.");
      }
    } finally {
      setSubmittingId(null);
    }
  }

  function handleLogout() {
    clearAuth();
    setSession(null);
    setOrders([]);
    setError(null);
  }

  if (!session) {
    return (
      <OpsLoginPanel
        title="Fila da Cozinha"
        subtitle="Autentique-se como Atendente ou Gerente para operar o preparo dos pedidos."
        allowedRoles={ALLOWED_ROLES}
        quickFillUsers={KITCHEN_QUICK_USERS}
        onAuthenticated={(newSession) => setSession(newSession)}
      />
    );
  }

  const acceptedOrders = orders.filter((order) => order.status === "ACCEPTED");
  const preparingOrders = orders.filter((order) => order.status === "PREPARING");

  return (
    <div className="min-h-screen bg-slate-50 px-6 py-8">
      <div className="mx-auto max-w-7xl space-y-6">
        <header className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <div>
            <span className="inline-block rounded-full bg-amber-100 px-3 py-1 text-xs font-semibold text-amber-800">
              Cozinha • Polling 5s
            </span>
            <h1 className="mt-2 text-2xl font-extrabold text-slate-900 sm:text-3xl">
              Fila da Cozinha
            </h1>
            <p className="mt-1 text-sm text-slate-500">
              Operador: <strong className="text-slate-700">{session.name ?? session.role}</strong>{" "}
              (<code className="font-mono text-xs">{session.role}</code>)
              {lastUpdated && (
                <span className="ml-3 text-xs text-slate-400">
                  Atualizado às{" "}
                  {lastUpdated.toLocaleTimeString("pt-BR", {
                    hour: "2-digit",
                    minute: "2-digit",
                    second: "2-digit",
                  })}
                </span>
              )}
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => void fetchKitchenOrders()}
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 transition hover:bg-slate-100"
            >
              Atualizar agora
            </button>
            <Link
              to="/"
              className="rounded-lg border border-slate-300 px-3 py-2 text-xs font-semibold text-slate-700 transition hover:bg-slate-100"
            >
              ← Hub
            </Link>
            <button
              type="button"
              onClick={handleLogout}
              className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs font-semibold text-red-700 transition hover:bg-red-100"
            >
              Sair
            </button>
          </div>
        </header>

        {error && (
          <div
            role="alert"
            className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700"
          >
            {error}
          </div>
        )}

        {loading && orders.length === 0 ? (
          <div className="rounded-2xl border border-slate-200 bg-white py-20 text-center text-slate-500 shadow-sm">
            Carregando pedidos da cozinha...
          </div>
        ) : (
          <div className="grid gap-8 lg:grid-cols-2">
            <section className="space-y-4">
              <div className="flex items-center justify-between">
                <h2 className="text-lg font-bold text-slate-900">
                  Aguardando Preparo (Aceitos)
                </h2>
                <span className="rounded-full bg-sky-100 px-3 py-0.5 text-xs font-bold text-sky-800">
                  {acceptedOrders.length}
                </span>
              </div>

              {acceptedOrders.length === 0 ? (
                <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-10 text-center text-sm text-slate-500">
                  Nenhum pedido aguardando início de preparo.
                </div>
              ) : (
                <div className="grid gap-4">
                  {acceptedOrders.map((order) => (
                    <KitchenOrderCard
                      key={order.id}
                      order={order}
                      submitting={submittingId === order.id}
                      onStartPreparing={(id) => void handleTransition(id, "start-preparing")}
                      onMarkReady={(id) => void handleTransition(id, "mark-ready")}
                    />
                  ))}
                </div>
              )}
            </section>

            <section className="space-y-4">
              <div className="flex items-center justify-between">
                <h2 className="text-lg font-bold text-slate-900">Em Preparo</h2>
                <span className="rounded-full bg-amber-100 px-3 py-0.5 text-xs font-bold text-amber-800">
                  {preparingOrders.length}
                </span>
              </div>

              {preparingOrders.length === 0 ? (
                <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-10 text-center text-sm text-slate-500">
                  Nenhum pedido em preparo no momento.
                </div>
              ) : (
                <div className="grid gap-4">
                  {preparingOrders.map((order) => (
                    <KitchenOrderCard
                      key={order.id}
                      order={order}
                      submitting={submittingId === order.id}
                      onStartPreparing={(id) => void handleTransition(id, "start-preparing")}
                      onMarkReady={(id) => void handleTransition(id, "mark-ready")}
                    />
                  ))}
                </div>
              )}
            </section>
          </div>
        )}
      </div>
    </div>
  );
}
