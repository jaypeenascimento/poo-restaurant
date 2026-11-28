# AGENTS.md — Diretrizes, Guardrails e Regras Inegociáveis do Projeto

Este arquivo fornece o contexto obrigatório para **qualquer agente de IA ou desenvolvedor** que trabalhar neste repositório (Projeto da disciplina Linguagem de Programação II — POO). Leia todas as restrições abaixo antes de gerar ou alterar qualquer código.

---

## 1. Regras Inegociáveis do Edital (Avaliação de POO)

Estas regras impactam diretamente a nota. **Nunca as viole:**

1. **Idioma do código:** 100% do código-fonte (pacotes, classes, atributos, métodos, enums, exceções, tabelas, endpoints HTTP e payloads JSON) deve ser escrito em **inglês**. Apenas textos de interface para o usuário final e a documentação (`README.md`) ficam em português.
2. **Proibido `@Data` e `@Setter` nas entidades de domínio:**
   * **NUNCA** coloque `@Data` ou `@Setter` do Lombok em classes dentro de `domain/model/`.
   * Todas as entidades devem manter encapsulamento real: alterações de estado, pontuação, disponibilidade ou pagamento só podem ocorrer por meio de métodos de domínio (ex: `order.transitionTo(...)`, `payment.confirm()`, `table.release(...)`, `customer.redeemPoints(...)`).
   * Construtores protegidos sem argumentos (`protected Entity() {}`) são permitidos apenas por exigência do JPA.
3. **Sem subclasses vazias:** Toda subclasse (`Customer`, `Employee`, `Manager`, `DeliveryDriver`, `DeliveryOrder`, `TableOrder`, `PickupOrder`) **deve** possuir atributos e/ou métodos de negócio próprios.
   * Em especial, garanta que `TableOrder` declare explicitamente `private Table table;`.
   * Em `DeliveryDriver`, `MAX_CONCURRENT_DELIVERIES` deve ser uma **constante estática compartilhada** (`public static final int MAX_CONCURRENT_DELIVERIES = 3;`).
4. **Polimorfismo próprio ligado a regras de negócio:**
   * **Polimorfismo 1 (`Order`):** `calculateDeliveryFee()`, `calculateCancellationFee(LocalDateTime now)` e `validateTransition(OrderStatus nextStatus)` devem ser implementados polimorficamente em `DeliveryOrder`, `TableOrder` e `PickupOrder`.
   * **Polimorfismo 2 (`DiscountStrategy`):** interface própria implementada por `CouponDiscount` e `LoyaltyPointsDiscount`, consumida por `order.applyDiscount(DiscountStrategy)`.
   * Heranças/interfaces de frameworks (ex: `JpaRepository`, `RuntimeException`) não contam para os requisitos do edital.
5. **Serviços finos, domínio rico:**
   * A lógica de negócio (validações de transição, cálculo de multa/estorno, validação de cupom, resgate de pontos, regra de fechamento de mesa, restrição de pagamento por canal) **deve residir nas classes do pacote `domain/`**, e não espalhada em `if/else` nos `services` ou `controllers`.
   * Os `services` apenas buscam entidades nos repositórios, invocam os métodos de domínio e persistem o resultado.
6. **Validações de dados dentro do domínio:**
   * Não dependa exclusivamente de `@Valid` / Bean Validation nos DTOs. Regras como `quantity <= 0`, `price <= 0`, `rating < 1 || rating > 5` e saldo insuficiente de pontos devem ser validadas nos construtores/métodos do domínio lançando `InvalidDataException`.
7. **PROIBIDO implementar locks de concorrência (`@Version`, `synchronized`, `PESSIMISTIC_WRITE`):**
   * **NÃO** adicione `@Version` nem qualquer controle de concorrência otimista/pessimista nas entidades ou repositórios.
   * As 5 Situações de Risco documentadas no `README.md` (Tópico k do edital) analisam essas brechas reais no código atual e propõem os locks como mitigação futura.

---

## 2. Regras de Persistência e Seed

* **Banco de Dados:** **PostgreSQL 16** via Docker Compose no ambiente de desenvolvimento e execução real (`jdbc:postgresql://...` configurável via variáveis de ambiente com defaults locais em `localhost:5432`) com:
  ```properties
  spring.jpa.hibernate.ddl-auto=update
  ```
  * **Nunca** use `create-drop` no `application.properties` principal — o edital exige que os dados persistam no volume do PostgreSQL e sejam recarregados ao reiniciar a aplicação.
  * Use **H2 em memória** (`MODE=PostgreSQL`, `ddl-auto=create-drop`, `<scope>test</scope>`) exclusivamente em `src/test/resources/application-test.properties`.
