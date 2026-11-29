import { useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import {
  api,
  ApiError,
  clearAuth,
  getAuth,
  setAuth,
  type AuthSession,
  type UserRole,
} from "../../services/api";
import type { AuthLoginResponse } from "./types";

export interface QuickFillUser {
  label: string;
  email: string;
  password: string;
  role: UserRole;
}

interface OpsLoginPanelProps {
  title: string;
  subtitle: string;
  allowedRoles: UserRole[];
  quickFillUsers?: QuickFillUser[];
  onAuthenticated: (session: AuthSession) => void;
}

const ROLE_LABELS: Record<UserRole, string> = {
  CUSTOMER: "Cliente",
  EMPLOYEE: "Atendente",
  DELIVERY_DRIVER: "Entregador",
  MANAGER: "Gerente",
};

export function OpsLoginPanel({
  title,
  subtitle,
  allowedRoles,
  quickFillUsers = [],
  onAuthenticated,
}: OpsLoginPanelProps) {
  const [existingSession, setExistingSession] = useState<AuthSession | null>(() => getAuth());
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const hasIncompatibleSession =
    existingSession !== null && !allowedRoles.includes(existingSession.role);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);
    setLoading(true);

    try {
      const response = await api.post<AuthLoginResponse>(
        "/auth/login",
        { email: email.trim(), password },
        { skipAuth: true }
      );

      if (!allowedRoles.includes(response.role)) {
        setError(
          `O perfil ${ROLE_LABELS[response.role]} (${response.role}) não tem acesso a esta visão. Perfis permitidos: ${allowedRoles.join(", ")}.`
        );
        return;
      }

      const session: AuthSession = {
        token: response.token,
        userId: response.userId,
        role: response.role,
        name: response.name,
        loyaltyPoints: response.loyaltyPoints ?? undefined,
      };
      setAuth(session);
      onAuthenticated(session);
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
      } else {
        setError("Não foi possível autenticar. Verifique a conexão com o servidor.");
      }
    } finally {
      setLoading(false);
    }
  }

  function handleQuickFill(user: QuickFillUser) {
    setEmail(user.email);
    setPassword(user.password);
    setError(null);
  }

  function handleClearIncompatible() {
    clearAuth();
    setExistingSession(null);
    setError(null);
  }

  return (
    <div className="min-h-screen bg-slate-50 px-6 py-12">
      <div className="mx-auto max-w-md rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
        <div className="flex items-start justify-between gap-4 border-b border-slate-100 pb-5">
          <div>
            <span className="inline-block rounded-full bg-amber-100 px-3 py-1 text-xs font-semibold text-amber-800">
              {allowedRoles.join(" / ")}
            </span>
            <h1 className="mt-2 text-2xl font-bold text-slate-900">{title}</h1>
            <p className="mt-1 text-sm text-slate-500">{subtitle}</p>
          </div>
          <Link
            to="/"
            className="shrink-0 rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-medium text-slate-700 transition hover:bg-slate-100"
          >
            ← Hub
          </Link>
        </div>

        {hasIncompatibleSession && existingSession && (
          <div className="mt-5 rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-900">
            <p>
              Esta aba está autenticada como{" "}
              <strong>{existingSession.name ?? existingSession.role}</strong> (
              <code className="font-mono text-xs">{existingSession.role}</code>), que não tem permissão para esta tela.
            </p>
            <button
              type="button"
              onClick={handleClearIncompatible}
              className="mt-2 text-xs font-semibold underline hover:text-amber-700"
            >
              Limpar sessão desta aba
            </button>
          </div>
        )}

        {quickFillUsers.length > 0 && (
          <div className="mt-5">
            <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
              Preenchimento rápido (seed)
            </p>
            <div className="mt-2 flex flex-wrap gap-2">
              {quickFillUsers.map((user) => (
                <button
                  key={user.email}
                  type="button"
                  onClick={() => handleQuickFill(user)}
                  className="rounded-lg border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs font-medium text-slate-700 transition hover:border-amber-400 hover:bg-amber-50"
                >
                  {user.label}
                </button>
              ))}
            </div>
          </div>
        )}

        <form onSubmit={handleSubmit} className="mt-6 space-y-4">
          <div>
            <label htmlFor="ops-email" className="block text-sm font-medium text-slate-700">
              E-mail
            </label>
            <input
              id="ops-email"
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="usuario@restaurant.com"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
            />
          </div>

          <div>
            <label htmlFor="ops-password" className="block text-sm font-medium text-slate-700">
              Senha
            </label>
            <input
              id="ops-password"
              type="password"
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="••••••"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
            />
          </div>

          {error && (
            <div
              role="alert"
              className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-700"
            >
              {error}
            </div>
          )}

          <button
            type="submit"
            disabled={loading}
            className="w-full rounded-lg bg-amber-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-amber-700 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {loading ? "Entrando..." : "Entrar nesta aba"}
          </button>
        </form>
      </div>
    </div>
  );
}
