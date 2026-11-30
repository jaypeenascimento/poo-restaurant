import { useCallback, useEffect, useState, type FormEvent } from "react";
import { api, ApiError } from "../../services/api";
import {
  formatCurrency,
  MENU_CATEGORY_LABELS,
  type MenuCategory,
  type MenuItemResponse,
} from "../checkout/types";

interface MenuAdminTabProps {
  onNotify: (message: string | null) => void;
}

interface MenuFormState {
  name: string;
  description: string;
  price: string;
  category: MenuCategory;
  available: boolean;
}

const EMPTY_FORM: MenuFormState = {
  name: "",
  description: "",
  price: "",
  category: "BURGER",
  available: true,
};

const CATEGORIES = Object.keys(MENU_CATEGORY_LABELS) as MenuCategory[];

export function MenuAdminTab({ onNotify }: MenuAdminTabProps) {
  const [items, setItems] = useState<MenuItemResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [form, setForm] = useState<MenuFormState>(EMPTY_FORM);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const data = await api.get<MenuItemResponse[]>("/menu");
      setItems(data ?? []);
      setError(null);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível carregar o cardápio.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  function startCreate() {
    setEditingId(null);
    setForm(EMPTY_FORM);
    setError(null);
  }

  function startEdit(item: MenuItemResponse) {
    setEditingId(item.id);
    setForm({
      name: item.name,
      description: item.description ?? "",
      price: String(item.price),
      category: item.category,
      available: item.available,
    });
    setError(null);
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError(null);

    const payload = {
      name: form.name.trim(),
      description: form.description.trim(),
      price: Number(form.price),
      category: form.category,
      available: form.available,
    };

    try {
      if (editingId) {
        await api.put<MenuItemResponse>(`/menu/${editingId}`, payload);
        onNotify(`Item "${payload.name}" atualizado.`);
      } else {
        await api.post<MenuItemResponse>("/menu", payload);
        onNotify(`Item "${payload.name}" criado.`);
      }
      setForm(EMPTY_FORM);
      setEditingId(null);
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível salvar o item.");
    } finally {
      setBusy(false);
    }
  }

  async function toggleAvailability(item: MenuItemResponse) {
    setBusy(true);
    setError(null);
    try {
      const updated = await api.patch<MenuItemResponse>(`/menu/${item.id}/availability`, {
        available: !item.available,
      });
      onNotify(`Disponibilidade de "${item.name}" alterada para ${updated.available ? "disponível" : "indisponível"}.`);
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível alterar a disponibilidade.");
    } finally {
      setBusy(false);
    }
  }

  async function remove(item: MenuItemResponse) {
    setBusy(true);
    setError(null);
    try {
      await api.delete(`/menu/${item.id}`);
      onNotify(`Item "${item.name}" removido.`);
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível remover o item.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="grid gap-6 xl:grid-cols-[minmax(0,1fr)_360px]">
      <section className="space-y-3">
        <div className="flex items-center justify-between">
          <h2 className="text-lg font-bold text-slate-900">Cardápio ({items.length})</h2>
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
            Carregando cardápio...
          </div>
        ) : (
          <div className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-4 py-3">Item</th>
                  <th className="px-4 py-3">Categoria</th>
                  <th className="px-4 py-3">Preço</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Ações</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {items.map((item) => (
                  <tr key={item.id}>
                    <td className="px-4 py-3">
                      <p className="font-semibold text-slate-900">{item.name}</p>
                      <p className="max-w-xs truncate text-xs text-slate-500">
                        {item.description}
                      </p>
                    </td>
                    <td className="px-4 py-3 text-slate-600">
                      {MENU_CATEGORY_LABELS[item.category]}
                    </td>
                    <td className="px-4 py-3 font-semibold text-slate-900">
                      {formatCurrency(item.price)}
                    </td>
                    <td className="px-4 py-3">
                      <span
                        className={`rounded-full px-2 py-0.5 text-xs font-bold ${
                          item.available
                            ? "bg-emerald-100 text-emerald-700"
                            : "bg-slate-200 text-slate-600"
                        }`}
                      >
                        {item.available ? "Disponível" : "Indisponível"}
                      </span>
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex flex-wrap justify-end gap-1">
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => startEdit(item)}
                          className="rounded border border-slate-300 px-2 py-1 text-[11px] font-semibold text-slate-700 hover:bg-slate-100 disabled:opacity-50"
                        >
                          Editar
                        </button>
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => void toggleAvailability(item)}
                          className="rounded border border-amber-300 bg-amber-50 px-2 py-1 text-[11px] font-semibold text-amber-800 hover:bg-amber-100 disabled:opacity-50"
                        >
                          {item.available ? "Desativar" : "Ativar"}
                        </button>
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => void remove(item)}
                          className="rounded border border-red-200 bg-red-50 px-2 py-1 text-[11px] font-semibold text-red-700 hover:bg-red-100 disabled:opacity-50"
                        >
                          Remover
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <form
        onSubmit={submit}
        className="h-fit rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"
      >
        <div className="flex items-center justify-between">
          <h2 className="text-lg font-bold text-slate-900">
            {editingId ? "Editar item" : "Novo item"}
          </h2>
          {editingId && (
            <button
              type="button"
              onClick={startCreate}
              className="text-xs font-semibold text-slate-500 hover:underline"
            >
              Cancelar edição
            </button>
          )}
        </div>

        <div className="mt-4 space-y-3">
          <div>
            <label htmlFor="admin-menu-name" className="block text-xs font-semibold text-slate-600">
              Nome
            </label>
            <input
              id="admin-menu-name"
              required
              value={form.name}
              onChange={(event) => setForm({ ...form, name: event.target.value })}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
            />
          </div>
          <div>
            <label
              htmlFor="admin-menu-description"
              className="block text-xs font-semibold text-slate-600"
            >
              Descrição
            </label>
            <textarea
              id="admin-menu-description"
              rows={2}
              value={form.description}
              onChange={(event) => setForm({ ...form, description: event.target.value })}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
            />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label
                htmlFor="admin-menu-price"
                className="block text-xs font-semibold text-slate-600"
              >
                Preço (R$)
              </label>
              <input
                id="admin-menu-price"
                type="number"
                min="0.01"
                step="0.01"
                required
                value={form.price}
                onChange={(event) => setForm({ ...form, price: event.target.value })}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
              />
            </div>
            <div>
              <label
                htmlFor="admin-menu-category"
                className="block text-xs font-semibold text-slate-600"
              >
                Categoria
              </label>
              <select
                id="admin-menu-category"
                value={form.category}
                onChange={(event) =>
                  setForm({ ...form, category: event.target.value as MenuCategory })
                }
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
              >
                {CATEGORIES.map((category) => (
                  <option key={category} value={category}>
                    {MENU_CATEGORY_LABELS[category]}
                  </option>
                ))}
              </select>
            </div>
          </div>
          {!editingId && (
            <label className="flex items-center gap-2 text-sm text-slate-700">
              <input
                type="checkbox"
                checked={form.available}
                onChange={(event) => setForm({ ...form, available: event.target.checked })}
                className="accent-amber-600"
              />
              Disponível para venda
            </label>
          )}
        </div>

        <button
          type="submit"
          disabled={busy}
          className="mt-4 w-full rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-bold text-white hover:bg-slate-800 disabled:opacity-60"
        >
          {busy ? "Salvando..." : editingId ? "Salvar alterações" : "Criar item"}
        </button>
        <p className="mt-2 text-center text-[11px] text-slate-400">
          Validação de preço e nome ocorre no domínio; erros retornam 400.
        </p>
      </form>
    </div>
  );
}