* **Seed Idempotente (`DataInitializer`):**
  * Só insira dados iniciais quando o banco estiver vazio (`if (userRepository.count() == 0)`).
  * O seed inicial deve criar pelo menos:
    * 1 `MANAGER`, 1 `EMPLOYEE`, 2 `DELIVERY_DRIVER` (para testar falha e reatribuição) e 1 `CUSTOMER`.
    * 5 `Table` (`FREE`).
    * 8 `MenuItem` variados (entre disponíveis e categorias distintas).
    * 2 `Coupon` válidos.
* **Single Table Inheritance (STI):**
  * `User` (`@Inheritance(strategy = InheritanceType.SINGLE_TABLE)`, discriminador `role`).
  * `Order` (`@Inheritance(strategy = InheritanceType.SINGLE_TABLE)`, discriminador `order_type`).
* **Persistência de `DiscountStrategy`:**
  * Não crie tabela para `DiscountStrategy`. Salve na tabela `orders` apenas: `discount_type`, `discount_amount`, `coupon_id` (FK opcional) e `points_redeemed`.
* **Endereços e Zonas:**
  * `DeliveryZone` é um `Enum` com taxas fixas (`CENTRO = 5.0`, `ZONA_SUL = 10.0`, `ZONA_NORTE = 20.0`).
  * `deliveryAddress` é texto livre sem validação de número de casa.
* **Crédito único de pontos de fidelidade:**
  * Mantenha `private boolean pointsCredited = false;` em `Order`.
  * Credite pontos (`1 ponto` a cada `R$ 10,00` gastos) **uma única vez**, no momento em que o pedido estiver simultaneamente `COMPLETED` e com `payment.status == CONFIRMED` (cobrindo tanto pagamento antecipado quanto `TableOrder` pago no final).
  * No resgate: `1 ponto = R$ 1,00`, limitado a `30%` do subtotal, sem expiração, e sem acumular com cupom no mesmo pedido.

---

## 3. Autenticação Simplificada e Autorização Opt-in

* **Senhas:** Armazenadas em **plaintext** (simplificação intencional de escopo; não usar BCrypt nem Spring Security).
* **Token:** Formato simples sem assinatura criptográfica e sem expiração:
  ```text
  Authorization: Bearer <userId>:<ROLE>
  ```
* **Autorização Opt-in (`@RequireRoles` + `AuthInterceptor`):**
  * Crie uma anotação `@RequireRoles(UserRole[] value)`.
  * Se um método de Controller **não** tiver `@RequireRoles`, a rota é pública.
  * Se tiver `@RequireRoles`, o `AuthInterceptor` lê o header `Authorization`, valida a role e injeta `userId` e `userRole` nos atributos da requisição. Se não autorizado, lança `AccessDeniedException` (HTTP `403`).
* **Checagem de Propriedade (Caller Ownership):**
  * Em rotas compartilhadas (`GET /orders/{id}`, `/confirm-payment`, `/deliver`, `/fail-delivery`, `/cancel`, `/review`), o serviço deve validar se o `CUSTOMER` ou `DELIVERY_DRIVER` autenticado é o dono do pedido/entrega. Caso contrário, lança `AccessDeniedException` (`403`).
  * **Regra crítica:** `POST /orders/{id}/deliver` só pode ser executado pelo **`CUSTOMER` dono** ou **`MANAGER`** — nunca pelo `DELIVERY_DRIVER`.

---

## 4. Máquina de Estados e Exceções Obrigatórias

### Pontos de Atenção da Máquina de Estados (`Order`)
* `CREATED → ACCEPTED` possui **dois caminhos válidos**:
  1. Com pagamento via `POST /orders/{id}/confirm-payment`.
  2. **Sem pagamento prévio** via `POST /orders/{id}/accept` (`EMPLOYEE`/`MANAGER`, fluxo Mesa/POS).
* `Table.release(List<TableOrder> orders)` só muda a mesa para `FREE` se **todos** os pedidos vinculados estiverem `CANCELLED` ou (`COMPLETED` **e** `payment.status == CONFIRMED`).
* `PickupOrder` e `TableOrder` finalizam via `POST /orders/{id}/complete` (`READY → COMPLETED`). `DeliveryOrder` **não** pode usar `/complete`; deve ir de `READY → OUT_FOR_DELIVERY → COMPLETED` (via `/assign-delivery` e `/deliver`).

### Mapeamento Global de Exceções (`GlobalExceptionHandler`)
Todas as 10 exceções abaixo devem estar em `domain/exception/` e retornar JSON `{ "error": "<SimpleClassName>", "message": "<detail>" }`:

| Exceção | HTTP Status |
| :--- | :--- |
| `InvalidDataException` | `400 Bad Request` |
| `InvalidPaymentException` | `400 Bad Request` |
| `InvalidCouponException` | `400 Bad Request` |
| `InvalidStateTransitionException` | `400 Bad Request` |
| `ReviewNotAllowedException` | `400 Bad Request` |
| `DeliveryLimitExceededException` | `400 Bad Request` |
| `AccessDeniedException` | `403 Forbidden` |
| `ResourceNotFoundException` | `404 Not Found` |
| `MenuItemUnavailableException` | `409 Conflict` |
| `TableUnavailableException` | `409 Conflict` |

