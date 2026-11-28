# TASKS.md — Divisão das Tarefas Restantes (3 Integrantes) e Fluxo Git

A fundação do monorepo (**Integrante 1**) já está pronta e commitada na `main`:
* Infraestrutura Docker Compose (`postgres:16-alpine` + `backend` + `frontend` com Nginx SPA) e `.env.example`.
* Casca Spring Boot 3 + Java 21, 10 Enums, 10 Exceções + `GlobalExceptionHandler`, Auth Opt-in (`@RequireRoles` + `AuthInterceptor` + `AuthContext`), `ClockConfig` e `BaseIntegrationTest`.
* Casca React + Vite + TypeScript + Tailwind, rotas das 7 visões e cliente HTTP [`api.ts`](frontend/src/services/api.ts) com sessão isolada por aba (`sessionStorage`).
* Especificações completas em [`AGENTS.md`](AGENTS.md), [`API_CONTRACT.md`](API_CONTRACT.md) e [`test_spec.md`](test_spec.md).

O trabalho restante está dividido de forma equilibrada (~33% cada) e **sem conflito de arquivos** entre os **Integrantes 2, 3 e 4**.

---

## Regras de Git e Ordem de Merge (Obrigatório para a Nota)

1. **Commits individuais:** O edital exige commits distribuídos entre os **4 integrantes**. Configure seu `git config user.name` e `git config user.email` antes de commitar.
2. **Proibido Squash de PR alheio:** Ao fazer merge de Pull Request no GitHub, use **"Create a merge commit"** (ou **"Rebase and merge"**), **nunca** "Squash and merge" por outra pessoa, preservando o histórico de commits de cada autor.
3. **Ordem recomendada de integração:**
   * **Integrante 4** pode começar **imediatamente** em paralelo usando os JSONs do [`API_CONTRACT.md`](API_CONTRACT.md).
   * **Integrante 2** abre PR primeiro com as 15 entidades de domínio, `DataInitializer` e as 17 rotas de Auth/Catálogo (`feat/domain-and-catalog`).
   * **Integrante 3** baseia-se nas entidades do Integrante 2 (ou faz rebase assim que o PR do Integrante 2 entrar) para fechar o motor de pedidos, relatórios, suíte E2E e as 3 telas operacionais (`feat/orders-and-ops-ui`).
