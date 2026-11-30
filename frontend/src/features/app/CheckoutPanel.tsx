import { useState, type FormEvent } from "react";
import { api, ApiError } from "../../services/api";
import type { OrderResponse } from "../ops/types";
import {
  cartSubtotal,
  DIGITAL_PAYMENT_METHODS,
  formatCurrency,
  PAYMENT_METHOD_LABELS,
  type CartLine,
  type CheckoutPaymentMethod,
  type CouponResponse,
  type CreateOrderPayload,
} from "../checkout/types";

type OrderTypeChoice = "DELIVERY" | "TABLE";
type DiscountMode = "NONE" | "COUPON" | "POINTS";

interface CheckoutPanelProps {
  cart: CartLine[];
  loyaltyPoints: number;
  busy: boolean;
  setBusy: (value: boolean) => void;
  onOrderCreated: (order: OrderResponse) => void;
}

const DELIVERY_FEES: Record<"CENTRO" | "ZONA_SUL" | "ZONA_NORTE", number> = {
  CENTRO: 5,
  ZONA_SUL: 10,
  ZONA_NORTE: 20,
};

export function CheckoutPanel({
  cart,
  loyaltyPoints,
  busy,
  setBusy,
  onOrderCreated,
}: CheckoutPanelProps) {
  const [orderType, setOrderType] = useState<OrderTypeChoice>("DELIVERY");
  const [deliveryZone, setDeliveryZone] = useState<"CENTRO" | "ZONA_SUL" | "ZONA_NORTE">(
    "ZONA_SUL"
  );
  const [deliveryAddress, setDeliveryAddress] = useState("");
  const [tableNumber, setTableNumber] = useState("1");
  const [paymentMethod, setPaymentMethod] = useState<CheckoutPaymentMethod>("PIX");
  const [discountMode, setDiscountMode] = useState<DiscountMode>("NONE");
  const [couponCode, setCouponCode] = useState("");
  const [couponPreview, setCouponPreview] = useState<CouponResponse | null>(null);
  const [pointsToRedeem, setPointsToRedeem] = useState(0);
  const [error, setError] = useState<string | null>(null);

  const subtotal = cartSubtotal(cart);
  const deliveryFee = orderType === "DELIVERY" ? DELIVERY_FEES[deliveryZone] : 0;
  const maxPoints = Math.min(loyaltyPoints, Math.floor(subtotal * 0.3));
  const estimatedDiscount =
    discountMode === "COUPON" && couponPreview
      ? Math.round(subtotal * (couponPreview.discountPercentage / 100) * 100) / 100
      : discountMode === "POINTS"
        ? Math.min(pointsToRedeem, maxPoints)
        : 0;
  const estimatedTotal =
    Math.round((subtotal + deliveryFee - estimatedDiscount) * 100) / 100;

  function handleDiscountMode(next: DiscountMode) {
    setDiscountMode(next);
    setError(null);
    if (next === "POINTS") {
      setPointsToRedeem(maxPoints);
      setCouponPreview(null);
    }
    if (next === "NONE") {
      setCouponPreview(null);
      setPointsToRedeem(0);
    }
  }

  async function validateCoupon(): Promise<CouponResponse | null> {
    const code = couponCode.trim().toUpperCase();
    if (!code) {
      setError("Informe o código do cupom.");
      return null;
    }

    try {
      const coupon = await api.get<CouponResponse>(`/coupons/${encodeURIComponent(code)}`);
      if (!coupon.active) {
        setError(`O cupom ${coupon.code} está inativo.`);
        return null;
      }
      if (coupon.currentUses >= coupon.maxUses) {
        setError(`O cupom ${coupon.code} já esgotou as utilizações.`);
        return null;
      }
      if (new Date(coupon.validUntil).getTime() < Date.now()) {
        setError(`O cupom ${coupon.code} está expirado.`);
        return null;
      }
      if (subtotal < coupon.minOrderValue) {
        setError(
          `O cupom ${coupon.code} exige pedido mínimo de ${formatCurrency(coupon.minOrderValue)}.`
        );
        return null;
      }
      setCouponPreview(coupon);
      setError(null);
      return coupon;
    } catch (err) {
      if (err instanceof ApiError) {
        setError(`Cupom inválido: ${err.message}`);
      } else {
        setError("Não foi possível validar o cupom.");
      }
      return null;
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);

    if (cart.length === 0) {
      setError("Adicione pelo menos um item ao carrinho.");
      return;
    }

    if (orderType === "DELIVERY" && deliveryAddress.trim().length < 3) {
      setError("Informe o endereço de entrega.");
      return;
    }

    const parsedTableNumber = Number.parseInt(tableNumber, 10);
    if (orderType === "TABLE" && (!Number.isInteger(parsedTableNumber) || parsedTableNumber <= 0)) {
      setError("Informe um número de mesa válido (1 a 5).");
      return;
    }

    setBusy(true);

    try {
      let couponToApply: CouponResponse | null = null;
      if (discountMode === "COUPON") {
        couponToApply = await validateCoupon();
        if (!couponToApply) {
          return;
        }
      }

      const payload: CreateOrderPayload = {
        orderType,
        channel: "APP",
        paymentMethod,
        items: cart.map((line) => ({
          menuItemId: line.menuItem.id,
          quantity: line.quantity,
          notes: line.notes.trim() || undefined,
        })),
        deliveryZone: orderType === "DELIVERY" ? deliveryZone : null,
        deliveryAddress: orderType === "DELIVERY" ? deliveryAddress.trim() : null,
        tableNumber: orderType === "TABLE" ? parsedTableNumber : null,
        tableId: null,
        totemId: null,
        couponCode: discountMode === "COUPON" ? couponToApply?.code ?? null : null,
        pointsToRedeem:
          discountMode === "POINTS" && Math.min(pointsToRedeem, maxPoints) > 0
            ? Math.min(pointsToRedeem, maxPoints)
            : null,
      };

      const order = await api.post<OrderResponse>("/orders", payload);
      onOrderCreated(order);
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
      } else {
        setError("Não foi possível criar o pedido. Verifique a conexão com o servidor.");
      }
    } finally {
      setBusy(false);
    }
  }

  return (
    <form
      onSubmit={handleSubmit}
      className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"
    >
      <h2 className="text-lg font-bold text-slate-900">Checkout</h2>
      <p className="mt-1 text-xs text-slate-500">Canal APP • pagamento digital obrigatório</p>

      <div className="mt-4 grid grid-cols-2 gap-2 rounded-xl bg-slate-100 p-1">
        <button
          type="button"
          onClick={() => {
            setOrderType("DELIVERY");
            setError(null);
          }}
          className={`rounded-lg px-3 py-2 text-xs font-bold transition ${
            orderType === "DELIVERY" ? "bg-white text-slate-900 shadow-sm" : "text-slate-500"
          }`}
        >
          Delivery
        </button>
        <button
          type="button"
          onClick={() => {
            setOrderType("TABLE");
            setError(null);
          }}
          className={`rounded-lg px-3 py-2 text-xs font-bold transition ${
            orderType === "TABLE" ? "bg-white text-slate-900 shadow-sm" : "text-slate-500"
          }`}
        >
          Na Mesa
        </button>
      </div>

      {orderType === "DELIVERY" ? (
        <div className="mt-4 space-y-3">
          <div>
            <label htmlFor="app-zone" className="block text-xs font-semibold text-slate-600">
              Zona de entrega
            </label>
            <select
              id="app-zone"
              value={deliveryZone}
              onChange={(event) =>
                setDeliveryZone(event.target.value as "CENTRO" | "ZONA_SUL" | "ZONA_NORTE")
              }
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
            >
              <option value="CENTRO">Centro — {formatCurrency(5)}</option>
              <option value="ZONA_SUL">Zona Sul — {formatCurrency(10)}</option>
              <option value="ZONA_NORTE">Zona Norte — {formatCurrency(20)}</option>
            </select>
          </div>
          <div>
            <label htmlFor="app-address" className="block text-xs font-semibold text-slate-600">
              Endereço (texto livre)
            </label>
            <input
              id="app-address"
              type="text"
              value={deliveryAddress}
              onChange={(event) => setDeliveryAddress(event.target.value)}
              placeholder="Rua das Flores, Casa 2"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
            />
          </div>
        </div>
      ) : (
        <div className="mt-4">
          <label htmlFor="app-table" className="block text-xs font-semibold text-slate-600">
            Número da mesa
          </label>
          <input
            id="app-table"
            type="number"
            min={1}
            max={5}
            value={tableNumber}
            onChange={(event) => setTableNumber(event.target.value)}
            className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
          />
          <p className="mt-1 text-xs text-slate-400">Mesas disponíveis no seed: 1 a 5.</p>
        </div>
      )}

      <div className="mt-4">
        <label htmlFor="app-payment" className="block text-xs font-semibold text-slate-600">
          Forma de pagamento
        </label>
        <select
          id="app-payment"
          value={paymentMethod}
          onChange={(event) => setPaymentMethod(event.target.value as CheckoutPaymentMethod)}
          className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
        >
          {DIGITAL_PAYMENT_METHODS.map((method) => (
            <option key={method} value={method}>
              {PAYMENT_METHOD_LABELS[method]}
            </option>
          ))}
        </select>
        <p className="mt-1 text-xs text-slate-400">
          Dinheiro não é aceito nos canais APP e TOTEM (RN01).
        </p>
      </div>

      <div className="mt-4">
        <p className="text-xs font-semibold text-slate-600">Desconto</p>
        <div className="mt-1 grid grid-cols-3 gap-1 rounded-lg bg-slate-100 p-1">
          {(
            [
              ["NONE", "Nenhum"],
              ["COUPON", "Cupom"],
              ["POINTS", "Pontos"],
            ] as const
          ).map(([value, label]) => (
            <button
              key={value}
              type="button"
              onClick={() => handleDiscountMode(value)}
              className={`rounded-md px-2 py-1.5 text-xs font-semibold transition ${
                discountMode === value ? "bg-white text-slate-900 shadow-sm" : "text-slate-500"
              }`}
            >
              {label}
            </button>
          ))}
        </div>
      </div>

      {discountMode === "COUPON" && (
        <div className="mt-3 flex gap-2">
          <input
            type="text"
            value={couponCode}
            onChange={(event) => {
              setCouponCode(event.target.value.toUpperCase());
              setCouponPreview(null);
            }}
            placeholder="BEMVINDO10"
            className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm uppercase focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
          />
          <button
            type="button"
            onClick={() => void validateCoupon()}
            className="shrink-0 rounded-lg border border-slate-300 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
          >
            Validar
          </button>
        </div>
      )}

      {discountMode === "COUPON" && couponPreview && (
        <p className="mt-2 text-xs font-semibold text-emerald-700">
          {couponPreview.code}: {couponPreview.discountPercentage}% de desconto (mín.{" "}
          {formatCurrency(couponPreview.minOrderValue)})
        </p>
      )}

      {discountMode === "POINTS" && (
        <div className="mt-3 rounded-xl bg-slate-50 p-3">
          <p className="text-xs text-slate-600">
            Saldo: <strong>{loyaltyPoints} pontos</strong> • máximo neste pedido:{" "}
            <strong>{maxPoints}</strong> (30% do subtotal)
          </p>
          <input
            type="range"
            min={0}
            max={maxPoints || 1}
            value={Math.min(pointsToRedeem, maxPoints || 1)}
            onChange={(event) => setPointsToRedeem(Number(event.target.value))}
            disabled={maxPoints === 0}
            className="mt-2 w-full accent-amber-600"
          />
          <p className="text-xs font-semibold text-slate-700">
            Resgatar {Math.min(pointsToRedeem, maxPoints)} ponto(s) ={" "}
            {formatCurrency(Math.min(pointsToRedeem, maxPoints))} de desconto
          </p>
        </div>
      )}

      <dl className="mt-4 space-y-1 border-t border-slate-100 pt-3 text-sm">
        <div className="flex justify-between">
          <dt className="text-slate-500">Subtotal</dt>
          <dd className="font-semibold text-slate-900">{formatCurrency(subtotal)}</dd>
        </div>
        <div className="flex justify-between">
          <dt className="text-slate-500">Taxa de entrega</dt>
          <dd className="font-semibold text-slate-900">{formatCurrency(deliveryFee)}</dd>
        </div>
        <div className="flex justify-between text-emerald-700">
          <dt>Desconto estimado</dt>
          <dd className="font-semibold">− {formatCurrency(estimatedDiscount)}</dd>
        </div>
        <div className="flex justify-between border-t border-slate-100 pt-2 text-base">
          <dt className="font-bold text-slate-900">Total estimado</dt>
          <dd className="font-black text-slate-900">{formatCurrency(estimatedTotal)}</dd>
        </div>
      </dl>

      {error && (
        <div
          role="alert"
          className="mt-3 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-700"
        >
          {error}
        </div>
      )}

      <button
        type="submit"
        disabled={busy || cart.length === 0}
        className="mt-4 w-full rounded-xl bg-amber-600 px-4 py-3 text-sm font-bold text-white transition hover:bg-amber-700 disabled:cursor-not-allowed disabled:opacity-60"
      >
        {busy ? "Criando pedido..." : "Finalizar pedido → Confirmar Pagamento"}
      </button>
    </form>
  );
}
