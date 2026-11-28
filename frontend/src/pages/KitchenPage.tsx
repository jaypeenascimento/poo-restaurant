import { RoutePlaceholder } from "../components/RoutePlaceholder";

export function KitchenPage() {
  return (
    <RoutePlaceholder
      routePath="/kitchen"
      title="Fila da Cozinha"
      audience="EMPLOYEE / MANAGER"
      description="Casca inicial da visão limpa da cozinha (polling a cada 5000ms) para iniciar o preparo e marcar pedidos como prontos."
      plannedEndpoints={[
        "GET /orders?status=ACCEPTED,PREPARING",
        "POST /orders/{id}/start-preparing",
        "POST /orders/{id}/mark-ready",
      ]}
    />
  );
}
