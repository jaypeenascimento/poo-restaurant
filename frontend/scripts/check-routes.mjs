#!/usr/bin/env node
/**
 * Route and UX-contract audit for the single React SPA.
 *
 * It statically verifies the 7 required views from AGENTS.md, that every view
 * is backed by a real page component (not a placeholder), and that the critical
 * front-end guardrails are present in the implementation.
 */
import { existsSync, readFileSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "..");
const failures = [];
const checks = [];

function read(relativePath) {
  return readFileSync(resolve(root, relativePath), "utf8");
}

function check(name, condition, detail = "") {
  checks.push({ name, ok: Boolean(condition), detail });
  if (!condition) {
    failures.push(`${name}${detail ? ` — ${detail}` : ""}`);
  }
}

const app = read("src/App.tsx");
const routes = [...app.matchAll(/<Route\s+path="([^"]+)"/g)].map((match) => match[1]);

const REQUIRED_ROUTES = [
  "/",
  "/app",
  "/totem",
  "/display",
  "/kitchen",
  "/pos",
  "/driver",
  "/admin",
];

for (const route of REQUIRED_ROUTES) {
  check(`Rota ${route} declarada em App.tsx`, routes.includes(route));
}

check(
  "App.tsx contém apenas as 8 rotas esperadas (hub + 7 visões) e o fallback",
  routes.filter((route) => route !== "*").length === REQUIRED_ROUTES.length,
  `encontradas: ${routes.join(", ")}`
);

check(
  "Rota desconhecida redireciona para o hub",
  app.includes('path="*"') && app.includes('to="/"')
);

const pageImports = [...app.matchAll(/import\s+\{\s*(\w+)\s*\}\s+from\s+"\.\/pages\/(\w+)"/g)];
check("App.tsx importa 8 componentes de página", pageImports.length === 8, `encontrados: ${pageImports.length}`);
check(
  "Todas as rotas têm componente de página mapeado",
  REQUIRED_ROUTES.every((route) =>
    route === "/" ? app.includes("<HomePage") : pageImports.some(([, , page]) => app.includes(`<${page}`))
  )
);

for (const [, component, page] of pageImports) {
  const pagePath = `src/pages/${page}.tsx`;
  check(`Página ${pagePath} existe`, existsSync(resolve(root, pagePath)), pagePath);
  if (existsSync(resolve(root, pagePath))) {
    check(
      `${pagePath} exporta ${component}`,
      read(pagePath).includes(`export function ${component}`) || read(pagePath).includes(`export const ${component}`)
    );
  }
}

const checkoutPages = ["CustomerAppPage", "TotemPage", "PosPage", "AdminPage"];
for (const page of checkoutPages) {
  const content = read(`src/pages/${page}.tsx`);
  check(`${page} não usa placeholder`, !content.includes("RoutePlaceholder"));
}

const featureExpectations = [
  {
    name: "/app implementa cardápio, checkout e confirmação de pagamento",
    file: "src/features/app/CustomerApp.tsx",
    needles: ['"/menu?available=true"', '"/orders"', "/confirm-payment", "/users/me"],
  },
  {
    name: "/app implementa pedidos com recebimento, cancelamento e avaliação",
    file: "src/features/app/MyOrdersPanel.tsx",
    needles: ["/deliver", "/cancel", "/review"],
  },
  {
    name: "/totem é anônimo (skipAuth) e confirma pagamento",
    file: "src/features/totem/TotemApp.tsx",
    needles: ["skipAuth: true", "/confirm-payment", 'channel: "TOTEM"'],
  },
  {
    name: "/pos cobre aceite, pagamento, conclusão e liberação de mesa",
    file: "src/features/pos/PosConsole.tsx",
    needles: ['"/orders"', '"/tables"'],
  },
  {
    name: "/pos usa ações obrigatórias do fluxo presencial",
    file: "src/features/pos/PosOrdersPanel.tsx",
    needles: ["accept", "confirm-payment", "complete"],
  },
  {
    name: "/pos libera mesas",
    file: "src/features/pos/PosTablesPanel.tsx",
    needles: ["/release", "Liberar Mesa"],
  },
  {
    name: "/admin cobre CRUD de cardápio",
    file: "src/features/admin/MenuAdminTab.tsx",
    needles: ["/menu", "/availability"],
  },
  {
    name: "/admin cobre CRUD de cupons",
    file: "src/features/admin/CouponsAdminTab.tsx",
    needles: ["/coupons", "/deactivate"],
  },
  {
    name: "/admin cobre CRUD de mesas",
    file: "src/features/admin/TablesAdminTab.tsx",
    needles: ['"/tables"'],
  },
  {
    name: "/admin exibe relatório gerencial",
    file: "src/features/admin/ReportTab.tsx",
    needles: ["/reports/summary"],
  },
  {
    name: "/display continua público e em polling de 5s",
    file: "src/pages/DisplayPage.tsx",
    needles: ["skipAuth: true", "5000"],
  },
  {
    name: "/kitchen continua em polling de 5s",
    file: "src/pages/KitchenPage.tsx",
    needles: ["5000", "/orders?status=ACCEPTED,PREPARING"],
  },
];

for (const expectation of featureExpectations) {
  check(
    expectation.name,
    existsSync(resolve(root, expectation.file)) &&
      expectation.needles.every((needle) => read(expectation.file).includes(needle)),
    expectation.file
  );
}

const api = read("src/services/api.ts");
check("api.ts usa sessionStorage (sessão isolada por aba)", api.includes("sessionStorage"));
check(
  "api.ts exporta getAuth/setAuth/clearAuth",
  ["getAuth", "setAuth", "clearAuth"].every((name) => api.includes(`export function ${name}`))
);
check("api.ts lê import.meta.env.VITE_API_URL", api.includes("import.meta.env.VITE_API_URL"));

const loginBox = read("src/components/RoleLoginBox.tsx");
check(
  "RoleLoginBox usa apenas getAuth/setAuth/clearAuth de api.ts",
  ["getAuth", "setAuth", "clearAuth"].every((name) => loginBox.includes(name))
);
check("RoleLoginBox valida a role permitida", loginBox.includes("allowedRoles.includes"));

const width = Math.max(...checks.map((entry) => entry.name.length));
for (const entry of checks) {
  console.log(`${entry.ok ? "PASS" : "FAIL"}  ${entry.name.padEnd(width)}`);
}

console.log(`\n${checks.length - failures.length}/${checks.length} verificações de rota/UX passaram.`);
if (failures.length > 0) {
  console.error("\nFalhas:");
  for (const failure of failures) {
    console.error(`- ${failure}`);
  }
  process.exit(1);
}
