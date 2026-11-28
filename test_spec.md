# TEST_SPEC.md — Especificação do Harness de Testes de Integração

Este documento define o contrato verificável do back-end do **Sistema de Restaurante Multicanal**. Todos os casos listados aqui devem ser implementados como testes de integração em **JUnit 5 + Spring Boot `MockMvc`** (perfil de teste com H2 em memória, executados com `mvn test`).

Uma tarefa de back-end só é considerada **concluída** quando 100% dos casos aplicáveis deste documento passarem no `mvn test`.

---

## 1. Convenções do Ambiente de Teste

* **Banco de testes:** H2 em memória (`application-test.properties` com `ddl-auto=create-drop`) isolado por suíte ou limpo entre cenários, preservando os dados do seed inicial (`DataInitializer`) quando aplicável.
* **Autenticação nos testes:**
  * Header obrigatório em rotas protegidas: `Authorization: Bearer <userId>:<ROLE>`
  * Roles válidas: `CUSTOMER`, `EMPLOYEE`, `DELIVERY_DRIVER`, `MANAGER`.
* **Formato padrão de erro (`GlobalExceptionHandler`):**
  ```json
  {
    "error": "InvalidPaymentException",
    "message": "Cash payment is not allowed for APP or TOTEM channels"
  }
  ```
* **Mapeamento obrigatório de Exceções para HTTP Status:**
  * `InvalidDataException` → `400`
  * `InvalidPaymentException` → `400`
  * `InvalidCouponException` → `400`
  * `InvalidStateTransitionException` → `400`
  * `ReviewNotAllowedException` → `400`
  * `DeliveryLimitExceededException` → `400`
  * `AccessDeniedException` → `403`
  * `ResourceNotFoundException` → `404`
  * `MenuItemUnavailableException` → `409`
  * `TableUnavailableException` → `409`

---

## 2. Jornadas End-to-End (Testes de Integração Gerais)

Estes 5 testes garantem que todos os módulos, estados, polimorfismos e regras de negócio funcionam em conjunto de ponta a ponta.

### E2E-01 — Jornada Delivery + Cupom + Pontos + Avaliação
1. `POST /auth/register` cria `Customer` A (`loyaltyPoints == 0`).
2. `GET /menu?available=true` retorna apenas itens disponíveis.
3. `POST /orders` (`CUSTOMER` A, `orderType=DELIVERY`, `channel=APP`, `deliveryZone=ZONA_SUL`, `deliveryAddress="Casa 2"`, `paymentMethod=PIX`, `couponCode` válido):
   * Valida status `CREATED`, `payment.status == PENDING`, `deliveryFee == 10.00`, `discountAmount > 0` e `coupon.currentUses` incrementado.
4. `POST /orders/{id}/confirm-payment` (`CUSTOMER` A) → `payment.status == CONFIRMED`, `order.status == ACCEPTED`.
5. `POST /orders/{id}/start-preparing` (`EMPLOYEE`) → `PREPARING`.
6. `POST /orders/{id}/mark-ready` (`EMPLOYEE`) → `READY`.
7. `POST /orders/{id}/assign-delivery` (`DELIVERY_DRIVER` A) → `OUT_FOR_DELIVERY`.
8. `POST /orders/{id}/deliver` (`DELIVERY_DRIVER` A) → **`403 AccessDeniedException`** (entregador não pode confirmar entrega).
9. `POST /orders/{id}/deliver` (`CUSTOMER` A) → `200`, status `COMPLETED`, `pointsCredited == true`.
10. `GET /users/me` (`CUSTOMER` A) → confirma incremento em `loyaltyPoints` (1 ponto por R$ 10,00 gastos).
11. `POST /orders/{id}/review` (`CUSTOMER` A, `rating=5`, `comment="Ótimo"`) → `201`.
12. `POST /orders/{id}/review` novamente → **`400 ReviewNotAllowedException`** (máximo 1 avaliação).
13. `POST /orders` (2º pedido de `CUSTOMER` A usando `pointsToRedeem`) → aplica desconto de R$ 1,00 por ponto (até 30% do subtotal) e debita o saldo do cliente.

