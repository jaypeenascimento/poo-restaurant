import { RoutePlaceholder } from "../components/RoutePlaceholder";

export function DisplayPage() {
  return (
    <RoutePlaceholder
      routePath="/display"
      title="Telão de Chamada"
      audience="Público (Telão)"
      description="Casca inicial do telão de salão com duas colunas (Em Preparo e Prontos para Retirada) atualizadas via polling a cada 5000ms."
      plannedEndpoints={["GET /orders/display"]}
    />
  );
}
