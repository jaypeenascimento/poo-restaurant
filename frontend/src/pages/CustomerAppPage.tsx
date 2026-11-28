import { RoutePlaceholder } from "../components/RoutePlaceholder";

export function CustomerAppPage() {
  return (
    <RoutePlaceholder
      routePath="/app"
      title="Aplicativo do Cliente"
      audience="CUSTOMER"
      description="Casca inicial do aplicativo do cliente (login/cadastro, cardápio, checkout Delivery/Mesa com cupom ou pontos, confirmação de pagamento, recebimento de entrega e avaliação)."
      plannedEndpoints={[
        "POST /auth/register",
        "POST /auth/login",
        "GET /users/me",
        "GET /menu?available=true",
        "GET /coupons/{code}",
        "POST /orders",
        "POST /orders/{id}/confirm-payment",
        "POST /orders/{id}/deliver",
        "POST /orders/{id}/cancel",
        "POST /orders/{id}/review",
      ]}
    />
  );
}
