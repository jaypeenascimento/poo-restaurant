# poo-restaurant — Sistema de Restaurante Multicanal

Projeto da disciplina **Linguagem de Programação II (POO)** — API Java 21 + Spring Boot 3 e SPA React + Vite + TypeScript + Tailwind com 7 visões operacionais.

## Equipe e repositório

| Nome | Matrícula |
| :--- | :--- |
| Douglas Gomes de Sousa | 20250028750 |
| João Pedro Soares do Nascimento | 20230043285 |
| Victor Hugo Pereira de Souza | 20250035870 |
| Yuri Dimitri Ribeiro Lima | 20250037131 |

* **Repositório:** <https://github.com/jaypeenascimento/poo-restaurant>
* **Documentos de referência:** [`AGENTS.md`](AGENTS.md), [`API_CONTRACT.md`](API_CONTRACT.md), [`test_spec.md`](test_spec.md), [`TASKS.md`](TASKS.md)

---

## 1. Visão geral

O sistema cobre pedidos multicanal (**APP**, **TOTEM**, **POS**, **WAITER**), três tipos de pedido polimórficos (**DELIVERY**, **TABLE**, **PICKUP**), pagamento, máquina de estados, cupons, pontos de fidelidade, entregas, avaliações e relatório gerencial.

* **Back-end:** `/backend` — Java 21, Spring Boot 3.4, Spring Data JPA, PostgreSQL 16 (H2 em testes).
* **Front-end:** `/frontend` — React 18, Vite, TypeScript, Tailwind CSS, React Router.
* **Infra:** `docker-compose.yml` com `postgres`, `backend` e `frontend` (Nginx SPA) + volume persistente `pgdata`.

### As 7 rotas da SPA

| Rota | Perfil | Função |
| :--- | :--- | :--- |
| `/` | Público | Hub de navegação para as 7 visões |
| `/app` | `CUSTOMER` | Login/cadastro, cardápio, carrinho, checkout Delivery/Mesa, cupom **ou** pontos, confirmação de pagamento, meus pedidos, cancelamento, recebimento e avaliação |
| `/totem` | Público (anônimo) | Quiosque de autoatendimento (PICKUP ou TABLE), pagamento digital, senha de retirada |
| `/display` | Público | Telão com polling de 5s: Em Preparo e Prontos para Retirada |
| `/kitchen` | `EMPLOYEE` / `MANAGER` | Fila da cozinha com polling de 5s e botões Iniciar Preparo / Marcar Pronto |
| `/pos` | `EMPLOYEE` / `MANAGER` | PDV: abertura de pedido presencial (com **CASH**), aceite, pagamento, conclusão e liberação de mesas |
| `/driver` | `DELIVERY_DRIVER` | Entregas disponíveis, limite de 3 entregas simultâneas e registro de falha |
| `/admin` | `MANAGER` | CRUD de cardápio, cupons e mesas + relatório gerencial |

> A sessão é isolada **por aba** via `sessionStorage` (`getAuth`/`setAuth`/`clearAuth` em [`frontend/src/services/api.ts`](frontend/src/services/api.ts)). Abra `/app`, `/kitchen`, `/pos`, `/driver` e `/admin` simultaneamente sem sobrescrever tokens.

---

## 2. Como executar

### 2.1 Stack completa com Docker Compose

```bash
cp .env.example .env
docker compose up --build
```

* Front-end: <http://localhost:5173>
* Back-end: <http://localhost:8080/health>
* PostgreSQL: `localhost:5432` (volume `pgdata`)

Para homelab/servidor, ajuste no `.env`:

```properties
VITE_API_URL=http://<IP_OU_DOMINIO>:8080
```

### 2.2 Desenvolvimento local (hot reload)

```bash
# 1) Banco no Docker
cp .env.example .env
docker compose up -d postgres

# 2) Back-end
cd backend && ./mvnw spring-boot:run

# 3) Front-end
cd frontend && npm install && npm run dev
```

### 2.3 Credenciais do seed (senha `123456`)

| Perfil | E-mail | Uso |
| :--- | :--- | :--- |
| `MANAGER` | `manager@restaurant.com` | `/admin`, `/pos`, `/kitchen` |
| `EMPLOYEE` | `employee@restaurant.com` | `/pos`, `/kitchen` |
| `DELIVERY_DRIVER` | `driver1@restaurant.com` | `/driver` |
| `DELIVERY_DRIVER` | `driver2@restaurant.com` | `/driver` |
| `CUSTOMER` | `customer@restaurant.com` | `/app` |

