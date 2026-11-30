import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { RoleLoginBox, type RoleLoginQuickUser } from "../../components/RoleLoginBox";
import {
  api,
  ApiError,
  clearAuth,
  getAuth,
  type AuthSession,
  type UserRole,
} from "../../services/api";
import type { OrderResponse } from "../ops/types";
import type { MenuItemResponse, TableResponse } from "../checkout/types";
import { PosOrderComposer } from "./PosOrderComposer";
import { PosOrdersPanel } from "./PosOrdersPanel";
import { PosTablesPanel } from "./PosTablesPanel";

const ALLOWED_ROLES: UserRole[] = ["EMPLOYEE", "MANAGER"];

const QUICK_USERS: RoleLoginQuickUser[] = [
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

function allowedSession(): AuthSession | null {
  const session = getAuth();
  return session && ALLOWED_ROLES.includes(session.role) ? session : null;
}

export function PosConsole() {
  const [session, setSession] = useState<AuthSession | null>(() => allowedSession());
  const [menu, setMenu] = useState<MenuItemResponse[]>([]);
  const [tables, setTables] = useState<TableResponse[]>([]);
  const [orders, setOrders] = useState<OrderResponse[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    if (!allowedSession()) {
      return;
    }
    setLoading(true);
    try {
      const [menuData, tableData, orderData] = await Promise.all([
        api.get<MenuItemResponse[]>("/menu"),
        api.get<TableResponse[]>("/tables"),
        api.get<OrderResponse[]>("/orders"),
      ]);
      setMenu(menuData ?? []);
      setTables(tableData ?? []);
      setOrders(orderData ?? []);
      setError(null);
    } catch (err) {
      if (err instanceof ApiError && (err.status === 401 || err.status === 403)) {
        clearAuth();
        setSession(null);
        return;
      }
      setError(err instanceof ApiError ? err.message : "Não foi possível atualizar o PDV.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (!session) {
      return;
    }
    void loadData();
  }, [session, loadData]);

  function logout() {
    clearAuth();
    setSession(null);
    setMenu([]);
    setTables([]);
    setOrders([]);
  }

  if (!session) {
    return (
      <RoleLoginBox
        title="PDV — Caixa e Garçom"
        subtitle="Acesso restrito a Atendente ou Gerente. Esta aba mantém sua própria sessão."
        allowedRoles={ALLOWED_ROLES}
        quickFillUsers={QUICK_USERS}
        onAuthenticated={(newSession) => setSession(newSession)}
      />
    );
  }

  return (
    <div className="min-h-screen bg-slate-50 px-4 py-6 sm:px-6">
      <div className="mx-auto max-w-7xl space-y-6">
        <header className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
          <div>
            <span className="inline-block rounded-full bg-amber-100 px-3 py-1 text-xs font-semibold text-amber-800">
              /pos • EMPLOYEE / MANAGER
            </span>
            <h1 className="mt-2 text-2xl font-extrabold text-slate-900">PDV — Caixa e Garçom</h1>
            <p className="mt-1 text-sm text-slate-500">
              Operador: <strong>{session.name ?? session.role}</strong>{" "}
              (<code className="font-mono text-xs">{session.role}</code>)
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => void loadData()}
              className="rounded-lg border border-slate-300 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
            >
              Atualizar
            </button>
            <Link
              to="/"
              className="rounded-lg border border-slate-300 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
            >
              ← Hub
            </Link>
            <button
              type="button"
              onClick={logout}
              className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs font-semibold text-red-700 hover:bg-red-100"
            >
              Sair
            </button>
          </div>
        </header>

        {notice && (
          <div
            role="status"
            className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-800"
          >
            {notice}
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

        <div className="grid gap-6 xl:grid-cols-[minmax(0,1fr)_320px]">
          <div className="space-y-6">
            <PosOrderComposer
              menu={menu}
              tables={tables}
              onCreated={(order) => {
                setNotice(`Pedido ${order.orderCode} criado no PDV.`);
                void loadData();
              }}
            />
            <PosOrdersPanel
              orders={orders}
              loading={loading}
              onChanged={loadData}
              onNotify={setNotice}
            />
          </div>
          <PosTablesPanel tables={tables} onChanged={loadData} onNotify={setNotice} />
        </div>
      </div>
    </div>
  );
}
