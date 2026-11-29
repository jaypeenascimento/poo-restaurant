import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { DriverOrderCard } from "../features/driver/DriverOrderCard";
import { OpsLoginPanel, type QuickFillUser } from "../features/ops/OpsLoginPanel";
import {
  MAX_CONCURRENT_DELIVERIES,
  type FailDeliveryRequest,
  type OrderResponse,
} from "../features/ops/types";
import { api, ApiError, clearAuth, getAuth, type AuthSession, type UserRole } from "../services/api";

const ALLOWED_ROLES: UserRole[] = ["DELIVERY_DRIVER"];

const DRIVER_QUICK_USERS: QuickFillUser[] = [
  {
    label: "Marcos Entregador (driver1)",
    email: "driver1@restaurant.com",
    password: "123456",
    role: "DELIVERY_DRIVER",
  },
  {
    label: "Julia Entregadora (driver2)",
    email: "driver2@restaurant.com",
    password: "123456",
    role: "DELIVERY_DRIVER",
  },
];

type DriverTab = "available" | "mine";

function isDriverSession(session: AuthSession | null): session is AuthSession {
  return session !== null && ALLOWED_ROLES.includes(session.role);
}

export function DriverPage() {
  const [session, setSession] = useState<AuthSession | null>(() => {
    const current = getAuth();
    return isDriverSession(current) ? current : null;
  });
  const [activeTab, setActiveTab] = useState<DriverTab>("available");
  const [orders, setOrders] = useState<OrderResponse[]>([]);
  const [loading, setLoading] = useState(false);
  const [submittingId, setSubmittingId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const fetchDriverOrders = useCallback(async () => {
    if (!isDriverSession(getAuth())) {
      return;
    }

    try {
      const data = await api.get<OrderResponse[]>("/orders");
      setOrders(data ?? []);
      setError(null);
    } catch (err) {
      if (err instanceof ApiError) {
        if (err.status === 401 || err.status === 403) {
          clearAuth();
          setSession(null);
        }
        setError(err.message);
      } else {
        setError("Não foi possível carregar as entregas.");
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
    void fetchDriverOrders();
  }, [session, fetchDriverOrders]);

  async function handleAssignDelivery(orderId: string) {
    setSubmittingId(orderId);
    setError(null);
    setFeedback(null);

    try {
      const updated = await api.post<OrderResponse>(`/orders/${orderId}/assign-delivery`);
      setFeedback(`Entrega ${updated.orderCode} atribuída a você.`);
      await fetchDriverOrders();
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
      } else {
        setError("Não foi possível assumir a entrega.");
      }
    } finally {
      setSubmittingId(null);
    }
  }

  async function handleFailDelivery(orderId: string, reason?: string) {
    setSubmittingId(orderId);
    setError(null);
    setFeedback(null);

    try {
      const payload: FailDeliveryRequest | undefined = reason ? { reason } : undefined;
      const updated = await api.post<OrderResponse>(
        `/orders/${orderId}/fail-delivery`,
        payload
      );
      setFeedback(`Falha registrada para o pedido ${updated.orderCode}. Vaga liberada.`);
      await fetchDriverOrders();
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
      } else {
        setError("Não foi possível registrar falha na entrega.");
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
    setFeedback(null);
  }

  if (!session) {
    return (
      <OpsLoginPanel
        title="Painel do Entregador"
        subtitle="Autentique-se com sua conta de entregador para visualizar e assumir entregas."
        allowedRoles={ALLOWED_ROLES}
        quickFillUsers={DRIVER_QUICK_USERS}
        onAuthenticated={(newSession) => setSession(newSession)}
      />
    );
  }

  const availableOrders = orders.filter(
    (order) =>
      order.orderType === "DELIVERY" &&
      (order.status === "READY" || order.status === "DELIVERY_FAILED")
  );
  const myDeliveries = orders.filter(
    (order) =>
      order.orderType === "DELIVERY" &&
      order.status === "OUT_FOR_DELIVERY" &&
      order.driverId === session.userId
  );

  const activeCount = myDeliveries.length;
  const limitReached = activeCount >= MAX_CONCURRENT_DELIVERIES;

  return (
    <div className="min-h-screen bg-slate-50 px-6 py-8">
      <div className="mx-auto max-w-6xl space-y-6">
        <header className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <div>
            <span className="inline-block rounded-full bg-amber-100 px-3 py-1 text-xs font-semibold text-amber-800">
              Entregador
            </span>
            <h1 className="mt-2 text-2xl font-extrabold text-slate-900 sm:text-3xl">
              Painel do Entregador
            </h1>
            <p className="mt-1 text-sm text-slate-500">
              Conectado como{" "}
              <strong className="text-slate-700">{session.name ?? "Entregador"}</strong>
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <div
              className={`rounded-xl border px-4 py-2 text-sm font-bold ${
                limitReached
                  ? "border-rose-200 bg-rose-50 text-rose-800"
                  : "border-emerald-200 bg-emerald-50 text-emerald-800"
              }`}
            >
              Entregas ativas: {activeCount} / {MAX_CONCURRENT_DELIVERIES}
            </div>
            <button
              type="button"
              onClick={() => void fetchDriverOrders()}
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 transition hover:bg-slate-100"
            >
              Atualizar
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

        {limitReached && (
          <div className="rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
            Você atingiu o limite máximo de {MAX_CONCURRENT_DELIVERIES} entregas simultâneas.
            Aguarde a confirmação de entrega ou registre uma falha para liberar uma vaga.
          </div>
        )}

        {feedback && (
          <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
            {feedback}
          </div>
        )}

        {error && (
          <div
            role="alert"
            className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700"
          >
            {error}
          </div>
        )}

        <div className="flex gap-2 border-b border-slate-200">
          <button
            type="button"
            onClick={() => setActiveTab("available")}
            className={`border-b-2 px-4 py-2.5 text-sm font-semibold transition ${
              activeTab === "available"
                ? "border-amber-600 text-amber-700"
                : "border-transparent text-slate-500 hover:text-slate-700"
            }`}
          >
            Disponíveis ({availableOrders.length})
          </button>
          <button
            type="button"
            onClick={() => setActiveTab("mine")}
            className={`border-b-2 px-4 py-2.5 text-sm font-semibold transition ${
              activeTab === "mine"
                ? "border-amber-600 text-amber-700"
                : "border-transparent text-slate-500 hover:text-slate-700"
            }`}
          >
            Minhas Entregas ({activeCount} / {MAX_CONCURRENT_DELIVERIES})
          </button>
        </div>

        {loading && orders.length === 0 ? (
          <div className="rounded-2xl border border-slate-200 bg-white py-20 text-center text-slate-500 shadow-sm">
            Carregando pedidos de entrega...
          </div>
        ) : activeTab === "available" ? (
          availableOrders.length === 0 ? (
            <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-12 text-center text-sm text-slate-500">
              Nenhuma entrega disponível no momento.
            </div>
          ) : (
            <div className="grid gap-4 md:grid-cols-2">
              {availableOrders.map((order) => (
                <DriverOrderCard
                  key={order.id}
                  order={order}
                  mode="available"
                  submitting={submittingId === order.id}
                  onAssign={(id) => void handleAssignDelivery(id)}
                />
              ))}
            </div>
          )
        ) : myDeliveries.length === 0 ? (
          <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-12 text-center text-sm text-slate-500">
            Você não possui entregas em rota no momento.
          </div>
        ) : (
          <div className="grid gap-4 md:grid-cols-2">
            {myDeliveries.map((order) => (
              <DriverOrderCard
                key={order.id}
                order={order}
                mode="assigned"
                submitting={submittingId === order.id}
                onFailDelivery={(id, reason) => void handleFailDelivery(id, reason)}
              />
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
