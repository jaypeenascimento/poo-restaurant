# API_CONTRACT.md — Contratos de Domínio, Seed e JSON (Back-end ↔ Front-end)

Este documento fixa os formatos exatos de Request/Response JSON dos **32 endpoints**, os **nomes de tabelas SQL**, as **assinaturas essenciais do domínio** e os **dados fixos do seed** para que todos os integrantes desenvolvam em paralelo sem divergências de contrato.

---

## 1. Convenções Gerais

* **Identificadores (`id`):** `UUID` em **todas** as 15 entidades (`@Id @GeneratedValue(strategy = GenerationType.UUID)`).
* **Valores monetários:** `double` (arredondado para 2 casas decimais quando aplicável, ex: `Math.round(val * 100.0) / 100.0`).
* **Datas/Horários:** `LocalDateTime` serializado em ISO-8601 (padrão Jackson do Spring Boot, ex: `"2026-12-31T23:59:59"`).
* **Header de Autenticação:** `Authorization: Bearer <userId>:<ROLE>`
  * No front-end, [`api.ts`](frontend/src/services/api.ts) armazena a sessão em **`sessionStorage`** (isolado por aba do navegador) e injeta o header automaticamente.
  * Rotas públicas/anônimas (`/totem`, `/display`) **devem** passar `{ skipAuth: true }` nas chamadas do `api.ts`.
* **Formato padrão de erro (já implementado em `GlobalExceptionHandler`):**
  ```json
  {
    "error": "InvalidPaymentException",
    "message": "Cash payment is not allowed for APP or TOTEM channels",
    "status": 400,
    "timestamp": "2026-11-28T21:00:00Z"
  }
  ```

---

## 2. Tabelas JPA e Contratos do Domínio (`domain/`)

### 2.1 Nomes obrigatórios de tabelas SQL (evita palavras reservadas do PostgreSQL)
Como `user`, `order` e `table` são palavras reservadas em SQL, use **obrigatoriamente**:

| Classe Java (`domain.model`) | Anotação de Tabela JPA | Estratégia de Herança |
| :--- | :--- | :--- |
| `User` *(abstract)* | `@Table(name = "users")` | `SINGLE_TABLE`, `@DiscriminatorColumn(name = "role")` |
| `Customer`, `Employee`, `Manager`, `DeliveryDriver` | `@DiscriminatorValue("CUSTOMER")` etc. | Mesma tabela `users` |
| `Order` *(abstract)* | `@Table(name = "orders")` | `SINGLE_TABLE`, `@DiscriminatorColumn(name = "order_type")` |
| `DeliveryOrder`, `TableOrder`, `PickupOrder` | `@DiscriminatorValue("DELIVERY")` etc. | Mesma tabela `orders` |
| `Table` | `@jakarta.persistence.Table(name = "restaurant_tables")` | Entidade simples (atenção ao nome qualificado da anotação JPA para não colidir com a classe `Table`) |
| `MenuItem` | `@Table(name = "menu_items")` | Entidade simples |
| `OrderItem` | `@Table(name = "order_items")` | Composição de `Order` (`cascade = CascadeType.ALL, orphanRemoval = true`) |
| `Payment` | `@Table(name = "payments")` | `@OneToOne(cascade = CascadeType.ALL)` em `Order` |
| `Coupon` | `@Table(name = "coupons")` | Entidade simples (`code` único) |
| `Review` | `@Table(name = "reviews")` | `@OneToOne` opcional com `Order` (`order_id` único) |

### 2.2 Simulação de Tempo para Cancelamento de Delivery Atrasado (`RN04` / `E2E-04`)
* **Proibido `@Setter` nas entidades.**
* O projeto já fornece um `@Bean Clock` em [`ClockConfig.java`](backend/src/main/java/com/restaurant/config/ClockConfig.java).
* Na criação ou saída para entrega de `DeliveryOrder`, defina `estimatedDeliveryTime = LocalDateTime.now(clock).plusMinutes(45)` (ou passe `LocalDateTime estimatedDeliveryTime` no construtor/método de domínio).
* Em `OrderService.cancelOrder(...)`, passe `LocalDateTime.now(clock)` para `order.cancel(LocalDateTime.now(clock))` (que internamente chama `calculateCancellationFee(now)`).
* Nos testes (`E2E-04` / `TC-CAN-03`), basta usar `@MockitoBean` / `@SpyBean` no `Clock` (ou avançar o `Clock` para `+2 horas`) para simular atraso sem criar setters artificiais no domínio!

