import { useCallback, useEffect, useState, type FormEvent } from "react";
import { api, ApiError } from "../../services/api";
import { formatCurrency, type CouponResponse } from "../checkout/types";

interface CouponsAdminTabProps {
  onNotify: (message: string | null) => void;
}

function defaultValidUntil(): string {
  const date = new Date(Date.now() + 90 * 24 * 60 * 60 * 1000);
  const offset = date.getTimezoneOffset();
  const local = new Date(date.getTime() - offset * 60 * 1000);
  return local.toISOString().slice(0, 16);
}

export function CouponsAdminTab({ onNotify }: CouponsAdminTabProps) {
  const [coupons, setCoupons] = useState<CouponResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [code, setCode] = useState("");
  const [discountPercentage, setDiscountPercentage] = useState("10");
  const [minOrderValue, setMinOrderValue] = useState("20");
  const [validUntil, setValidUntil] = useState(defaultValidUntil);
  const [maxUses, setMaxUses] = useState("100");

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const data = await api.get<CouponResponse[]>("/coupons");
      setCoupons(data ?? []);
      setError(null);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível carregar os cupons.");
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
      await api.post<CouponResponse>("/coupons", {
        code: code.trim().toUpperCase(),
        discountPercentage: Number(discountPercentage),
        minOrderValue: Number(minOrderValue),
        validUntil,
        maxUses: Number(maxUses),
      });
      onNotify(`Cupom ${code.trim().toUpperCase()} criado.`);
      setCode("");
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível criar o cupom.");
    } finally {
      setBusy(false);
    }
  }

  async function deactivate(coupon: CouponResponse) {
    setBusy(true);
    setError(null);
    try {
      await api.patch<CouponResponse>(`/coupons/${coupon.id}/deactivate`);
      onNotify(`Cupom ${coupon.code} desativado.`);
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível desativar o cupom.");
    } finally {
      setBusy(false);
    }
  }

  async function remove(coupon: CouponResponse) {
    setBusy(true);
    setError(null);
    try {
      await api.delete(`/coupons/${coupon.id}`);
      onNotify(`Cupom ${coupon.code} removido.`);
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "Não foi possível remover o cupom.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="grid gap-6 xl:grid-cols-[minmax(0,1fr)_360px]">
      <section className="space-y-3">
        <div className="flex items-center justify-between">
          <h2 className="text-lg font-bold text-slate-900">Cupons ({coupons.length})</h2>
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
            Carregando cupons...
          </div>
        ) : (
          <div className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left text-xs uppercase tracking-wider text-slate-500">
                <tr>
                  <th className="px-4 py-3">Código</th>
                  <th className="px-4 py-3">Desconto</th>
                  <th className="px-4 py-3">Mínimo</th>
                  <th className="px-4 py-3">Usos</th>
                  <th className="px-4 py-3">Validade</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Ações</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {coupons.map((coupon) => (
                  <tr key={coupon.id}>
                    <td className="px-4 py-3 font-mono font-bold text-slate-900">
                      {coupon.code}
                    </td>
                    <td className="px-4 py-3 text-slate-600">{coupon.discountPercentage}%</td>
                    <td className="px-4 py-3 text-slate-600">
                      {formatCurrency(coupon.minOrderValue)}
                    </td>
                    <td className="px-4 py-3 text-slate-600">
                      {coupon.currentUses}/{coupon.maxUses}
                    </td>
                    <td className="px-4 py-3 text-xs text-slate-600">
                      {new Date(coupon.validUntil).toLocaleDateString("pt-BR")}
                    </td>
                    <td className="px-4 py-3">
                      <span
                        className={`rounded-full px-2 py-0.5 text-xs font-bold ${
                          coupon.active
                            ? "bg-emerald-100 text-emerald-700"
                            : "bg-slate-200 text-slate-600"
                        }`}
                      >
                        {coupon.active ? "Ativo" : "Inativo"}
                      </span>
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex justify-end gap-1">
                        {coupon.active && (
                          <button
                            type="button"
                            disabled={busy}
                            onClick={() => void deactivate(coupon)}
                            className="rounded border border-amber-300 bg-amber-50 px-2 py-1 text-[11px] font-semibold text-amber-800 hover:bg-amber-100 disabled:opacity-50"
                          >
                            Desativar
                          </button>
                        )}
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => void remove(coupon)}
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
        <h2 className="text-lg font-bold text-slate-900">Novo cupom</h2>
        <div className="mt-4 space-y-3">
          <div>
            <label htmlFor="admin-coupon-code" className="block text-xs font-semibold text-slate-600">
              Código
            </label>
            <input
              id="admin-coupon-code"
              required
              value={code}
              onChange={(event) => setCode(event.target.value.toUpperCase())}
              placeholder="OUTONO15"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm uppercase focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
            />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label
                htmlFor="admin-coupon-percentage"
                className="block text-xs font-semibold text-slate-600"
              >
                Desconto (%)
              </label>
              <input
                id="admin-coupon-percentage"
                type="number"
                min="0.01"
                max="100"
                step="0.01"
                required
                value={discountPercentage}
                onChange={(event) => setDiscountPercentage(event.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
              />
            </div>
            <div>
              <label
                htmlFor="admin-coupon-min"
                className="block text-xs font-semibold text-slate-600"
              >
                Mínimo (R$)
              </label>
              <input
                id="admin-coupon-min"
                type="number"
                min="0"
                step="0.01"
                required
                value={minOrderValue}
                onChange={(event) => setMinOrderValue(event.target.value)}
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
              />
            </div>
          </div>
          <div>
            <label
              htmlFor="admin-coupon-valid"
              className="block text-xs font-semibold text-slate-600"
            >
              Válido até
            </label>
            <input
              id="admin-coupon-valid"
              type="datetime-local"
              required
              value={validUntil}
              onChange={(event) => setValidUntil(event.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
            />
          </div>
          <div>
            <label
              htmlFor="admin-coupon-max"
              className="block text-xs font-semibold text-slate-600"
            >
              Usos máximos
            </label>
            <input
              id="admin-coupon-max"
              type="number"
              min="1"
              required
              value={maxUses}
              onChange={(event) => setMaxUses(event.target.value)}
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
            />
          </div>
        </div>
        <button
          type="submit"
          disabled={busy}
          className="mt-4 w-full rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-bold text-white hover:bg-slate-800 disabled:opacity-60"
        >
          {busy ? "Salvando..." : "Criar cupom"}
        </button>
      </form>
    </div>
  );
}
