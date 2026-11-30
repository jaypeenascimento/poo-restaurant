import { useState } from "react";
import { Link } from "react-router-dom";
import { RoleLoginBox, type RoleLoginQuickUser } from "../../components/RoleLoginBox";
import {
  clearAuth,
  getAuth,
  type AuthSession,
  type UserRole,
} from "../../services/api";
import { CouponsAdminTab } from "./CouponsAdminTab";
import { MenuAdminTab } from "./MenuAdminTab";
import { ReportTab } from "./ReportTab";
import { TablesAdminTab } from "./TablesAdminTab";

const ALLOWED_ROLES: UserRole[] = ["MANAGER"];

const QUICK_USERS: RoleLoginQuickUser[] = [
  {
    label: "Ana Gerente (MANAGER)",
    email: "manager@restaurant.com",
    password: "123456",
    role: "MANAGER",
  },
];

type AdminTab = "menu" | "coupons" | "tables" | "report";

const TABS: { id: AdminTab; label: string }[] = [
  { id: "menu", label: "Cardápio" },
  { id: "coupons", label: "Cupons" },
  { id: "tables", label: "Mesas" },
  { id: "report", label: "Relatório" },
];

function allowedSession(): AuthSession | null {
  const session = getAuth();
  return session && ALLOWED_ROLES.includes(session.role) ? session : null;
}

export function AdminDashboard() {
  const [session, setSession] = useState<AuthSession | null>(() => allowedSession());
  const [tab, setTab] = useState<AdminTab>("menu");
  const [notice, setNotice] = useState<string | null>(null);

  function logout() {
    clearAuth();
    setSession(null);
  }

  if (!session) {
    return (
      <RoleLoginBox
        title="Painel Gerencial"
        subtitle="Acesso restrito ao Gerente. Cada aba do navegador mantém sua própria sessão."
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
              /admin • MANAGER
            </span>
            <h1 className="mt-2 text-2xl font-extrabold text-slate-900">Painel Gerencial</h1>
            <p className="mt-1 text-sm text-slate-500">
              Gerente: <strong>{session.name ?? session.role}</strong>{" "}
              (<code className="font-mono text-xs">{session.role}</code>)
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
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
            className="flex items-center justify-between gap-3 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-800"
          >
            <span>{notice}</span>
            <button
              type="button"
              onClick={() => setNotice(null)}
              className="text-xs font-bold text-emerald-700 hover:underline"
            >
              fechar
            </button>
          </div>
        )}

        <nav className="flex flex-wrap gap-2">
          {TABS.map((entry) => (
            <button
              key={entry.id}
              type="button"
              onClick={() => {
                setTab(entry.id);
                setNotice(null);
              }}
              className={`rounded-xl px-4 py-2 text-sm font-bold transition ${
                tab === entry.id
                  ? "bg-slate-900 text-white"
                  : "bg-white text-slate-600 ring-1 ring-slate-200 hover:bg-slate-100"
              }`}
            >
              {entry.label}
            </button>
          ))}
        </nav>

        {tab === "menu" && <MenuAdminTab onNotify={setNotice} />}
        {tab === "coupons" && <CouponsAdminTab onNotify={setNotice} />}
        {tab === "tables" && <TablesAdminTab onNotify={setNotice} />}
        {tab === "report" && <ReportTab />}
      </div>
    </div>
  );
}