### 2.3 Assinaturas essenciais esperadas no Domínio
* `DeliveryDriver`: `public static final int MAX_CONCURRENT_DELIVERIES = 3;` + `canAcceptDelivery()`, `assignOrder(DeliveryOrder)`, `releaseDeliverySlot()`.
* `TableOrder`: atributo explícito `private Table table;`.
* `Table`: `occupy()`, `release(List<TableOrder> orders)` (lança `TableUnavailableException` se houver pedido diferente de `CANCELLED` e diferente de `COMPLETED + payment CONFIRMED`).
* `Employee`: `confirmCashPayment(Payment)`, `releaseTable(Table, List<TableOrder>)`, `advanceOrderStatus(Order, OrderStatus)`.
* `Manager extends Employee`: `toggleMenuItemAvailability(MenuItem, boolean)`, `deactivateCoupon(Coupon)`.
* `Customer`: `addPoints(double orderTotal)` (`(int) Math.floor(orderTotal / 10.0)`), `redeemPoints(int points)`.
* `DiscountStrategy`: `double calculateDiscount(Order order)` implementada por `CouponDiscount` e `LoyaltyPointsDiscount`, consumida por `order.applyDiscount(DiscountStrategy)`.
* `Order`: `calculateDeliveryFee()`, `calculateCancellationFee(LocalDateTime now)`, `validateTransition(OrderStatus nextStatus)` sobrescritos polimorficamente nas 3 subclasses; `orderCode` amigável gerado automaticamente (ex: `"ORD-1001"` ou código curto de 6 caracteres); em `PickupOrder`, `pickupCode` amigável (ex: `"P-101"`).

---

## 3. Dados Fixos do Seed Inicial (`DataInitializer`)

Executar **somente** quando `userRepository.count() == 0`:

### 3.1 Usuários Padrão (todos com senha plaintext `123456`)
| Perfil (`UserRole`) | Nome | E-mail | Senha | Dados extras |
| :--- | :--- | :--- | :--- | :--- |
| `MANAGER` | `"Ana Gerente"` | `manager@restaurant.com` | `123456` | `employeeCode = "MGR-001"` |
| `EMPLOYEE` | `"Carlos Atendente"` | `employee@restaurant.com` | `123456` | `employeeCode = "EMP-001"` |
| `DELIVERY_DRIVER` | `"Marcos Entregador"` | `driver1@restaurant.com` | `123456` | `activeDeliveries = 0` |
| `DELIVERY_DRIVER` | `"Julia Entregadora"` | `driver2@restaurant.com` | `123456` | `activeDeliveries = 0` |
| `CUSTOMER` | `"João Cliente"` | `customer@restaurant.com` | `123456` | `phone = "11999990000"`, `loyaltyPoints = 0` |

### 3.2 Mesas Padrão (5 mesas `FREE`)
* Mesas de números `1`, `2`, `3`, `4` e `5` (capacidades ex: `2, 4, 4, 6, 8`), todas com `status = FREE`.

### 3.3 Cupons Padrão (2 cupons ativos)
1. `code = "BEMVINDO10"`, `discountPercentage = 10.0`, `minOrderValue = 20.0`, `validUntil = now + 90 dias`, `maxUses = 100`, `active = true`.
2. `code = "PROMO20"`, `discountPercentage = 20.0`, `minOrderValue = 50.0`, `validUntil = now + 90 dias`, `maxUses = 50`, `active = true`.

### 3.4 Cardápio Padrão (mínimo 8 itens variados)
* Incluir pelo menos 8 `MenuItem` distribuídos entre `BURGER`, `MAIN_COURSE`, `SIDE`, `DRINK`, `DESSERT` e `COMBO` (ex: 7 com `available = true` e 1 com `available = false` ou todos `available = true`).

---

## 4. Contrato JSON dos 32 Endpoints REST

### 4.1 Autenticação e Usuários (3 rotas)