---

## 5. Guardrails de Front-end e Deploy

* **Projeto único:** Um único app React + Vite + Tailwind com 7 rotas (`/app`, `/totem`, `/display`, `/kitchen`, `/pos`, `/driver`, `/admin`).
* **Configuração de API:** Ler sempre `import.meta.env.VITE_API_URL` (nunca hardcode de `localhost` ou IP do homelab no código).
* **UX obrigatória de pagamento:** No `/app` e no `/totem`, após `POST /orders` retornar `201`, redirecionar automaticamente para a tela de **Confirmar Pagamento** (botão único chamando `POST /orders/{id}/confirm-payment`).
* **Telão (`/display`):** Polling a cada `5000ms` em `GET /orders/display`, exibindo explicitamente **`orderCode`**, **`customerName`** (ou `"Cliente Totem"`) e **`status`** em duas colunas (**Em Preparo** e **Prontos para Retirada**).
* **Cozinha (`/kitchen`):** Polling a cada `5000ms`, interface limpa sem formulários de cadastro de pedido.
* **Docker Compose portátil:**
  * Deve rodar tanto no homelab quanto 100% local (`localhost`) apenas trocando `.env`.
  * Manter volume persistente `pgdata` no container `postgres` (`postgres:16-alpine`) para o banco PostgreSQL sobreviver a restarts.
  * Configurar CORS global no Spring Boot liberando a origem do front-end.

---

## 6. Como Rodar o Projeto, Modo de Desenvolvimento e Testes

Estrutura do monorepo na raiz:
* `/backend` — API Java 21 + Spring Boot 3 (inclui Maven Wrapper `./mvnw`).
* `/frontend` — SPA React + Vite + TypeScript + Tailwind CSS.
* `docker-compose.yml` + `.env.example` — Orquestração de `postgres`, `backend` e `frontend`.

### 6.1 Subir a Stack Completa (Docker Compose — Local ou Homelab)
```bash
cp .env.example .env
docker compose up --build
```
* **Front-end (Hub `/` + 7 rotas):** `http://localhost:5173`
* **Back-end (`/health`):** `http://localhost:8080/health`
* **PostgreSQL 16:** `localhost:5432` (dados persistidos no volume `pgdata`)
* Para rodar em servidor/homelab, basta alterar `VITE_API_URL=http://<IP_OU_DOMINIO>:8080` no `.env` antes do `docker compose up --build`.

### 6.2 Modo de Desenvolvimento (Hot Reload Local + Banco no Docker)
1. **Subir apenas o banco PostgreSQL:**
   ```bash
   cp .env.example .env
   docker compose up -d postgres
   ```
2. **Rodar o Back-end localmente (`/backend`):**
   ```bash
   cd backend
   ./mvnw spring-boot:run
   ```
3. **Rodar o Front-end com Vite HMR (`/frontend`):**
   ```bash
   cd frontend
   npm install
   npm run dev
   ```

### 6.3 Execução de Testes e Validação de Build
* **Testes de integração do Back-end (usa H2 em memória automaticamente via `@ActiveProfiles("test")`, não exige Docker rodando):**
  ```bash
  cd backend && ./mvnw test
  ```
  *(Caso tenha o Maven instalado globalmente, `mvn test` também funciona.)*
* **Checagem de tipos TypeScript e build de produção do Front-end:**
  ```bash
  cd frontend && npm run build
  ```

---

## 7. Fluxo de Verificação (Test Harness) e Processo da Equipe

* **Loop de validação para agentes (Back-end):**
  1. Consulte `test_spec.md` antes de implementar ou alterar endpoints.
  2. Rode `cd backend && ./mvnw test` após cada alteração.
  3. **Não considere a tarefa pronta** até que 100% dos testes de integração estejam passando sem `@Disabled` nos testes da sua frente.
* **Loop de validação para agentes (Front-end):**
  1. Rode `cd frontend && npm run build` após cada alteração para garantir zero erros de TypeScript/Vite.
* **Checklist de Entrega (Time Humano):**
  * Garantir commits distribuídos entre os **4 integrantes** no repositório Git.
  * Inserir no topo do `README.md`: nomes, matrículas, link do repositório e instruções claras de execução.
  * Incluir no `README.md`: Diagrama UML completo, lista das 5 regras não implementadas e as 5 Situações de Risco (Tópico k).
  * Validar o reinício completo do servidor (`docker compose restart`) antes da apresentação para provar a persistência em disco.
  * Enviar o `.zip` do projeto no SIGAA por apenas 1 integrante e confirmar o horário na planilha da turma.