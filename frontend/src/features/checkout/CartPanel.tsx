import { cartSubtotal, formatCurrency, type CartLine } from "./types";

interface CartPanelProps {
  lines: CartLine[];
  onIncrement: (menuItemId: string) => void;
  onDecrement: (menuItemId: string) => void;
  onClear: () => void;
}

export function CartPanel({ lines, onIncrement, onDecrement, onClear }: CartPanelProps) {
  const subtotal = cartSubtotal(lines);

  return (
    <aside className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
      <div className="flex items-center justify-between">
        <h2 className="text-lg font-bold text-slate-900">Carrinho</h2>
        {lines.length > 0 && (
          <button
            type="button"
            onClick={onClear}
            className="text-xs font-semibold text-red-600 hover:underline"
          >
            Limpar
          </button>
        )}
      </div>

      {lines.length === 0 ? (
        <p className="mt-6 rounded-xl border border-dashed border-slate-300 p-6 text-center text-sm text-slate-500">
          Seu carrinho está vazio. Escolha itens no cardápio ao lado.
        </p>
      ) : (
        <ul className="mt-4 space-y-3">
          {lines.map((line) => (
            <li key={line.menuItem.id} className="rounded-xl bg-slate-50 p-3">
              <div className="flex items-start justify-between gap-3">
                <div>
                  <p className="text-sm font-semibold text-slate-900">{line.menuItem.name}</p>
                  <p className="text-xs text-slate-500">
                    {line.quantity} × {formatCurrency(line.menuItem.price)}
                  </p>
                </div>
                <span className="text-sm font-bold text-slate-900">
                  {formatCurrency(line.quantity * line.menuItem.price)}
                </span>
              </div>
              <div className="mt-2 flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => onDecrement(line.menuItem.id)}
                  aria-label={`Diminuir ${line.menuItem.name}`}
                  className="h-7 w-7 rounded border border-slate-300 text-sm font-bold text-slate-600 hover:bg-white"
                >
                  −
                </button>
                <span className="w-6 text-center text-sm font-semibold">{line.quantity}</span>
                <button
                  type="button"
                  onClick={() => onIncrement(line.menuItem.id)}
                  aria-label={`Aumentar ${line.menuItem.name}`}
                  className="h-7 w-7 rounded border border-slate-300 text-sm font-bold text-slate-600 hover:bg-white"
                >
                  +
                </button>
              </div>
            </li>
          ))}
        </ul>
      )}

      <div className="mt-5 flex items-center justify-between border-t border-slate-200 pt-4">
        <span className="text-sm font-medium text-slate-600">Subtotal</span>
        <span className="text-lg font-extrabold text-slate-900">{formatCurrency(subtotal)}</span>
      </div>
    </aside>
  );
}