#### `POST /auth/register` *(Público → `201 Created`)*
* **Request:**
  ```json
  {
    "name": "Maria Silva",
    "email": "maria@email.com",
    "password": "123456",
    "phone": "11988887777"
  }
  ```
* **Response (`201`):** *(mesmo formato de `/auth/login`)*
  ```json
  {
    "token": "550e8400-e29b-41d4-a716-446655440000:CUSTOMER",
    "userId": "550e8400-e29b-41d4-a716-446655440000",
    "name": "Maria Silva",
    "email": "maria@email.com",
    "role": "CUSTOMER",
    "loyaltyPoints": 0
  }
  ```

#### `POST /auth/login` *(Público → `200 OK` | `401 Unauthorized`)*
* **Request:**
  ```json
  {
    "email": "customer@restaurant.com",
    "password": "123456"
  }
  ```
* **Response (`200`):** mesmo objeto acima (`loyaltyPoints` = `0` ou `null` para perfis não-`CUSTOMER`). Se e-mail não existir ou senha falhar em `user.authenticate(password)`, lançar `ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password")`.

#### `GET /users/me` *(`@RequireRoles({})` → `200 OK`)*
* **Response (`200`):**
  ```json
  {
    "id": "550e8400-e29b-41d4-a716-446655440000",
    "name": "Maria Silva",
    "email": "maria@email.com",
    "role": "CUSTOMER",
    "phone": "11988887777",
    "loyaltyPoints": 12,
    "employeeCode": null,
    "activeDeliveries": null
  }
  ```

---

### 4.2 Cardápio — `/menu` (5 rotas)

* **Objeto `MenuItemResponse`:**
  ```json
  {
    "id": "uuid",
    "name": "Classic Smash Burger",
    "description": "Pão brioche, duplo smash 90g, cheddar e molho da casa",
    "price": 32.90,
    "category": "BURGER",
    "available": true
  }
  ```
* `GET /menu` *(Público → `200`)* — query opcional `?available=true`. Retorna `MenuItemResponse[]`.
* `POST /menu` *(`MANAGER` → `201`)* — Request: `{ "name", "description", "price", "category", "available" }` (`available` default `true` se omitido).
* `PUT /menu/{id}` *(`MANAGER` → `200`)* — Request: `{ "name", "description", "price", "category" }`.
* `PATCH /menu/{id}/availability` *(`MANAGER` → `200`)* — Request: `{ "available": false }`. Invoca `manager.toggleMenuItemAvailability(item, available)`.
* `DELETE /menu/{id}` *(`MANAGER` → `204 No Content`)*.

---

### 4.3 Mesas — `/tables` (4 rotas)

* **Objeto `TableResponse`:**
  ```json
  {
    "id": "uuid",
    "number": 1,
    "capacity": 4,
    "status": "FREE"
  }
  ```
* `GET /tables` *(`EMPLOYEE`, `MANAGER` → `200`)* *(Nota: se o `/app` ou `/totem` precisar escolher mesa pelo `tableId` ou `tableNumber`, considere também permitir leitura pública em `GET /tables`? **ATENÇÃO AO `test_spec.md` TC-TAB-02:** `GET /tables` **DEVE** bloquear `CUSTOMER` e `DELIVERY_DRIVER` com `403 AccessDeniedException`! Para o cliente no `/app` ou `/totem` fazer pedido na mesa sem `GET /tables`, aceite `tableId` **OU** `tableNumber` no `POST /orders`! Veja seção 4.5 abaixo.)*
* `POST /tables` *(`MANAGER` → `201`)* — Request: `{ "number": 6, "capacity": 4 }`.
* `DELETE /tables/{id}` *(`MANAGER` → `204`)* — Lança `TableUnavailableException` (`409`) se `OCCUPIED`.
* `POST /tables/{id}/release` *(`EMPLOYEE`, `MANAGER` → `200`)* — Retorna `TableResponse` com `status: "FREE"` ou lança `TableUnavailableException` (`409`).

---

### 4.4 Cupons — `/coupons` (5 rotas)

* **Objeto `CouponResponse`:**
  ```json
  {
    "id": "uuid",
    "code": "BEMVINDO10",
    "discountPercentage": 10.0,
    "minOrderValue": 20.0,
    "validUntil": "2027-03-01T23:59:59",
    "maxUses": 100,
    "currentUses": 3,
    "active": true
  }
  ```