### E2E-02 — Jornada Mesa (Aceite sem Pagamento Prévio + Trava de Liberação)
1. `EMPLOYEE` cria `TableOrder` via `POST /orders` (`channel=WAITER`, `paymentMethod=CASH`, `tableId`).
2. `GET /tables` confirma que a mesa passou para `OCCUPIED`.
3. `POST /orders/{id}/accept` (`EMPLOYEE`) → `200`, pedido vai para `ACCEPTED` mantendo **`payment.status == PENDING`**.
4. `POST /tables/{tableId}/release` (`EMPLOYEE`) → **`409 TableUnavailableException`** (pedido ainda aberto).
5. `EMPLOYEE` executa `/start-preparing` → `/mark-ready` → `/complete` → pedido chega a `COMPLETED`, ainda com `payment.status == PENDING`.
6. `POST /tables/{tableId}/release` (`EMPLOYEE`) → **`409 TableUnavailableException`** (pedido concluído, mas **não pago**).
7. `POST /orders/{id}/confirm-payment` (`EMPLOYEE`) → `200`, `payment.status == CONFIRMED` (se houver `Customer` vinculado, credita pontos aqui e marca `pointsCredited = true`).
8. `POST /tables/{tableId}/release` (`EMPLOYEE`) → **`200`**, mesa retorna para `FREE`.

### E2E-03 — Jornada Totem Anônimo + Telão (`/display`)
1. Sem header `Authorization`, `POST /orders` (`orderType=PICKUP`, `channel=TOTEM`, `paymentMethod=CASH`) → **`400 InvalidPaymentException`** (RN01).
2. Sem header `Authorization`, `POST /orders` (`orderType=PICKUP`, `channel=TOTEM`, `paymentMethod=PIX`, `totemId="TOTEM-01"`) → `201`, retorna `pickupCode` preenchido e `deliveryFee == 0`.
3. Sem header `Authorization`, `POST /orders/{id}/confirm-payment` → `200`, `ACCEPTED`.
4. `GET /orders/display` → pedido **ainda não aparece** (está em `ACCEPTED`).
5. `POST /orders/{id}/start-preparing` (`EMPLOYEE`) → `PREPARING`.
6. `GET /orders/display` → retorna o pedido contendo `orderCode`/`pickupCode`, `customerName == "Cliente Totem"` e `status == PREPARING`.
7. `POST /orders/{id}/mark-ready` (`EMPLOYEE`) → `READY`.
8. `GET /orders/display` → pedido aparece com `status == READY`.
9. `POST /orders/{id}/complete` (`EMPLOYEE`) → `COMPLETED`.
10. `GET /orders/display` → pedido deixa de aparecer na fila.

### E2E-04 — Jornada Cancelamento Polimórfico (Multa RN03 vs. Atraso RN04)
1. **Cenário A (Multa de 30% — RN03):**
   * Cria `PickupOrder` (subtotal R$ 100,00), confirma pagamento, avança para `PREPARING`.
   * Chama `POST /orders/{id}/cancel` → `200`, status `CANCELLED`, `cancellationFee == 30.00`, `payment.status == REFUNDED`, `refundedAmount == 70.00`.
2. **Cenário B (Isenção por atraso no Delivery — RN04):**
   * Cria `DeliveryOrder` (subtotal R$ 100,00 + taxa R$ 10,00), confirma pagamento, ajusta/simula `estimatedDeliveryTime` no passado, avança até `OUT_FOR_DELIVERY`.
   * Chama `POST /orders/{id}/cancel` → `200`, status `CANCELLED`, `cancellationFee == 0.00`, `payment.status == REFUNDED` com reembolso integral (100%).

