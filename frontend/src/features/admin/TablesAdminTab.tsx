import { useCallback, useEffect, useState, type FormEvent } from "react";
import { api, ApiError } from "../../services/api";
import type { TableResponse } from "../checkout/types";

interface TablesAdminTabProps {
  onNotify: (message: string | null) => void;
}

export function TablesAdminTab({ onNotify }: TablesAdminTabProps) {
  const [tables, setTables] = useState<TableResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [number, setNumber] = useState("");
  const [capacity, setCapacity] = useState("4");

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const data = await api.get<TableResponse[]>("/tables");
      setTables(data ?? []);
      setError(null);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível carregar as mesas.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await api.post<TableResponse>("/tables", {
        number: Number(number),
        capacity: Number(capacity),
      });
      onNotify(`Mesa ${number} criada.`);
      setNumber("");
      setCapacity("4");
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível criar a mesa.");
    } finally {
      setBusy(false);
    }
  }

  async function remove(table: TableResponse) {
    setBusy(true);
    setError(null);
    try {
      await api.delete(`/tables/${table.id}`);
      onNotify(`Mesa ${table.number} removida.`);
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível remover a mesa.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="grid gap-6 xl:grid-cols-[minmax(0,1fr)_320px]">
      <section className="space-y-3">
        <div className="flex items-center justify-between">
          <h2 className="text-lg font-bold text-slate-900">Mesas ({tables.length})</h2>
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

        {loading ? (
          <div className="rounded-2xl border border-slate-200 bg-white py-12 text-center text-sm text-slate-500">
            Carregando mesas...
          </div>
        ) : (
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {tables.map((table) => (
              <article
                key={table.id}
                className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm"
              >
                <div className="flex items-start justify-between">
                  <div>
                    <h3 className="text-lg font-black text-slate-900">Mesa {table.number}</h3>
                    <p className="text-xs text-slate-500">{table.capacity} lugares</p>
                  </div>
                  <span
                    className={`rounded-full px-2 py-0.5 text-xs font-bold ${
                      table.status === "FREE"
                        ? "bg-emerald-100 text-emerald-700"
                        : "bg-amber-100 text-amber-800"
                    }`}
                  >
                    {table.status === "FREE" ? "Livre" : "Ocupada"}
                  </span>
                </div>
                {table.status === "FREE" && (
                  <button
                    type="button"
                    disabled={busy}
                    onClick={() => void remove(table)}
                    className="mt-3 w-full rounded-lg border border-red-200 bg-red-50 px-3 py-1.5 text-xs font-bold text-red-700 hover:bg-red-100 disabled:opacity-50"
                  >
                    Remover mesa
                  </button>
                )}
              </article>
            ))}
          </div>
        )}
      </section>

      <form
        onSubmit={submit}
        className="h-fit rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"
      >
        <h2 className="text-lg font-bold text-slate-900">Nova mesa</h2>
        <div className="mt-4 space-y-3">
          <div>
            <label htmlFor="admin-table-number" className="block text-xs font-semibold text-slate-600">
              Número
            </label>
            <input
              id="admin-table-number"
              type="number"
              min="1"
              required
              value={number}
              onChange={(event) => setNumber(event.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
            />
          </div>
          <div>
            <label
              htmlFor="admin-table-capacity"
              className="block text-xs font-semibold text-slate-600"
            >
              Capacidade
            </label>
            <input
              id="admin-table-capacity"
              type="number"
              min="1"
              required
              value={capacity}
              onChange={(event) => setCapacity(event.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
            />
          </div>
        </div>
        <button
          type="submit"
          disabled={busy}
          className="mt-4 w-full rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-bold text-white hover:bg-slate-800 disabled:opacity-60"
        >
          {busy ? "Salvando..." : "Criar mesa"}
        </button>
        <p className="mt-2 text-center text-[11px] text-slate-400">
          Mesas ocupadas não podem ser removidas (409 TableUnavailableException).
        </p>
      </form>
    </div>
  );
}