* `GET /coupons` *(`MANAGER` → `200`)* — Retorna `CouponResponse[]`.
* `GET /coupons/{code}` *(`@RequireRoles({})` → `200` | `404`)* — Busca case-insensitive ou `code.trim().toUpperCase()`.
* `POST /coupons` *(`MANAGER` → `201`)* — Request: `{ "code", "discountPercentage", "minOrderValue", "validUntil", "maxUses" }`.
* `PATCH /coupons/{id}/deactivate` *(`MANAGER` → `200`)* — Sem body obrigatório; invoca `manager.deactivateCoupon(coupon)` e retorna `CouponResponse`.
* `DELETE /coupons/{id}` *(`MANAGER` → `204 No Content`)*.

---

### 4.5 Pedidos, Pagamento, Máquina de Estados e Avaliação — `/orders` (14 rotas)

#### `POST /orders` *(Rota mista sem `@RequireRoles`: aceita anônimo quando `channel == TOTEM`, ou autenticado `CUSTOMER`, `EMPLOYEE`, `MANAGER` → `201 Created`)*
> **Regra de permissão em `POST /orders`:** Se o chamador estiver autenticado como `DELIVERY_DRIVER`, lançar `AccessDeniedException` (`403`). Se não estiver autenticado e `channel != TOTEM`, lançar `401`/`403`.
> **Dica de ouro para Mesa no `/app` e `/totem`:** Aceite `tableId` (`UUID`) **ou** `tableNumber` (`Integer`) quando `orderType == "TABLE"`. Assim os testes de integração usam `tableId` normalmente (`E2E-02`) e o cliente no `/app` ou `/totem` pode digitar o número da mesa (ex: Mesa `1` a `5`) sem precisar chamar `GET /tables` (que é restrito a `EMPLOYEE`/`MANAGER` por `TC-TAB-02`)!

* **Request (`POST /orders`):**
  ```json
  {
    "orderType": "DELIVERY",
    "channel": "APP",
    "paymentMethod": "PIX",
    "items": [
      {
        "menuItemId": "uuid",
        "quantity": 2,
        "notes": "Sem cebola"
      }
    ],
    "deliveryZone": "ZONA_SUL",
    "deliveryAddress": "Rua das Flores, Casa 2",
    "tableId": null,
    "tableNumber": null,
    "totemId": null,
    "couponCode": "BEMVINDO10",
    "pointsToRedeem": null
  }
  ```

* **Response (`OrderResponse` — retornado em `POST /orders`, `GET /orders`, `GET /orders/{id}` e em todas as transições de estado):**
  ```json
  {
    "id": "uuid",
    "orderCode": "ORD-1001",
    "orderType": "DELIVERY",
    "channel": "APP",
    "status": "CREATED",
    "customerId": "uuid-or-null",
    "customerName": "João Cliente",
    "subtotal": 65.80,
    "deliveryFee": 10.00,
    "discountType": "COUPON",
    "discountAmount": 6.58,
    "finalTotal": 69.22,
    "cancellationFee": 0.00,
    "pointsCredited": false,
    "pointsRedeemed": 0,
    "couponCode": "BEMVINDO10",
    "deliveryZone": "ZONA_SUL",
    "deliveryAddress": "Rua das Flores, Casa 2",
    "estimatedDeliveryTime": "2026-11-28T19:45:00",
    "driverId": null,
    "driverName": null,
    "tableId": null,
    "tableNumber": null,
    "pickupCode": null,
    "totemId": null,
    "createdAt": "2026-11-28T19:00:00",
    "items": [
      {
        "id": "uuid",
        "menuItemId": "uuid",
        "menuItemName": "Classic Smash Burger",
        "quantity": 2,
        "unitPrice": 32.90,
        "subtotal": 65.80,
        "notes": "Sem cebola"
      }
    ],
    "payment": {
      "id": "uuid",
      "method": "PIX",
      "status": "PENDING",
      "amount": 69.22,
      "refundedAmount": 0.00,
      "paidAt": null
    },
    "review": null
  }
  ```
  *(Nota: Para pedidos anônimos de Totem sem cliente vinculado, `customerName` deve retornar `"Cliente Totem"`.)*