### E2E-05 — Jornada Limite do Entregador + Falha e Reatribuição + Relatório
1. Cria `MAX_CONCURRENT_DELIVERIES + 1` pedidos `DeliveryOrder` pagos e avança todos até `READY`.
2. `DELIVERY_DRIVER` A chama `/assign-delivery` para os primeiros `MAX_CONCURRENT_DELIVERIES` pedidos → todos retornam `200` (`OUT_FOR_DELIVERY`).
3. `DELIVERY_DRIVER` A tenta `/assign-delivery` no pedido excedente → **`400 DeliveryLimitExceededException`** (RN05).
4. `DELIVERY_DRIVER` B tenta `/fail-delivery` em um pedido do `DELIVERY_DRIVER` A → **`403 AccessDeniedException`**.
5. `DELIVERY_DRIVER` A chama `/fail-delivery` em um dos seus pedidos → `200`, status `DELIVERY_FAILED` (libera vaga para A).
6. `DELIVERY_DRIVER` B chama `/assign-delivery` no pedido `DELIVERY_FAILED` → `200`, status volta para `OUT_FOR_DELIVERY`.
7. `CUSTOMER` dono chama `/deliver` → `200`, `COMPLETED`.
8. `GET /reports/summary` (`MANAGER`) → reflete corretamente o faturamento por canal/tipo e os contadores de entregas concluídas vs. falhas.

---

## 3. Casos de Teste por Endpoint (32 Rotas)

### 3.1 Autenticação e Usuários

#### `POST /auth/register` *(Público)*
* **TC-AUTH-01 (`201`):** Cadastra novo `Customer` com nome, e-mail, telefone e senha plaintext; retorna token `<userId>:CUSTOMER` e `loyaltyPoints == 0`.
* **TC-AUTH-02 (`400 InvalidDataException`):** Rejeita e-mail já cadastrado ou campos obrigatórios vazios/nulos.

#### `POST /auth/login` *(Público)*
* **TC-AUTH-03 (`200`):** Autentica usuário existente com senha correta; retorna token `<userId>:<ROLE>`, `name`, `role` e `loyaltyPoints` (quando cliente).
* **TC-AUTH-04 (`401`/`403`):** Rejeita senha incorreta ou e-mail não encontrado.

#### `GET /users/me` *(Logado — qualquer role)*
* **TC-AUTH-05 (`200`):** Retorna os dados atualizados do usuário autenticado pelo token.
* **TC-AUTH-06 (`401`/`403`):** Rejeita chamada sem header `Authorization` ou com formato inválido.

---

### 3.2 Cardápio (`/menu`)

#### `GET /menu` *(Público)*
* **TC-MENU-01 (`200`):** Sem query param retorna todos os `MenuItem` (disponíveis e indisponíveis).
* **TC-MENU-02 (`200`):** Com `?available=true` filtra e retorna apenas itens com `available == true`.

#### `POST /menu` *(`MANAGER`)*
* **TC-MENU-03 (`201`):** `MANAGER` cria `MenuItem` válido (`price > 0`, categoria válida).
* **TC-MENU-04 (`400 InvalidDataException`):** Rejeita `price <= 0` ou `name` vazio (validação executada no domínio).
* **TC-MENU-05 (`403 AccessDeniedException`):** Bloqueia `CUSTOMER`, `EMPLOYEE` e `DELIVERY_DRIVER`.

#### `PUT /menu/{id}` *(`MANAGER`)*
* **TC-MENU-06 (`200`):** `MANAGER` atualiza nome, descrição, preço e categoria de item existente.
* **TC-MENU-07 (`400 InvalidDataException`):** Rejeita atualização com `price <= 0`.
* **TC-MENU-08 (`403 AccessDeniedException`):** Bloqueia perfis não-`MANAGER`.
* **TC-MENU-09 (`404 ResourceNotFoundException`):** Retorna 404 para ID inexistente.

#### `PATCH /menu/{id}/availability` *(`MANAGER`)*
* **TC-MENU-10 (`200`):** `MANAGER` altera `available` para `false` e depois para `true` via `manager.toggleMenuItemAvailability(...)` (RN09).
* **TC-MENU-11 (`403 AccessDeniedException`):** Bloqueia `EMPLOYEE`, `CUSTOMER` e `DELIVERY_DRIVER`.

