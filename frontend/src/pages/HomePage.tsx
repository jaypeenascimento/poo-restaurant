import { Link } from "react-router-dom";
import { API_BASE_URL } from "../services/api";

interface ChannelCard {
  path: string;
  title: string;
  audience: string;
  summary: string;
}

const CHANNELS: ChannelCard[] = [
  {
    path: "/app",
    title: "Aplicativo do Cliente",
    audience: "CUSTOMER",
    summary: "Login/cadastro, cardápio, delivery/mesa, cupons, pontos de fidelidade e avaliações.",
  },
  {
    path: "/totem",
    title: "Totem de Autoatendimento",
    audience: "Público (Quiosque)",
    summary: "Autoatendimento sem login para retirada no balcão ou consumo na mesa.",
  },
  {
    path: "/display",
    title: "Telão de Chamada",
    audience: "Público (Salão)",
    summary: "Painel em tempo real (polling 5s) com pedidos em preparo e prontos para retirada.",
  },
  {
    path: "/kitchen",
    title: "Fila da Cozinha",
    audience: "EMPLOYEE / MANAGER",
    summary: "Monitoramento limpo da fila (polling 5s) para iniciar preparo e marcar pedidos prontos.",
  },
  {
    path: "/pos",
    title: "PDV — Caixa e Garçom",
    audience: "EMPLOYEE / MANAGER",
    summary: "Abertura de pedidos presenciais, aceite sem pagamento prévio, caixa e liberação de mesas.",
  },
  {
    path: "/driver",
    title: "Painel do Entregador",
    audience: "DELIVERY_DRIVER",
    summary: "Entregas disponíveis por zona, controle de limite simultâneo e registro de falha.",
  },
  {
    path: "/admin",
    title: "Painel Gerencial",
    audience: "MANAGER",
    summary: "CRUD completo de cardápio, cupons, mesas e relatório consolidado de faturamento.",
  },
];

export function HomePage() {
  return (
    <div className="min-h-screen bg-slate-50 px-6 py-12">
      <div className="mx-auto max-w-5xl">
        <header className="mb-10">
          <span className="inline-block rounded-full bg-amber-100 px-3 py-1 text-xs font-semibold uppercase tracking-wide text-amber-800">
            Restaurante Multicanal — POO
          </span>
          <h1 className="mt-3 text-3xl font-extrabold tracking-tight text-slate-900 sm:text-4xl">
            Central de Navegação das Interfaces
          </h1>
          <p className="mt-2 text-slate-600">
            Selecione qualquer uma das 7 visões do sistema abaixo para abrir em abas separadas durante o desenvolvimento ou apresentação.
          </p>
          <p className="mt-2 text-xs text-slate-400">
            Back-end alvo: <code className="font-mono text-slate-600">{API_BASE_URL}</code>
          </p>
        </header>

        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {CHANNELS.map((channel) => (
            <Link
              key={channel.path}
              to={channel.path}
              className="group flex flex-col justify-between rounded-2xl border border-slate-200 bg-white p-6 shadow-sm transition hover:border-amber-400 hover:shadow-md"
            >
              <div>
                <div className="flex items-center justify-between gap-2">
                  <span className="rounded bg-slate-100 px-2.5 py-0.5 font-mono text-xs font-semibold text-slate-700 group-hover:bg-amber-100 group-hover:text-amber-900">
                    {channel.path}
                  </span>
                  <span className="text-xs font-medium text-slate-400">{channel.audience}</span>
                </div>
                <h2 className="mt-4 text-lg font-bold text-slate-900 group-hover:text-amber-700">
                  {channel.title}
                </h2>
                <p className="mt-2 text-sm leading-relaxed text-slate-600">{channel.summary}</p>
              </div>
              <span className="mt-5 inline-flex items-center text-sm font-semibold text-amber-600 group-hover:translate-x-0.5 transition">
                Acessar visão →
              </span>
            </Link>
          ))}
        </div>
      </div>
    </div>
  );
}