Seed idempotente: 5 mesas (1–5), 8 itens de cardápio (1 indisponível) e cupons `BEMVINDO10` (10%, mín. R$ 20) e `PROMO20` (20%, mín. R$ 50).

---

## 3. Como verificar a entrega (automatizado)

Na raiz do projeto:

```bash
./verify.sh
```

O script executa, em sequência:

1. **Back-end — integração + E2E:** `cd backend && ./mvnw test` (H2 em memória, não precisa de Docker).
2. **Front-end — auditoria de rotas/UX:** `cd frontend && npm run check:routes` (49 verificações).
3. **Front-end — testes de integração das telas de checkout:** `cd frontend && npm test` (Vitest + Testing Library).
4. **Front-end — build de produção:** `cd frontend && npm run build` (`tsc -b` + Vite).

Comandos individuais:

```bash
cd backend && ./mvnw test                  # 89 testes: 35 em RestaurantIntegrationTest (5 jornadas E2E + TC-*), 43 de catálogo/auth, 8 de auth/health e 3 de contrato de rotas
cd frontend && npm run check:routes        # confere as 7 rotas, RoleLoginBox, sessionStorage, skipAuth e endpoints de cada tela
cd frontend && npm test                    # 3 testes de integração: Totem anônimo, APP do cliente e PDV com CASH
cd frontend && npm run build               # zero erros de TypeScript/Vite
```

### 3.1 Testes de integração/E2E do back-end (`test_spec.md`)

A suíte `RestaurantIntegrationTest` cobre as 5 jornadas de ponta a ponta:

* `E2E-01` — Delivery + cupom + pontos + avaliação.
* `E2E-02` — Mesa: aceite sem pagamento prévio + trava de liberação.
* `E2E-03` — Totem anônimo + telão `/display`.
* `E2E-04` — Cancelamento polimórfico (multa RN03 vs. isenção por atraso RN04).
* `E2E-05` — Limite do entregador + falha + reatribuição + relatório.

Além dos casos `TC-ORD-*`, `TC-FSM-*`, `TC-PAY-*`, `TC-DEL-*`, `TC-CAN-*`, `TC-REV-*` e `TC-REP-*`. Os casos de Auth, Cardápio, Mesas e Cupons ficam em `CatalogAndAuthIntegrationTest`/`AuthAndHealthIntegrationTest`.

O teste `RouteContractIntegrationTest` faz a **checagem de rotas** no contexto Spring real:

* Confere as 32 rotas de `API_CONTRACT.md` com método HTTP correto.
* Confere `@RequireRoles` de cada rota protegida.
* Falha se algum endpoint de negócio existir fora do contrato.

### 3.2 Testes de integração das telas de checkout (front-end)

`frontend/src/features/__tests__/checkout.integration.test.tsx` cobre:

1. **Totem anônimo:** carrinho → `POST /orders` **sem** header `Authorization` → tela de pagamento → `POST /{id}/confirm-payment` → senha `pickupCode` exibida.
2. **App do cliente:** sessão `CUSTOMER` via `sessionStorage` → checkout `APP`/`DELIVERY` com endereço e zona → header `Bearer <id>:CUSTOMER` → confirmação de pagamento → Meus Pedidos.
3. **PDV:** mesa livre → pedido `POS` com `paymentMethod: "CASH"`.

### 3.3 Roteiro manual rápido (apresentação)

1. `docker compose up --build` e abra <http://localhost:5173>.
2. Aba `/app`: clique em **João Cliente (CUSTOMER)** → adicione itens → escolha **Delivery** + endereço → aplique `BEMVINDO10` **ou** pontos → **Finalizar pedido** → **Confirmar Pagamento** → **Ver meus pedidos** (cancele, receba e avalie).
3. Aba `/totem`: sem login, escolha **Retirada no balcão** → adicione item → **Ir para pagamento** → **Confirmar Pagamento** → veja o `pickupCode`.
4. Aba `/kitchen` (Carlos Atendente): inicie o preparo e marque pronto; acompanhe no `/display`.
5. Aba `/pos` (Carlos Atendente): abra pedido de **Mesa** com **Dinheiro** → **Confirmar Pagamento** → **Concluir Entrega Local** → **Liberar Mesa**.
6. Aba `/admin` (Ana Gerente): crie/edite/desative itens e cupons, crie/remova mesas e confira o Relatório Gerencial.
7. Aba `/driver` (Marcos Entregador): assuma uma entrega pronta, teste o limite de 3 e registre falha.

---

## 4. Diagrama UML de domínio