#### `DELETE /menu/{id}` *(`MANAGER`)*
* **TC-MENU-12 (`204`):** `MANAGER` remove item do cardápio; consulta posterior não retorna o item.
* **TC-MENU-13 (`403 AccessDeniedException`):** Bloqueia perfis não-`MANAGER`.
* **TC-MENU-14 (`404 ResourceNotFoundException`):** Retorna 404 para ID inexistente.

---

### 3.3 Mesas (`/tables`)

#### `GET /tables` *(`EMPLOYEE`, `MANAGER`)*
* **TC-TAB-01 (`200`):** `EMPLOYEE` e `MANAGER` listam mesas com `number`, `capacity` e `status` (`FREE`/`OCCUPIED`).
* **TC-TAB-02 (`403 AccessDeniedException`):** Bloqueia `CUSTOMER` e `DELIVERY_DRIVER`.

#### `POST /tables` *(`MANAGER`)*
* **TC-TAB-03 (`201`):** `MANAGER` cria mesa com número único e `capacity > 0`, nascendo `FREE`.
* **TC-TAB-04 (`400 InvalidDataException`):** Rejeita `capacity <= 0` ou número de mesa já existente.
* **TC-TAB-05 (`403 AccessDeniedException`):** Bloqueia `EMPLOYEE`, `CUSTOMER` e `DELIVERY_DRIVER`.

#### `DELETE /tables/{id}` *(`MANAGER`)*
* **TC-TAB-06 (`204`):** `MANAGER` remove mesa com status `FREE`.
* **TC-TAB-07 (`409 TableUnavailableException`):** Bloqueia remoção de mesa com status `OCCUPIED`.
* **TC-TAB-08 (`403 AccessDeniedException`):** Bloqueia perfis não-`MANAGER`.

#### `POST /tables/{id}/release` *(`EMPLOYEE`, `MANAGER`)*
* **TC-TAB-09 (`200`):** Libera mesa (`OCCUPIED` → `FREE`) quando todos os seus `TableOrder` estão `CANCELLED` ou (`COMPLETED` **e** `payment.status == CONFIRMED`).
* **TC-TAB-10 (`409 TableUnavailableException`):** Rejeita liberação quando há pedido em `CREATED`, `ACCEPTED`, `PREPARING` ou `READY`.
* **TC-TAB-11 (`409 TableUnavailableException`):** Rejeita liberação quando todos os pedidos estão `COMPLETED`, mas pelo menos um ainda tem `payment.status == PENDING`.
* **TC-TAB-12 (`403 AccessDeniedException`):** Bloqueia `CUSTOMER` e `DELIVERY_DRIVER`.

---

### 3.4 Cupons (`/coupons`)

#### `GET /coupons` *(`MANAGER`)*
* **TC-CPN-01 (`200`):** `MANAGER` lista todos os cupons.
* **TC-CPN-02 (`403 AccessDeniedException`):** Bloqueia não-`MANAGER`.

#### `GET /coupons/{code}` *(Logado — qualquer role)*
* **TC-CPN-03 (`200`):** Retorna cupom existente pelo código.
* **TC-CPN-04 (`404 ResourceNotFoundException`):** Retorna 404 para código inexistente.

#### `POST /coupons` *(`MANAGER`)*
* **TC-CPN-05 (`201`):** `MANAGER` cria cupom válido com `code`, `discountPercentage`, `minOrderValue`, `validUntil` e `maxUses`.
* **TC-CPN-06 (`400 InvalidDataException`):** Rejeita percentual $\le 0$ ou $> 100$, `maxUses <= 0`, `minOrderValue < 0` ou código duplicado.
* **TC-CPN-07 (`403 AccessDeniedException`):** Bloqueia não-`MANAGER`.

#### `PATCH /coupons/{id}/deactivate` *(`MANAGER`)*
* **TC-CPN-08 (`200`):** `MANAGER` desativa cupom (`active = false`) via `manager.deactivateCoupon(...)`.
* **TC-CPN-09 (`403 AccessDeniedException`):** Bloqueia não-`MANAGER`.

#### `DELETE /coupons/{id}` *(`MANAGER`)*
* **TC-CPN-10 (`204`):** `MANAGER` remove cupom.
* **TC-CPN-11 (`403 AccessDeniedException`):** Bloqueia não-`MANAGER`.

