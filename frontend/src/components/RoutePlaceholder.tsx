import { Link } from "react-router-dom";
import { API_BASE_URL } from "../services/api";

export interface RoutePlaceholderProps {
  routePath: string;
  title: string;
  audience: string;
  description: string;
  plannedEndpoints: string[];
}

export function RoutePlaceholder({
  routePath,
  title,
  audience,
  description,
  plannedEndpoints,
}: RoutePlaceholderProps) {
  return (
    <div className="min-h-screen bg-slate-50 px-6 py-10">
      <div className="mx-auto max-w-3xl rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-4 border-b border-slate-100 pb-6">
          <div>
            <span className="inline-block rounded-full bg-amber-100 px-3 py-1 font-mono text-xs font-semibold text-amber-800">
              {routePath}
            </span>
            <h1 className="mt-2 text-2xl font-bold text-slate-900">{title}</h1>
            <p className="mt-1 text-sm text-slate-500">
              Perfil esperado: <strong className="text-slate-700">{audience}</strong>
            </p>
          </div>
          <Link
            to="/"
            className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700 transition hover:bg-slate-100"
          >
            ← Voltar ao Hub
          </Link>
        </div>

        <div className="mt-6 space-y-4">
          <p className="text-slate-700">{description}</p>

          <div className="rounded-xl bg-slate-50 p-4">
            <h2 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
              Endpoints previstos nesta visão
            </h2>
            <ul className="mt-2 flex flex-wrap gap-2">
              {plannedEndpoints.map((endpoint) => (
                <li
                  key={endpoint}
                  className="rounded bg-white px-2.5 py-1 font-mono text-xs text-slate-700 ring-1 ring-slate-200"
                >
                  {endpoint}
                </li>
              ))}
            </ul>
          </div>

          <p className="text-xs text-slate-400">
            API configurada: <code className="font-mono">{API_BASE_URL}</code>
          </p>
        </div>
      </div>
    </div>
  );
}
