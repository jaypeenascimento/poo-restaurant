#!/usr/bin/env bash
# Full automated verification for the restaurant monorepo.
# Usage: ./verify.sh
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT_DIR"

echo "=============================================================="
echo "1/4 — Back-end: integração + jornadas E2E (H2 em memória)"
echo "=============================================================="
(cd backend && ./mvnw test)

echo
echo "=============================================================="
echo "2/4 — Front-end: auditoria das 7 rotas e guardrails de UX"
echo "=============================================================="
if [ ! -d frontend/node_modules ]; then
  (cd frontend && npm ci)
fi
(cd frontend && npm run check:routes)

echo
echo "=============================================================="
echo "3/4 — Front-end: testes de integração das telas de checkout"
echo "=============================================================="
(cd frontend && npm test)

echo
echo "=============================================================="
echo "4/4 — Front-end: build de produção (TypeScript + Vite)"
echo "=============================================================="
(cd frontend && npm run build)

echo
echo "Tudo verde: back-end, rotas, testes de checkout e build do front-end."