---

### 3.5 Pedidos — Criação, Consulta e Telão

#### `POST /orders` *(Público no canal `TOTEM`, ou `CUSTOMER`, `EMPLOYEE`, `MANAGER`)*
* **TC-ORD-01 (`201` — Delivery):** Cria `DeliveryOrder`, calcula taxa correta por `DeliveryZone` (`CENTRO`=5, `ZONA_SUL`=10, `ZONA_NORTE`=20), aceita endereço livre sem validação de número de casa, grava snapshot de `OrderItem.unitPrice` do banco.
* **TC-ORD-02 (`201` — Table):** Cria `TableOrder`, `deliveryFee == 0`, marca `Table.status = OCCUPIED`.
* **TC-ORD-03 (`201` — Pickup/Totem):** Cria `PickupOrder` sem login, gera `pickupCode`, `deliveryFee == 0`.
* **TC-ORD-04 (`201` — Cash no POS/Garçom):** Aceita `paymentMethod=CASH` quando `channel` é `POS` ou `WAITER`.
* **TC-ORD-05 (`400 InvalidPaymentException` — RN01):** Rejeita `paymentMethod=CASH` nos canais `APP` e `TOTEM`.
* **TC-ORD-06 (`409 MenuItemUnavailableException` — RN09):** Rejeita pedido contendo item com `available == false`.
* **TC-ORD-07 (`201` — Cupom válido RN08):** Aplica `CouponDiscount`, calcula `discountAmount` e `finalTotal` corretamente e incrementa `currentUses`.
* **TC-ORD-08 (`400 InvalidCouponException` — RN08):** Rejeita cupom inativo, expirado (`validUntil` no passado), esgotado (`currentUses >= maxUses`) ou com `subtotal < minOrderValue`.
* **TC-ORD-09 (`201` — Pontos válidos RN07):** Aplica `LoyaltyPointsDiscount` (R$ 1,00 por ponto), respeitando saldo e teto de 30% do subtotal, e debita pontos do `Customer`.
* **TC-ORD-10 (`400 InvalidDataException`):** Rejeita:
  * uso simultâneo de cupom e pontos no mesmo pedido;
  * lista de itens vazia ou item com `quantity <= 0`;
  * `pointsToRedeem` maior que o saldo do cliente ou excedendo 30% do subtotal;
  * `DeliveryZone` inválida/nula em `DeliveryOrder`.
* **TC-ORD-11 (`404 ResourceNotFoundException`):** Rejeita `menuItemId` ou `tableId` inexistente.
* **TC-ORD-12 (Snapshot de preço):** Após criar pedido, `MANAGER` altera preço do `MenuItem`; `GET /orders/{id}` mantém o `unitPrice` e `finalTotal` originais da compra.

#### `GET /orders` *(Logado)*
* **TC-ORD-13 (`200` — Customer):** Retorna apenas os pedidos do `CUSTOMER` autenticado.
* **TC-ORD-14 (`200` — Employee/Manager):** Retorna todos os pedidos e filtra corretamente por `?status=ACCEPTED,PREPARING`.
* **TC-ORD-15 (`200` — DeliveryDriver):** Retorna pedidos `DeliveryOrder` em `READY` / `DELIVERY_FAILED` disponíveis e os seus próprios `OUT_FOR_DELIVERY` (sem expor `TableOrder`/`PickupOrder`).

#### `GET /orders/{id}` *(Logado — dono ou staff)*
* **TC-ORD-16 (`200`):** Dono do pedido, `EMPLOYEE` ou `MANAGER` visualizam detalhes completos.
* **TC-ORD-17 (`403 AccessDeniedException`):** `CUSTOMER` A não pode consultar pedido do `CUSTOMER` B.

#### `GET /orders/display` *(Público)*
* **TC-ORD-18 (`200`):** Lista somente pedidos locais (`TableOrder` / `PickupOrder`) em `PREPARING` ou `READY`, contendo `orderCode`, `customerName` (ou `"Cliente Totem"`) e `status`. Exclui `DeliveryOrder`, `CREATED`, `ACCEPTED`, `COMPLETED` e `CANCELLED`.

