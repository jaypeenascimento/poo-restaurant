import { RoutePlaceholder } from "../components/RoutePlaceholder";

export function AdminPage() {
  return (
    <RoutePlaceholder
      routePath="/admin"
      title="Painel Gerencial"
      audience="MANAGER"
      description="Casca inicial do painel administrativo (CRUD de cardápio, cupons, mesas e relatório gerencial consolidado)."
      plannedEndpoints={[
        "GET /menu",
        "POST /menu",
        "PUT /menu/{id}",
        "PATCH /menu/{id}/availability",
        "DELETE /menu/{id}",
        "GET /coupons",
        "POST /coupons",
        "PATCH /coupons/{id}/deactivate",
        "DELETE /coupons/{id}",
        "GET /tables",
        "POST /tables",
        "DELETE /tables/{id}",
        "GET /reports/summary",
      ]}
    />
  );
}
