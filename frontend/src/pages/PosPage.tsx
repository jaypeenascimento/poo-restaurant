import { RoutePlaceholder } from "../components/RoutePlaceholder";

export function PosPage() {
  return (
    <RoutePlaceholder
      routePath="/pos"
      title="PDV — Caixa e Garçom"
      audience="EMPLOYEE / MANAGER"
      description="Casca inicial do frente de caixa e atendimento de salão (criação de pedidos locais com opção em dinheiro, aceite sem pagamento prévio, conclusão e liberação de mesas)."
      plannedEndpoints={[
        "GET /menu",
        "POST /orders",
        "GET /orders",
        "POST /orders/{id}/accept",
        "POST /orders/{id}/confirm-payment",
        "POST /orders/{id}/complete",
        "GET /tables",
        "POST /tables/{id}/release",
      ]}
    />
  );
}