---

### 3.6 Pedidos — Pagamento, Máquina de Estados e Avaliação

#### `POST /orders/{id}/accept` *(`EMPLOYEE`, `MANAGER`)*
* **TC-FSM-01 (`200`):** Transita `CREATED → ACCEPTED` sem exigir pagamento prévio (`payment.status` permanece `PENDING`).
* **TC-FSM-02 (`400 InvalidStateTransitionException`):** Rejeita se o pedido não estiver `CREATED`.
* **TC-FSM-03 (`403 AccessDeniedException`):** Bloqueia `CUSTOMER` e `DELIVERY_DRIVER`.

#### `POST /orders/{id}/confirm-payment` *(Público para `TOTEM`, `CUSTOMER` dono, `EMPLOYEE`, `MANAGER`)*
* **TC-PAY-01 (`200`):** Em pedido `CREATED`, marca `payment.status = CONFIRMED` e transita o pedido para `ACCEPTED`.
* **TC-PAY-02 (`200`):** Em `TableOrder` já em `ACCEPTED`/`PREPARING`/`READY`, marca `payment.status = CONFIRMED` preservando o status atual do pedido.
* **TC-PAY-03 (`200` — Crédito único de pontos):** Em `TableOrder` já em `COMPLETED`, marca `payment.status = CONFIRMED`, credita pontos ao cliente (se vinculado) e marca `pointsCredited = true` sem duplicar caso já creditado.
* **TC-PAY-04 (`400 InvalidPaymentException`):** Rejeita pagamento já `CONFIRMED` ou pedido `CANCELLED`.
* **TC-PAY-05 (`403 AccessDeniedException`):** Bloqueia `CUSTOMER` tentando confirmar pagamento de pedido de outro cliente.

#### `POST /orders/{id}/start-preparing` *(`EMPLOYEE`, `MANAGER`)*
* **TC-FSM-04 (`200`):** Transita `ACCEPTED → PREPARING`.
* **TC-FSM-05 (`400 InvalidStateTransitionException`):** Bloqueia salto `CREATED → PREPARING` ou transição a partir de `READY`/`COMPLETED`/`CANCELLED`.
* **TC-FSM-06 (`403 AccessDeniedException`):** Bloqueia `CUSTOMER` e `DELIVERY_DRIVER`.

#### `POST /orders/{id}/mark-ready` *(`EMPLOYEE`, `MANAGER`)*
* **TC-FSM-07 (`200`):** Transita `PREPARING → READY`.
* **TC-FSM-08 (`400 InvalidStateTransitionException`):** Bloqueia salto `ACCEPTED → READY` ou `CREATED → READY`.
* **TC-FSM-09 (`403 AccessDeniedException`):** Bloqueia `CUSTOMER` e `DELIVERY_DRIVER`.

#### `POST /orders/{id}/complete` *(`EMPLOYEE`, `MANAGER`)*
* **TC-FSM-10 (`200`):** Em `TableOrder` ou `PickupOrder` no status `READY`, transita para `COMPLETED` (e credita pontos se `payment.status == CONFIRMED` e `!pointsCredited`).
* **TC-FSM-11 (`400 InvalidStateTransitionException`):** Bloqueia `/complete` em `DeliveryOrder` (deve passar por `OUT_FOR_DELIVERY` e `/deliver`) ou em pedido não `READY`.
* **TC-FSM-12 (`403 AccessDeniedException`):** Bloqueia `CUSTOMER` e `DELIVERY_DRIVER`.