#### Consulta e Telão
* `GET /orders` *(`@RequireRoles({})` → `200`)* — query opcional `?status=ACCEPTED,PREPARING`.
  * `CUSTOMER`: retorna apenas pedidos cujo `customer.id == callerId`.
  * `EMPLOYEE` / `MANAGER`: retorna todos (aplicando filtro `status` se enviado).
  * `DELIVERY_DRIVER`: retorna apenas `DeliveryOrder` em `READY` ou `DELIVERY_FAILED`, mais os `OUT_FOR_DELIVERY` atribuídos ao próprio `driverId`.
* `GET /orders/{id}` *(`@RequireRoles({})` → `200` | `403` | `404`)* — `CUSTOMER` só acessa se for dono; `DELIVERY_DRIVER` só acessa `DeliveryOrder` disponível ou atribuído a ele; `EMPLOYEE`/`MANAGER` acessam todos.
* `GET /orders/display` *(Público → `200`)* — Lista apenas pedidos locais (`TABLE` e `PICKUP`) nos status `PREPARING` ou `READY`:
  ```json
  [
    {
      "id": "uuid",
      "orderCode": "ORD-1002",
      "pickupCode": "P-102",
      "orderType": "PICKUP",
      "customerName": "Cliente Totem",
      "status": "PREPARING"
    }
  ]
  ```

#### Ações Task-Based em `/orders/{id}/*`
Todas retornam `OrderResponse` (`200 OK`), exceto `/review` (`201 Created`):
* `POST /orders/{id}/confirm-payment` *(Rota mista sem `@RequireRoles`: público se `order.channel == TOTEM` e sem cliente; caso contrário exige `CUSTOMER` dono, `EMPLOYEE` ou `MANAGER` → `200`)* — Sem body necessário.
* `POST /orders/{id}/accept` *(`EMPLOYEE`, `MANAGER` → `200`)* — Sem body.
* `POST /orders/{id}/start-preparing` *(`EMPLOYEE`, `MANAGER` → `200`)* — Sem body.
* `POST /orders/{id}/mark-ready` *(`EMPLOYEE`, `MANAGER` → `200`)* — Sem body.
* `POST /orders/{id}/complete` *(`EMPLOYEE`, `MANAGER` → `200`)* — Sem body. Exclusivo `TableOrder` / `PickupOrder`.
* `POST /orders/{id}/assign-delivery` *(`DELIVERY_DRIVER` → `200`)* — Sem body (usa o `userId` do entregador autenticado no token).
* `POST /orders/{id}/deliver` *(`CUSTOMER` dono, `MANAGER` → `200`)* — Sem body (**nunca** permitir `DELIVERY_DRIVER`).
* `POST /orders/{id}/fail-delivery` *(`DELIVERY_DRIVER` dono → `200`)* — Body opcional `{ "reason": "Endereço não localizado" }` (ou sem body).
* `POST /orders/{id}/cancel` *(`CUSTOMER` dono, `EMPLOYEE`, `MANAGER` → `200`)* — Sem body.

#### `POST /orders/{id}/review` *(`CUSTOMER` dono → `201 Created`)*
* **Request:**
  ```json
  {
    "rating": 5,
    "comment": "Ótimo atendimento e lanche quente!"
  }
  ```
* **Response (`201`):**
  ```json
  {
    "id": "uuid",
    "orderId": "uuid",
    "rating": 5,
    "comment": "Ótimo atendimento e lanche quente!",
    "createdAt": "2026-11-28T20:10:00"
  }
  ```

---

### 4.6 Relatórios — `/reports` (1 rota)

#### `GET /reports/summary` *(`MANAGER` → `200 OK`)*
Considera no faturamento pedidos com `payment.status == CONFIRMED` (e/ou `COMPLETED` pagos):
```json
{
  "totalRevenue": 345.50,
  "totalOrders": 8,
  "revenueByChannel": {
    "APP": 150.00,
    "TOTEM": 85.50,
    "POS": 60.00,
    "WAITER": 50.00
  },
  "revenueByOrderType": {
    "DELIVERY": 150.00,
    "PICKUP": 145.50,
    "TABLE": 50.00
  },
  "completedDeliveries": 4,
  "failedDeliveries": 1
}
```
