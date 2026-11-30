import {
  MENU_CATEGORY_LABELS,
  formatCurrency,
  type CartLine,
  type MenuItemResponse,
} from "./types";

interface MenuGridProps {
  items: MenuItemResponse[];
  cart: CartLine[];
  onAdd: (item: MenuItemResponse) => void;
  onRemove: (itemId: string) => void;
  emptyMessage?: string;
}

export function MenuGrid({
  items,
  cart,
  onAdd,
  onRemove,
  emptyMessage = "Nenhum item disponível no cardápio.",
}: MenuGridProps) {
  if (items.length === 0) {
    return (
      <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-10 text-center text-sm text-slate-500">
        {emptyMessage}
      </div>
    );
  }

  return (
    <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
      {items.map((item) => {
        const quantity = cart.find((line) => line.menuItem.id === item.id)?.quantity ?? 0;

        return (
          <article
            key={item.id}
            className="flex flex-col justify-between rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"
          >
            <div>
              <div className="flex items-start justify-between gap-2">
                <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-600">
                  {MENU_CATEGORY_LABELS[item.category]}
                </span>
                <span className="text-sm font-bold text-amber-700">{formatCurrency(item.price)}</span>
              </div>
              <h3 className="mt-3 text-base font-bold text-slate-900">{item.name}</h3>
              {item.description && (
                <p className="mt-1 line-clamp-3 text-sm text-slate-500">{item.description}</p>
              )}
            </div>

            <div className="mt-4 flex items-center justify-between gap-3">
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => onRemove(item.id)}
                  disabled={quantity === 0}
                  aria-label={`Remover uma unidade de ${item.name}`}
                  className="h-8 w-8 rounded-lg border border-slate-300 text-lg font-bold text-slate-600 transition hover:bg-slate-100 disabled:cursor-not-allowed disabled:opacity-40"
                >
                  −
                </button>
                <span className="w-8 text-center text-sm font-bold text-slate-900">{quantity}</span>
                <button
                  type="button"
                  onClick={() => onAdd(item)}
                  aria-label={`Adicionar uma unidade de ${item.name}`}
                  className="h-8 w-8 rounded-lg bg-amber-600 text-lg font-bold text-white transition hover:bg-amber-700"
                >
                  +
                </button>
              </div>
              <button
                type="button"
                onClick={() => onAdd(item)}
                className="rounded-lg border border-amber-200 bg-amber-50 px-3 py-1.5 text-xs font-semibold text-amber-800 transition hover:bg-amber-100"
              >
                Adicionar
              </button>
            </div>
          </article>
        );
      })}
    </div>
  );
}
