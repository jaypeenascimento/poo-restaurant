# UML e Arquitetura do Aplicativo

Este documento é a visão de projeto do monorepo: como as 7 telas conversam com a API, como o domínio está modelado e como os fluxos de checkout atravessam as camadas.

> Diagramas em [Mermaid](https://mermaid.js.org/). O GitHub renderiza automaticamente.

---

## 1. Visão de camadas

```mermaid
flowchart LR
    subgraph Browser["SPA React + Vite (uma aba = uma sessão)"]
        Pages["pages/<br/>7 rotas + hub"]
        Features["features/<br/>app · totem · pos · admin · checkout<br/>display · kitchen · driver · ops"]
        Components["components/<br/>RoleLoginBox"]
        Api["services/api.ts<br/>fetch + Authorization<br/>getAuth/setAuth/clearAuth"]
        Pages --> Features
        Features --> Components
        Features --> Api
    end

    subgraph Backend["Spring Boot 3 · Java 21"]
        Auth["AuthInterceptor + @RequireRoles"]
        Controllers["Controllers<br/>32 rotas REST"]
        Services["Services finos<br/>buscam · delegam · persistem"]
        Domain["Domínio rico<br/>entidades · estratégias · exceções"]
        Repos["Repositories JPA"]
        Auth --> Controllers
        Controllers --> Services
        Services --> Domain
        Services --> Repos
        Repos --> Domain
    end

    Api -->|"HTTP/JSON<br/>Bearer userId:ROLE"| Auth
    Repos --> DB[("PostgreSQL 16<br/>H2 nos testes")]
```

**Regra de ouro:** controllers e services não concentram regra de negócio. Transições, multas, cupons, pontos e liberação de mesa vivem em `domain/model` e `domain/discount`.

---

## 2. Mapa das telas e componentes

```mermaid
flowchart TD
    Hub["/ — HomePage<br/>hub das 7 visões"]

    Hub --> App["/app — CustomerApp<br/>CUSTOMER"]
    Hub --> Totem["/totem — TotemApp<br/>anônimo"]
    Hub --> Display["/display — DisplayPage<br/>público · polling 5s"]
    Hub --> Kitchen["/kitchen — KitchenPage<br/>EMPLOYEE/MANAGER · polling 5s"]
    Hub --> Pos["/pos — PosConsole<br/>EMPLOYEE/MANAGER"]
    Hub --> Driver["/driver — DriverPage<br/>DELIVERY_DRIVER"]
    Hub --> Admin["/admin — AdminDashboard<br/>MANAGER"]

    App --> LoginBox["RoleLoginBox<br/>login/cadastro por aba"]
    App --> MenuGrid["MenuGrid"]
    App --> Cart["CartPanel"]
    App --> Checkout["CheckoutPanel<br/>DELIVERY ou TABLE"]
    App --> Pay["PaymentConfirmPanel<br/>1 botão"]
    App --> MyOrders["MyOrdersPanel<br/>receber · cancelar · avaliar"]

    Totem --> MenuGrid
    Totem --> Cart
    Totem --> Pay
    Totem --> Final["Tela final<br/>pickupCode / orderCode"]

    Pos --> PosComposer["PosOrderComposer<br/>TABLE/PICKUP · CASH"]
    Pos --> PosOrders["PosOrdersPanel<br/>accept · confirm-payment · complete"]
    Pos --> PosTables["PosTablesPanel<br/>release"]

    Admin --> MenuAdmin["MenuAdminTab<br/>CRUD + availability"]
    Admin --> CouponsAdmin["CouponsAdminTab<br/>CRUD + deactivate"]
    Admin --> TablesAdmin["TablesAdminTab<br/>CRUD"]
    Admin --> Report["ReportTab<br/>GET /reports/summary"]
```

### Sessão isolada por aba

```mermaid
sequenceDiagram
    participant TabA as Aba /app
    participant TabB as Aba /admin
    participant SS as sessionStorage
    participant API as api.ts

    TabA->>SS: setAuth(customer)
    TabB->>SS: setAuth(manager)
    Note over TabA,TabB: cada aba tem seu próprio sessionStorage
    TabA->>API: GET /orders
    API->>SS: getAuth() → customer
    TabA->>API: Authorization: Bearer customerId:CUSTOMER
    TabB->>API: GET /reports/summary
    API->>SS: getAuth() → manager
    TabB->>API: Authorization: Bearer managerId:MANAGER
```

---

## 3. Modelo de domínio (15 entidades + estratégias)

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

### Persistência (STI e nomes de tabelas)

```mermaid
erDiagram
    USERS ||--o{ ORDERS : "customer_id (opcional)"
    USERS ||--o{ ORDERS : "driver_id (DELIVERY)"
    ORDERS ||--|{ ORDER_ITEMS : contém
    MENU_ITEMS ||--o{ ORDER_ITEMS : snapshot
    ORDERS ||--o| PAYMENTS : "1:1"
    ORDERS ||--o| REVIEWS : "1:1 opcional"
    COUPONS ||--o{ ORDERS : aplica
    RESTAURANT_TABLES ||--o{ ORDERS : "TABLE"

    USERS {
        uuid id PK
        string role "CUSTOMER|EMPLOYEE|MANAGER|DELIVERY_DRIVER"
        string name
        string email
        string password
    }
    ORDERS {
        uuid id PK
        string order_type "DELIVERY|TABLE|PICKUP"
        string status
        string channel
        double subtotal
        double final_total
        boolean points_credited
        int points_redeemed
        string discount_type
        double discount_amount
    }
    ORDER_ITEMS {
        uuid id PK
        uuid order_id FK
        uuid menu_item_id FK
        int quantity
        double unit_price "snapshot"
    }
    PAYMENTS {
        uuid id PK
        uuid order_id FK
        string method
        string status
        double amount
        double refunded_amount
    }
    RESTAURANT_TABLES {
        uuid id PK
        int number
        int capacity
        string status
    }
    COUPONS {
        uuid id PK
        string code
        double discount_percentage
        int current_uses
        int max_uses
        boolean active
    }
    REVIEWS {
        uuid id PK
        uuid order_id FK
        uuid customer_id FK
        int rating
    }
```

> `users` e `orders` usam **Single Table Inheritance**. `DiscountStrategy` não vira tabela: apenas `discount_type`, `discount_amount`, `coupon_id` e `points_redeemed` ficam em `orders`.

---

## 4. Fluxo de checkout do `/app`

```mermaid
sequenceDiagram
    autonumber
    actor C as Cliente
    participant App as /app (CustomerApp)
    participant API as api.ts
    participant Auth as AuthInterceptor
    participant OC as OrderController
    participant OS as OrderService
    participant OD as Order + DiscountStrategy
    participant DB as Repositories/PostgreSQL

    C->>App: login (CUSTOMER)
    App->>API: POST /auth/login
    API-->>App: token userId:CUSTOMER
    App->>App: setAuth(sessionStorage)

    App->>API: GET /users/me + GET /menu?available=true
    API->>Auth: Bearer userId:CUSTOMER
    Auth-->>API: userId + role
    API-->>App: saldo de pontos + cardápio

    C->>App: adiciona itens e escolhe DELIVERY/TABLE
    C->>App: cupom (GET /coupons/{code}) ou pontos (até 30%)
    C->>App: Finalizar pedido

    App->>API: POST /orders {channel: APP, ...}
    API->>Auth: Bearer userId:CUSTOMER
    Auth->>OC: createOrder(callerId, role, body)
    OC->>OS: createOrder(...)
    OS->>OD: addItem + applyDiscount
    OD->>OD: valida CASH no APP (RN01), cupom/pontos e total
    OS->>DB: save(order)
    DB-->>App: 201 OrderResponse (status CREATED, payment PENDING)

    Note over App: redireciona automaticamente para<br/>a tela Confirmar Pagamento
    C->>App: Confirmar Pagamento
    App->>API: POST /orders/{id}/confirm-payment
    API->>OS: confirmPayment(...)
    OS->>OD: order.confirmPayment(now)
    OD->>OD: payment.confirm + CREATED→ACCEPTED
    OS-->>App: 200 OrderResponse (ACCEPTED)

    App->>App: Meus Pedidos
    C->>App: Confirmar Recebimento (DELIVERY)
    App->>API: POST /orders/{id}/deliver
    API->>OS: deliverOrder(callerId, role, id)
    OS->>OD: OUT_FOR_DELIVERY→COMPLETED + creditPointsIfEligible()
    OS-->>App: 200 (COMPLETED, pointsCredited=true)

    C->>App: Avaliar 1–5
    App->>API: POST /orders/{id}/review
    API-->>App: 201 Review
```

---

## 5. Fluxo anônimo do `/totem`

```mermaid
sequenceDiagram
    autonumber
    actor C as Cliente
    participant T as /totem (TotemApp)
    participant API as api.ts
    participant OS as OrderService
    participant K as /kitchen
    participant D as /display

    C->>T: escolhe itens + PICKUP ou TABLE
    T->>API: GET /menu?available=true (skipAuth)
    T->>API: POST /orders {channel:TOTEM, paymentMethod != CASH}
    API->>OS: createOrder(anonymous, TOTEM)
    OS-->>T: 201 {pickupCode, orderCode, CREATED}

    Note over T: redireciona automaticamente<br/>para Confirmar Pagamento
    C->>T: Confirmar Pagamento
    T->>API: POST /orders/{id}/confirm-payment (skipAuth)
    API->>OS: confirmPayment(anonymous TOTEM)
    OS-->>T: 200 ACCEPTED

    T-->>C: tela final com pickupCode/orderCode

    K->>API: POST /orders/{id}/start-preparing
    API-->>K: PREPARING
    D->>API: GET /orders/display (skipAuth, 5s)
    API-->>D: orderCode · customerName · PREPARING

    K->>API: POST /orders/{id}/mark-ready
    D->>API: GET /orders/display
    API-->>D: READY

    K->>API: POST /orders/{id}/complete
    D->>API: GET /orders/display
    API-->>D: pedido sai da fila
```

---

## 6. Máquina de estados do pedido

```mermaid
stateDiagram-v2
    [*] --> CREATED

    CREATED --> ACCEPTED: confirm-payment<br/>(APP/TOTEM/POS) ou accept<br/>(EMPLOYEE/MANAGER)
    ACCEPTED --> PREPARING: start-preparing
    PREPARING --> READY: mark-ready

    READY --> COMPLETED: complete<br/>(TABLE/PICKUP)
    READY --> OUT_FOR_DELIVERY: assign-delivery<br/>(DELIVERY_DRIVER)

    OUT_FOR_DELIVERY --> COMPLETED: deliver<br/>(CUSTOMER dono/MANAGER)
    OUT_FOR_DELIVERY --> DELIVERY_FAILED: fail-delivery<br/>(DRIVER dono)
    DELIVERY_FAILED --> OUT_FOR_DELIVERY: assign-delivery

    CREATED --> CANCELLED: cancel
    ACCEPTED --> CANCELLED: cancel
    PREPARING --> CANCELLED: cancel<br/>(multa 30%)
    READY --> CANCELLED: cancel
    OUT_FOR_DELIVERY --> CANCELLED: cancel
    DELIVERY_FAILED --> CANCELLED: cancel

    COMPLETED --> [*]
    CANCELLED --> [*]
```

Pontos de atenção:

* `CREATED → ACCEPTED` tem dois caminhos: pagamento confirmado ou aceite manual do staff.
* `DeliveryOrder` **não** usa `/complete`; precisa passar por `OUT_FOR_DELIVERY` e `/deliver`.
* Cancelar em `PREPARING`/`READY`/`OUT_FOR_DELIVERY` aplica multa de 30%, exceto delivery atrasado (RN04), que tem estorno integral.
* `Table.release(...)` só libera a mesa se todos os pedidos estiverem `CANCELLED` ou (`COMPLETED` + `payment CONFIRMED`).

---

## 7. Autorização (opt-in)

```mermaid
flowchart TD
    Req["Requisição HTTP"] --> Has["Método tem @RequireRoles?"]
    Has -->|não| Public["Rota pública<br/>ex.: /menu, /orders/display"]
    Has -->|sim| Header["Lê Authorization: Bearer userId:ROLE"]
    Header --> Valid{"Formato e role válidos?"}
    Valid -->|não| Denied["403 AccessDeniedException"]
    Valid -->|sim| Inject["Injeta userId/userRole na request"]
    Inject --> Owner{"Rota exige ownership?"}
    Owner -->|não| Ok["Executa controller"]
    Owner -->|sim| Check{"É dono do pedido/entrega?"}
    Check -->|não| Denied
    Check -->|sim| Ok
```

Regras críticas:

* `POST /orders/{id}/deliver` — somente `CUSTOMER` dono ou `MANAGER` (nunca `DELIVERY_DRIVER`).
* Rotas compartilhadas (`GET /orders/{id}`, `/confirm-payment`, `/fail-delivery`, `/cancel`, `/review`) validam propriedade no service.
* `/totem` e `/display` chamam a API com `{ skipAuth: true }`.

---

## 8. Testes automatizados

```mermaid
flowchart LR
    subgraph Backend["backend · ./mvnw test"]
        B1["AuthAndHealthIntegrationTest"]
        B2["CatalogAndAuthIntegrationTest<br/>TC-AUTH · TC-MENU · TC-TAB · TC-CPN"]
        B3["RestaurantIntegrationTest<br/>E2E-01..05 · TC-ORD/FSM/PAY/DEL/CAN/REV/REP"]
        B4["RouteContractIntegrationTest<br/>32 rotas + @RequireRoles"]
    end
    subgraph Frontend["frontend · npm run check"]
        F1["check-routes.mjs<br/>7 rotas + guardrails"]
        F2["checkout.integration.test.tsx<br/>totem · app · PDV"]
        F3["tsc -b + vite build"]
    end
    Backend --> H2[("H2 em memória")]
    Frontend --> Mock["fetch mockado"]
```

Comando único:

```bash
./verify.sh
```
