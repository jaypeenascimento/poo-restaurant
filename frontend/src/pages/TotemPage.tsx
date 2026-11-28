import { RoutePlaceholder } from "../components/RoutePlaceholder";

export function TotemPage() {
  return (
    <RoutePlaceholder
      routePath="/totem"
      title="Totem de Autoatendimento"
      audience="Público (sem login)"
      description="Casca inicial do modo quiosque para autoatendimento anônimo (seleção PICKUP ou TABLE, pagamento digital e exibição de senha de retirada)."
      plannedEndpoints={[
        "GET /menu?available=true",
        "POST /orders",
        "POST /orders/{id}/confirm-payment",
      ]}
    />
  );
}