> Diagramas completos de arquitetura (camadas, telas/componentes, sequências de checkout, máquina de estados, autorização e testes) em [`docs/UML.md`](docs/UML.md). O diagrama abaixo resume o domínio.

```mermaid
classDiagram
    direction TB

    class User {
        <<abstract>>
        -UUID id
        -String name
        -String email
        -String password
        +authenticate(String) boolean
        +getRole() UserRole
    }

    class Customer {
        -String phone
        -Integer loyaltyPoints
        +addPoints(double)
        +redeemPoints(int)
    }

    class Employee {
        -String employeeCode
        +confirmCashPayment(Payment)
        +releaseTable(Table, List~TableOrder~)
        +advanceOrderStatus(Order, OrderStatus)
    }

    class Manager {
        +toggleMenuItemAvailability(MenuItem, boolean)
        +deactivateCoupon(Coupon)
    }

    class DeliveryDriver {
        +int MAX_CONCURRENT_DELIVERIES = 3
        -Integer activeDeliveries
        +canAcceptDelivery() boolean
        +assignOrder(DeliveryOrder)
        +releaseDeliverySlot()
    }

    User <|-- Customer
    User <|-- Employee
    Employee <|-- Manager
    User <|-- DeliveryDriver

    class Order {
        <<abstract>>
        -UUID id
        -String orderCode
        -OrderStatus status
        -OrderChannel channel
        -double subtotal
        -double discountAmount
        -double finalTotal
        -double cancellationFee
        -boolean pointsCredited
        -int pointsRedeemed
        -LocalDateTime createdAt
        +addItem(MenuItem, int, String)
        +applyDiscount(DiscountStrategy)
        +transitionTo(OrderStatus)
        +confirmPayment(LocalDateTime)
        +cancel(LocalDateTime)
        +creditPointsIfEligible() boolean
        +calculateDeliveryFee() double
        +calculateCancellationFee(LocalDateTime) double
        +validateTransition(OrderStatus) void
    }

    class DeliveryOrder {
        -String deliveryAddress
        -DeliveryZone deliveryZone
        -LocalDateTime estimatedDeliveryTime
        +calculateDeliveryFee() double
        +calculateCancellationFee(LocalDateTime) double
        +validateTransition(OrderStatus) void
    }

    class TableOrder {
        -Table table
        +calculateDeliveryFee() double
        +calculateCancellationFee(LocalDateTime) double
        +validateTransition(OrderStatus) void
    }

    class PickupOrder {
        -String pickupCode
        -String totemId
        +calculateDeliveryFee() double
        +calculateCancellationFee(LocalDateTime) double
        +validateTransition(OrderStatus) void
    }

    Order <|-- DeliveryOrder
    Order <|-- TableOrder
    Order <|-- PickupOrder

    class OrderItem {
        -UUID id
        -int quantity
        -double unitPrice
        -String notes
        +getSubtotal() double
    }

    class MenuItem {
        -UUID id
        -String name
        -String description
        -double price
        -MenuCategory category
        -boolean available
        +update(String, String, Double, MenuCategory)
        +setAvailable(boolean)
    }

    class Payment {
        -UUID id
        -PaymentMethod method
        -PaymentStatus status
        -double amount
        -double refundedAmount
        -LocalDateTime paidAt
        +validateForChannel(OrderChannel)
        +confirm(LocalDateTime)
        +refund(double)
    }

    class Table {
        -UUID id
        -int number
        -int capacity
        -TableStatus status
        +occupy()
        +release(List~TableOrder~)
    }

    class Coupon {
        -UUID id
        -String code
        -double discountPercentage
        -double minOrderValue
        -LocalDateTime validUntil
        -int maxUses
        -int currentUses
        -boolean active
        +validateFor(double, LocalDateTime)
        +incrementUsage()
        +deactivate()
    }

    class Review {
        -UUID id
        -int rating
        -String comment
        -LocalDateTime createdAt
        +validateOrderForReview(Order)
    }

    class DiscountStrategy {
        <<interface>>
        +calculateDiscount(Order) double
    }

    class CouponDiscount {
        -Coupon coupon
        -LocalDateTime now
        +calculateDiscount(Order) double
    }

    class LoyaltyPointsDiscount {
        -Customer customer
        -int points
        +calculateDiscount(Order) double
    }

    DiscountStrategy <|.. CouponDiscount
    DiscountStrategy <|.. LoyaltyPointsDiscount
    Order ..> DiscountStrategy : applyDiscount()

    Customer "1" --> "0..*" Order : realiza
    Order "1" *-- "1..*" OrderItem
    OrderItem "*" --> "1" MenuItem
    Order "1" --> "0..1" Payment
    Order "1" --> "0..1" Review
    Order "0..*" --> "0..1" Coupon
    Table "1" --> "0..*" TableOrder
    DeliveryDriver "1" --> "0..*" DeliveryOrder : entrega
    Customer "1" --> "0..*" Review : escreve
```

