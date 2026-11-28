import { RoutePlaceholder } from "../components/RoutePlaceholder";

export function DriverPage() {
  return (
    <RoutePlaceholder
      routePath="/driver"
      title="Painel do Entregador"
      audience="DELIVERY_DRIVER"
      description="Casca inicial do módulo de entregadores com abas de entregas disponíveis e entregas ativas do motorista."
      plannedEndpoints={[
        "GET /orders",
        "POST /orders/{id}/assign-delivery",
        "POST /orders/{id}/fail-delivery",
      ]}
    />
  );
}
