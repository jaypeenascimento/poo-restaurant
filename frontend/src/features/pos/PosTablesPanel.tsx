import { useState } from "react";
import { api, ApiError } from "../../services/api";
import type { TableResponse } from "../checkout/types";

interface PosTablesPanelProps {
  tables: TableResponse[];
  onChanged: () => Promise<void>;
  onNotify: (message: string | null) => void;
}

export function PosTablesPanel({ tables, onChanged, onNotify }: PosTablesPanelProps) {
  const [busyId, setBusyId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function release(table: TableResponse) {
    setBusyId(table.id);
    setError(null);
    try {
      await api.post<TableResponse>(`/tables/${table.id}/release`);
      await onChanged();
      onNotify(`Mesa ${table.number} liberada.`);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível liberar a mesa.");
    } finally {
      setBusyId(null);
    }
  }

  return (
    <aside className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
      <div className="flex items-center justify-between">
        <h2 className="text-lg font-bold text-slate-900">Mesas</h2>
        <span className="text-xs font-semibold text-slate-500">
          {tables.filter((table) => table.status === "OCCUPIED").length} ocupada(s)
        </span>
      </div>

      {error && (
        <div
          role="alert"
          className="mt-3 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-700"
        >
          {error}
        </div>
      )}

      <ul className="mt-3 space-y-2">
        {tables.map((table) => (
          <li
            key={table.id}
            className="flex items-center justify-between rounded-xl bg-slate-50 px-3 py-2"
          >
            <div>
              <p className="text-sm font-bold text-slate-900">Mesa {table.number}</p>
              <p className="text-[11px] text-slate-500">
                {table.capacity} lugares •{" "}
                <span
                  className={
                    table.status === "FREE" ? "text-emerald-600" : "text-amber-600"
                  }
                >
                  {table.status === "FREE" ? "Livre" : "Ocupada"}
                </span>
              </p>
            </div>
            {table.status === "OCCUPIED" && (
              <button
                type="button"
                disabled={busyId === table.id}
                onClick={() => void release(table)}
                className="rounded-lg border border-amber-300 bg-amber-50 px-2.5 py-1.5 text-[11px] font-bold text-amber-800 hover:bg-amber-100 disabled:opacity-60"
              >
                {busyId === table.id ? "Liberando..." : "Liberar Mesa"}
              </button>
            )}
          </li>
        ))}
      </ul>
    </aside>
  );
}