4. **TDD Obrigatório no Back-end (`AGENTS.md` Regra #8):** Sempre crie os testes **antes** de implementar o domínio ou endpoints, seguindo rigorosamente o [`test_spec.md`](test_spec.md) (qualquer mudança explícita decidida pela equipe deve atualizar o `test_spec.md` antes do código).

---

## Integrante 2 — Domínio POO Completo, Seed e APIs de Base (17 Rotas)
**Branch:** `git checkout -b feat/domain-and-catalog`

### O que implementar
1. **As 15 Entidades de Domínio (`backend/.../domain/model/`) + `DiscountStrategy` (`domain/discount/`):**
   * `User` *(abstract, STI `@Table(name = "users")`)* → `Customer`, `Employee`, `Manager`, `DeliveryDriver` (`MAX_CONCURRENT_DELIVERIES = 3`).
   * `Order` *(abstract, STI `@Table(name = "orders")`)* → `DeliveryOrder`, `TableOrder` (com `private Table table;` explícito), `PickupOrder`.
   * `OrderItem` (`order_items`), `MenuItem` (`menu_items`), `Payment` (`payments`), `Table` (`@jakarta.persistence.Table(name = "restaurant_tables")`), `Coupon` (`coupons`), `Review` (`reviews`).
   * `DiscountStrategy` (interface) → `CouponDiscount` e `LoyaltyPointsDiscount`, consumidas em `order.applyDiscount(strategy)`.
   * **Guardrails críticos:** ZERO `@Data`/`@Setter` do Lombok, ZERO `@Version`/locks de concorrência, todas as validações (`price <= 0`, `quantity <= 0`, `rating < 1 || > 5`, pontos insuficientes) dentro do domínio lançando `InvalidDataException`.
2. **Repositories JPA (`backend/.../repository/`) e Seed Idempotente (`config/DataInitializer.java`):**
   * Criar `UserRepository`, `MenuItemRepository`, `TableRepository`, `CouponRepository`, `OrderRepository`, `ReviewRepository`.
   * Implementar `DataInitializer` inserindo exatamente os usuários, 5 mesas, 8 itens de cardápio e 2 cupons (`BEMVINDO10`, `PROMO20`) descritos na Seção 3 do [`API_CONTRACT.md`](API_CONTRACT.md) quando `userRepository.count() == 0`.
3. **Services, DTOs e Controllers das 17 Rotas de Base (seguindo [`API_CONTRACT.md`](API_CONTRACT.md)):**
   * **Auth & Users (3 rotas):** `POST /auth/register`, `POST /auth/login`, `GET /users/me`.
   * **Cardápio (5 rotas):** `GET /menu`, `POST /menu`, `PUT /menu/{id}`, `PATCH /menu/{id}/availability`, `DELETE /menu/{id}`.
   * **Mesas (4 rotas):** `GET /tables`, `POST /tables`, `DELETE /tables/{id}`, `POST /tables/{id}/release`.
   * **Cupons (5 rotas):** `GET /coupons`, `GET /coupons/{code}`, `POST /coupons`, `PATCH /coupons/{id}/deactivate`, `DELETE /coupons/{id}`.
4. **Testes de Integração (`CatalogAndAuthIntegrationTest.java`):**
   * Implementar todos os casos `TC-AUTH-01..06`, `TC-MENU-01..14`, `TC-TAB-01..12` (exceto os que dependem de `POST /orders`, que ficam no E2E do Integrante 3, ou testar `Table.release` via repositório/entidade) e `TC-CPN-01..11` do [`test_spec.md`](test_spec.md).

### Critério de pronto
* `cd backend && ./mvnw test` 100% verde, sem `@Disabled`.

---

## Integrante 3 — Motor de Pedidos, Relatórios, Testes E2E (15 Rotas) + Telas de Fluxo (`/display`, `/kitchen`, `/driver`)
**Branch:** `git checkout -b feat/orders-and-ops-ui`

### O que implementar
1. **Motor de Pedidos e Máquina de Estados (`OrderService` + `OrderController` — 14 rotas):**
   * `POST /orders` (suportando `DELIVERY`, `TABLE` por `tableId` ou `tableNumber`, e `PICKUP` inclusive anônimo no `TOTEM`; snapshot de `unitPrice`; validação RN01 sem dinheiro em `APP`/`TOTEM`; `CouponDiscount` ou `LoyaltyPointsDiscount`; ocupação da mesa).
   * `GET /orders` (filtrado por perfil e `?status=`), `GET /orders/{id}` (com checagem de dono), `GET /orders/display` (público, locais em `PREPARING`/`READY`).
   * Ações de transição e pagamento: `/confirm-payment` (mista para Totem/dono/staff + crédito único de pontos `pointsCredited`), `/accept` (sem pagamento prévio), `/start-preparing`, `/mark-ready`, `/complete` (apenas `TableOrder`/`PickupOrder`), `/assign-delivery` (`DELIVERY_DRIVER`), `/deliver` (**apenas** `CUSTOMER` dono ou `MANAGER`), `/fail-delivery` (`DELIVERY_DRIVER` dono), `/cancel` (usando `LocalDateTime.now(clock)` para multa RN03 vs isenção por atraso RN04) e `/review` (`201 Created`).
2. **Relatório Gerencial (`ReportService` + `ReportController` — 1 rota):**
   * `GET /reports/summary` (`MANAGER`) conforme Seção 4.6 do [`API_CONTRACT.md`](API_CONTRACT.md).
3. **Suíte Completa `RestaurantIntegrationTest.java`:**
   * Implementar as **5 Jornadas End-to-End (`E2E-01` a `E2E-05`)** e os casos `TC-ORD-*`, `TC-FSM-*`, `TC-PAY-*`, `TC-DEL-*`, `TC-CAN-*`, `TC-REV-*` e `TC-REP-*` do [`test_spec.md`](test_spec.md).
4. **3 Telas Operacionais no Front-end (`frontend/src/pages/`):**
   * `DisplayPage.tsx` (`/display`): pública (`{ skipAuth: true }`), polling `5000ms` em `GET /orders/display`, duas colunas (**Em Preparo** e **Prontos para Retirada**) exibindo `orderCode`/`pickupCode`, `customerName` e `status`.
   * `KitchenPage.tsx` (`/kitchen`): login inline caso não autenticado como `EMPLOYEE`/`MANAGER`, polling `5000ms` em `GET /orders?status=ACCEPTED,PREPARING`, fila limpa (sem formulário de criação) com botões *Iniciar Preparo* e *Marcar Pronto*.
   * `DriverPage.tsx` (`/driver`): login inline para `DELIVERY_DRIVER`, abas *Disponíveis* (`READY`/`DELIVERY_FAILED` com zona, endereço e botão *Assumir Entrega*) e *Minhas Entregas* (contador `X / 3` e botão *Registrar Falha*).
   *(Coloque componentes auxiliares em `frontend/src/features/{display,kitchen,driver}/` para não conflitar com o Integrante 4.)*

### Critério de pronto
* `cd backend && ./mvnw test` 100% verde (todas as 32 rotas + 5 jornadas E2E passando) e `cd frontend && npm run build` sem erros.

---

## Integrante 4 — Telas de Checkout, PDV e Admin (`/app`, `/totem`, `/pos`, `/admin`) + `README.md` Completo
**Branch:** `git checkout -b feat/checkout-admin-ui-and-docs`

### O que implementar
1. **Componente reutilizável de Login por Aba (`frontend/src/components/RoleLoginBox.tsx`):**
   * Usa `getAuth()` / `setAuth()` / `clearAuth()` de [`api.ts`](frontend/src/services/api.ts) (`sessionStorage` por aba), valida a `role` exigida pela rota e inclui atalhos opcionais de preenchimento rápido com os usuários do seed (ótimo para a apresentação!).
2. **4 Telas Transacionais e Gerenciais (`frontend/src/pages/`):**
   * `CustomerAppPage.tsx` (`/app`): Login/Cadastro (`CUSTOMER`), exibição de saldo `loyaltyPoints`, cardápio (`GET /menu?available=true`) com carrinho, checkout (`DELIVERY` com dropdown `DeliveryZone` + endereço livre, ou `TABLE` informando número da mesa; cupom validado via `GET /coupons/{code}` **ou** resgate de pontos até 30%; pagamento sem `CASH`). **UX obrigatória:** após `POST /orders` (`201`), redirecionar automaticamente para a tela **Confirmar Pagamento** (`POST /orders/{id}/confirm-payment`). Aba *Meus Pedidos* com botões *Confirmar Recebimento* (`/deliver`), *Cancelar* (`/cancel`) e *Avaliar 1–5 estrelas* (`/review`).
   * `TotemPage.tsx` (`/totem`): 100% anônimo (sempre passar `{ skipAuth: true }` no `api.ts`), visual grande de quiosque, escolha `PICKUP` ou `TABLE`, pagamento sem `CASH`, redirecionamento automático para **Confirmar Pagamento** e tela final destacando o `pickupCode` / `orderCode`.
   * `PosPage.tsx` (`/pos` — `EMPLOYEE`/`MANAGER`): abertura rápida de pedido presencial (`TABLE` / `PICKUP`, aceitando `CASH`), lista de pedidos ativos com ações *Aceitar sem Pagamento* (`/accept`), *Confirmar Pagamento* (`/confirm-payment`) e *Concluir Entrega Local* (`/complete`), mais painel de Mesas (`GET /tables`) com botão *Liberar Mesa* (`/tables/{id}/release`).
   * `AdminPage.tsx` (`/admin` — `MANAGER`): abas de CRUD completo de Cardápio (incluindo switch `PATCH /menu/{id}/availability` e remoção), CRUD de Cupons (incluindo `PATCH /coupons/{id}/deactivate` e remoção), CRUD de Mesas (`POST` e `DELETE`) e painel de Relatório Gerencial (`GET /reports/summary`).
   *(Coloque subcomponentes em `frontend/src/features/{app,totem,pos,admin}/`.)*
3. **Documentação Final Obrigatória (`README.md` na raiz):**
   * Topo com nomes completos e matrículas dos **4 integrantes**, link do repositório e instruções de execução (`docker compose up --build` + credenciais do seed).
   * **Diagrama UML completo** em Mermaid (`classDiagram`) cobrindo as 15 classes de domínio, heranças, `DiscountStrategy` e multiplicidades (baseado na Seção 3 do [`spec.pdf`](spec.pdf)).
   * **As 5 Regras de Negócio Identificadas e Não Implementadas** (Seção 5.2 do [`spec.pdf`](spec.pdf)).
   * **As 5 Situações de Risco — Tópico k do Edital** (Seção 8 do [`spec.pdf`](spec.pdf), no formato `Situação → Problema → Impacto → Mitigação` vinculadas às classes reais do código).

### Critério de pronto
* `cd frontend && npm run build` passando sem erros TypeScript/Vite e `README.md` revisado contra o checklist do [`AGENTS.md`](AGENTS.md).