---

## 5. Regras de negócio implementadas (12)

`RN01` pagamento por canal (sem dinheiro em APP/TOTEM) · `RN02` taxa por `DeliveryZone` · `RN03` multa de 30% no cancelamento em preparo · `RN04` isenção por atraso na entrega · `RN05` limite de 3 entregas simultâneas · `RN06` avaliação única de 1–5 · `RN07` resgate de pontos (1 ponto = R$ 1, até 30%) · `RN08` validação de cupom · `RN09` item disponível + snapshot de preço · `RN10` fechamento de mesa · `RN11` máquina de estados · `RN12` autorização por perfil + propriedade.

As regras vivem no **domínio** (`domain/model`, `domain/discount`); os serviços apenas orquestram. Não há `@Data`/`@Setter` nas entidades nem locks de concorrência (`@Version`).

## 6. Regras de negócio não implementadas (documentadas)

1. **Gateway de pagamento real / maquininha POS:** validação assíncrona por webhook e QR Code Pix dinâmico.
2. **Roteirização inteligente de entregas:** agrupamento geográfico por GPS/Maps.
3. **Ficha técnica e baixa de estoque:** pausa automática de pratos quando um insumo esgota.
4. **Divisão de conta por mesa:** fracionamento do pagamento entre clientes.
5. **Horário de funcionamento e cardápio por turno:** bloqueio fora do expediente e troca almoço/jantar.

## 7. As 5 Situações de Risco (Tópico k)

As mitigações abaixo são análises técnicas; **não** estão implementadas no código atual (proibido `@Version`/locks).

| # | Situação → Problema → Impacto → Mitigação | Classes |
| :--- | :--- | :--- |
| 1 | Dois entregadores assumem o mesmo `DeliveryOrder` (ou estouro do limite) → `assignOrder` lê e grava sem atomicidade → entrega duplicada/atraso → lock otimista em `DeliveryOrder`/`DeliveryDriver` | `DeliveryDriver`, `DeliveryOrder` |
| 2 | Dois clientes usam o último uso de um cupom → `CouponDiscount` valida e incrementa em leituras concorrentes → desconto acima do teto → `@Version` ou incremento atômico `current_uses < max_uses` | `Coupon`, `CouponDiscount`, `Order` |
| 3 | Item fica indisponível/preço muda durante o checkout → front envia dados antigos → pedido impossível ou preço errado → recarregar item do banco, validar `isAvailable()` e gravar snapshot em `OrderItem.unitPrice` | `MenuItem`, `OrderItem`, `Order`, `Manager` |
| 4 | Cliente resgata os mesmos pontos em duas abas → saldo lido duas vezes antes do débito → desconto em dobro/saldo negativo → lock otimista em `Customer` | `Customer`, `LoyaltyPointsDiscount`, `Order` |
| 5 | Novo pedido na mesa durante a liberação → `Table.release` lê pedidos e grava `FREE` sem atomicidade → mesa liberada com pedido ativo → lock otimista em `Table` | `Table`, `TableOrder`, `Employee` |

---

## 8. Estrutura do monorepo

```text
.
├── backend/
│   ├── src/main/java/com/restaurant/
│   │   ├── config/        # Auth opt-in, Clock, CORS, seed
│   │   ├── controller/    # 32 rotas + DTOs + GlobalExceptionHandler
│   │   ├── domain/        # model, enums, discount, exception
│   │   ├── repository/    # Spring Data JPA
│   │   └── service/       # orquestração fina
│   └── src/test/java/com/restaurant/  # integração, E2E e contrato de rotas
├── frontend/
│   ├── src/components/    # RoleLoginBox
│   ├── src/features/      # app, totem, pos, admin, checkout, display, kitchen, driver, ops
│   ├── src/pages/         # 7 visões + hub
│   ├── src/services/      # api.ts (sessionStorage)
│   ├── scripts/           # check-routes.mjs
│   └── src/features/__tests__/  # testes de integração do checkout
├── docker-compose.yml
├── .env.example
├── verify.sh
├── docs/UML.md
├── API_CONTRACT.md
├── test_spec.md
├── TASKS.md
└── README.md
```