#### `POST /orders/{id}/assign-delivery` *(`DELIVERY_DRIVER`)*
* **TC-DEL-01 (`200`):** Atribui `DeliveryOrder` em `READY` ou `DELIVERY_FAILED` ao entregador e transita para `OUT_FOR_DELIVERY`.
* **TC-DEL-02 (`400 DeliveryLimitExceededException` — RN05):** Bloqueia se o entregador já atingiu `MAX_CONCURRENT_DELIVERIES` entregas ativas.
* **TC-DEL-03 (`400 InvalidStateTransitionException`):** Bloqueia se pedido for `TableOrder`/`PickupOrder` ou não estiver `READY`/`DELIVERY_FAILED`.
* **TC-DEL-04 (`403 AccessDeniedException`):** Bloqueia `CUSTOMER`, `EMPLOYEE` e `MANAGER`.

#### `POST /orders/{id}/deliver` *(`CUSTOMER` dono, `MANAGER`)*
* **TC-DEL-05 (`200`):** Transita `OUT_FOR_DELIVERY → COMPLETED`, libera vaga do entregador e credita pontos ao cliente.
* **TC-DEL-06 (`403 AccessDeniedException`):** Bloqueia `DELIVERY_DRIVER` (mesmo sendo o entregador do pedido), `EMPLOYEE` ou outro `CUSTOMER`.
* **TC-DEL-07 (`400 InvalidStateTransitionException`):** Bloqueia se pedido não estiver `OUT_FOR_DELIVERY`.

#### `POST /orders/{id}/fail-delivery` *(`DELIVERY_DRIVER` dono)*
* **TC-DEL-08 (`200`):** Entregador atribuído transita `OUT_FOR_DELIVERY → DELIVERY_FAILED` e libera sua vaga ativa.
* **TC-DEL-09 (`403 AccessDeniedException`):** Bloqueia outro `DELIVERY_DRIVER`, `CUSTOMER` ou `EMPLOYEE`.
* **TC-DEL-10 (`400 InvalidStateTransitionException`):** Bloqueia se pedido não estiver `OUT_FOR_DELIVERY`.

#### `POST /orders/{id}/cancel` *(`CUSTOMER` dono, `EMPLOYEE`, `MANAGER`)*
* **TC-CAN-01 (`200` — Antes do preparo):** Cancelar em `CREATED` ou `ACCEPTED` gera `cancellationFee == 0` e estorno integral se pago.
* **TC-CAN-02 (`200` — Em preparo, RN03):** Cancelar em `PREPARING` aplica multa de 30% sobre o subtotal e estorna 70% se pago.
* **TC-CAN-03 (`200` — Delivery atrasado, RN04):** Cancelar `DeliveryOrder` após `estimatedDeliveryTime` zera a multa e garante estorno de 100%.
* **TC-CAN-04 (`400 InvalidStateTransitionException`):** Bloqueia cancelamento de pedido já `COMPLETED` ou já `CANCELLED`.
* **TC-CAN-05 (`403 AccessDeniedException`):** Bloqueia `CUSTOMER` tentando cancelar pedido de outro cliente e bloqueia `DELIVERY_DRIVER`.

#### `POST /orders/{id}/review` *(`CUSTOMER` dono)*
* **TC-REV-01 (`201`):** Cria `Review` quando pedido está `COMPLETED`, ainda não foi avaliado e `1 <= rating <= 5` (RN06).
* **TC-REV-02 (`400 ReviewNotAllowedException`):** Bloqueia avaliação em pedido não `COMPLETED` (`CREATED`, `PREPARING`, `OUT_FOR_DELIVERY`, `CANCELLED`).
* **TC-REV-03 (`400 ReviewNotAllowedException`):** Bloqueia 2ª avaliação no mesmo pedido.
* **TC-REV-04 (`400 InvalidDataException`):** Bloqueia `rating < 1` ou `rating > 5`.
* **TC-REV-05 (`403 AccessDeniedException`):** Bloqueia outro `CUSTOMER` ou perfis internos.

---

### 3.7 Relatórios (`/reports`)

#### `GET /reports/summary` *(`MANAGER`)*
* **TC-REP-01 (`200`):** Agrega faturamento total por `OrderChannel` e `OrderType`, além da contagem exata de entregas `COMPLETED` vs `DELIVERY_FAILED`.
* **TC-REP-02 (`403 AccessDeniedException`):** Bloqueia `CUSTOMER`, `EMPLOYEE` e `DELIVERY_DRIVER`.