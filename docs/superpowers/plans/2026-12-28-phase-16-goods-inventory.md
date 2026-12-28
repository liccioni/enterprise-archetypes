# Phase 16: Goods inventory Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Show the goods inventory archetype through the Spring app, tied to the order flow, with the stock step wired either directly or through Spring events, chosen at startup.

**Architecture:** App-level only. A `StockController` over the existing `JpaInventory`; an `OrderStock` service that applies each order event to stock; two wirings that call it (`direct` from `OrderController`, `events` via an `OrderEventProcessed` application event and a listener), selected by `archetypes.inventory.wiring`; a seeding runner; back-office cards; a Cucumber journey.

**Tech Stack:** Java 25, Spring Boot 4.2.1, JPA/Flyway on H2, React 19 + Mantine 9.9.1 + TanStack Query, Vitest + MSW, Cucumber.

**Spec:** `docs/superpowers/specs/2026-12-28-goods-inventory-design.md`

## Global Constraints

- No change to `archetypes/` (the library). Prefer no new Flyway migration.
- Stock-tracked = the product type has an `InventoryEntry`; untracked products' orders behave exactly as today (the existing `widget-sale.feature` must pass unchanged).
- Property `archetypes.inventory.wiring` with values `direct` (default) and `events`; both must behave identically.
- Serial numbers: `<productId>-<4-digit sequence>`, continuing the product's highest existing number (seed: `WIDGET-1-0001` … `WIDGET-1-0020`).
- Restock rule `cover < reorderLevel`, `cover` = available + on order supplied by the app as a caller fact; seed `reorderLevel = 25`. Cancellation rule `NOT paid`, `paid` supplied by the app.
- Refusals are `RuleViolationException` (409 via `ApiErrors`): despatch while waiting ("waiting for stock"), partial despatch of a stock-tracked line, cancel forbidden by the policy, close while stock is held ("despatch or cancel it first"), tracking a product twice.
- Every API path literal in the web app lives in `example-web/src/api/*.ts`; `DemoPageTest` checks that set.
- Every task leaves `./gradlew build` green, including the JaCoCo floors (Spring 0.99 line / 0.98 branch; e2e 0.46 / 0.29).
- Conventional Commits.

## Review Focus

- An order with two lines of the same stock-tracked product: one reservation numbered with the sum, not two.
- A sales order mixing a tracked and an untracked product: only the tracked line reserves; the untracked line may still be despatched in parts.
- A stock step refused after the order manager processed the event: the order's status and events are unchanged afterwards (rollback), in both wirings.
- Receiving a purchase order while a sales order waits: the waiting order becomes reserved in the same request.
- Re-opening the app (runner) with existing serials: new stock continues the sequence instead of colliding.

---

### Task 1: Inventory and stock API

**Files:**
- Create: `example-spring/src/main/java/dev/archetypes/example/spring/web/StockController.java`, `.../web/StockView.java`, `.../web/NewInventory.java`, `.../web/NewStock.java`, `.../inventory/SerialNumbers.java`
- Test: `example-spring/src/test/java/dev/archetypes/example/spring/web/StockApiTest.java`, `.../inventory/SerialNumbersTest.java`

**Interfaces:**
- Consumes: `Inventory` (`JpaInventory` bean), `ProductCatalog`, `OrderManager`, `RuleParser.parse(name, condition)`, `Facts.fromJson(node, contextName)`.
- Produces:
  - `PUT /api/products/{id}/inventory` body `NewInventory(NewRuleText availability, NewRuleText cancellation, NewRuleText restock, JsonNode restockContext)` (all nullable) → 201 with `StockView`; 404 unknown product; 409 already tracked.
  - `GET /api/products/{id}/stock` → `StockView(boolean tracked, int available, int reserved, int onOrder, boolean needsRestock, Integer reorderLevel, List<Instance> instances, List<Waiting> waitingList)` with `Instance(String serial, String status)` and `Waiting(String requestId, String requester, int number, Instant received)`; untracked → `tracked=false`, zeros, empty lists.
  - `POST /api/products/{id}/stock` body `NewStock(int count)` (1–1000) → `StockView`; 404 unknown product or untracked.
  - `SerialNumbers.next(String productId, Collection<SerialNumber> existing, int count): List<SerialNumber>`.
  - `StockView.of(...)` computes `needsRestock` by passing caller fact `cover` (= available + quantityOnOrder) to `Inventory.needsRestock`; `reorderLevel` read from the restock context's `reorderLevel` when present.

- [ ] **Step 1: Write the failing tests**
  - `SerialNumbersTest`: `next("WIDGET-1", [], 3)` → `WIDGET-1-0001..0003`; `next("WIDGET-1", [WIDGET-1-0019, WIDGET-1-0002, OTHER-0050], 2)` → `WIDGET-1-0020, WIDGET-1-0021`.
  - `StockApiTest` (MockMvc, the `CaseApiTest` style): untracked product → `tracked=false`; PUT inventory with restock `cover < reorderLevel` and context `{"reorderLevel": 25}` → 201, `tracked=true`, `reorderLevel=25`; PUT again → 409; POST stock `{"count": 20}` → `available=20`, 20 instances `AVAILABLE`, serials `WIDGET-1-0001`…; `needsRestock` true at 20 with nothing on order, false after adding 10 more (30 ≥ 25); POST stock on untracked → 404; count 0 → 400; unknown product → 404.

- [ ] **Step 2: Run** `./gradlew :example-spring:test --tests '*StockApiTest' --tests '*SerialNumbersTest'` — Expected: FAIL (classes missing).
- [ ] **Step 3: Implement** the controller, views and `SerialNumbers`. New instances are `ProductInstance`s of the catalog's product type, added at `Instant.now()`.
- [ ] **Step 4: Run** the same command — Expected: PASS.
- [ ] **Step 5: Commit** `feat: inventory and stock API`

### Task 2: OrderStock with the direct wiring, and purchase order receipt

**Files:**
- Create: `.../inventory/OrderStock.java`, `.../web/OrderStockView.java`
- Modify: `.../web/OrderController.java`, `.../web/NewOrderEvent.java` (add `RECEIPT`), `.../web/OrderView.java` (add `stock`)
- Test: `example-spring/src/test/java/dev/archetypes/example/spring/web/OrderStockApiTest.java`

**Interfaces:**
- Consumes: Task 1's endpoints (tests use PUT inventory + POST stock to set up), `Inventory`, `OrderManager`.
- Produces:
  - `OrderStock` (`@Component`, `@Transactional`): `void orderAdded(Order order, Instant at)` (registers a purchase order with ≥1 tracked line) and `void eventProcessed(Order before, Order after, OrderEvent event, Instant at)` applying the Behaviour section of the spec: OPEN (sales) reserve per tracked product, reservation id `"<orderId>:<productId>"`; DESPATCH fulfil (refuse while waiting or on a partial tracked line); CANCEL cancel with context `paid`; CLOSE refuse while held; RECEIPT add `n` instances per tracked line via `SerialNumbers`.
  - `OrderController` processes the event and calls `OrderStock` in one transaction (annotate the handler `@Transactional`, or move both calls into a `@Transactional` method of a small service); a `RuleViolationException` from the stock step rolls the order event back.
  - `NewOrderEvent` `RECEIPT` → the library `ReceiptEvent` for every outstanding line in full, `Authorization.NONE`, generated delivery id.
  - `OrderView.stock`: `List<OrderStockView(String product, String state, List<String> serials, Integer waitingPosition)>` with `state` one of `RESERVED`, `WAITING`, `FULFILLED`, `CANCELLED`; empty for purchase orders and untracked products. `FULFILLED` is derived from the order's despatch events.

- [ ] **Step 1: Write the failing tests** (`OrderStockApiTest`, all with WIDGET-1 tracked and 20 in stock unless stated)
  - opening a sales order for 6 → `stock[0].state=RESERVED`, 6 serials; product stock `available=14, reserved=6`
  - two lines of WIDGET-1 (4 + 2) → one reservation of 6
  - an untracked product on the same order is ignored, and can be despatched in parts
  - ordering 25 → `WAITING`, `waitingPosition=1`; despatch → 409 "waiting for stock", and GET order shows status still OPEN with no despatch event
  - despatching all tracked lines → `FULFILLED`; stock `available=14, reserved=0`, instances gone
  - partial despatch of a tracked line → 409, nothing changes
  - cancel before payment → `CANCELLED`, stock back to 20; cancel after ACCEPT_PAYMENT (cancellation rule `NOT paid`) → 409
  - close while reserved → 409 "despatch or cancel it first"
  - purchase order for 10 WIDGET-1, opened → product `onOrder=10`; RECEIPT → `onOrder=0`, `available` +10 with serials continuing the sequence; a waiting sales order becomes `RESERVED` in the same request
  - orders for untracked products only: the existing behaviour (no `stock` entries, every event as before)

- [ ] **Step 2: Run** `./gradlew :example-spring:test --tests '*OrderStockApiTest'` — Expected: FAIL.
- [ ] **Step 3: Implement** `OrderStock`, the controller wiring, `RECEIPT` and the view.
- [ ] **Step 4: Run** `./gradlew :example-spring:test` — Expected: PASS (existing order tests unchanged).
- [ ] **Step 5: Commit** `feat: orders reserve, deliver and receive stock`

### Task 3: The events wiring and the startup switch

**Files:**
- Create: `.../inventory/OrderEventProcessed.java` (record), `.../inventory/StockWiring.java` (enum `DIRECT`, `EVENTS` + property binding), `.../inventory/OrderStockListener.java`
- Modify: `.../web/OrderController.java`, `.../web/AboutController.java`, `example-spring/src/main/resources/application.yml` (document `archetypes.inventory.wiring: direct`)
- Test: `OrderStockApiTest` (run in both wirings), `AboutControllerTest`

**Interfaces:**
- Produces: `record OrderEventProcessed(Order before, Order after, OrderEvent event, Instant at)` and an "order added" counterpart (or one record with a nullable event); `OrderController` either calls `OrderStock` (direct) or publishes the event (events) through one seam (e.g. an `OrderStockTrigger` bean chosen by `@ConditionalOnProperty`); the listener is a synchronous `@EventListener` (not `@TransactionalEventListener`) so it runs inside the controller's transaction. `About` gains `String inventoryWiring` (`"direct"` / `"events"`).

- [ ] **Step 1: Write the failing tests**
  - Make `OrderStockApiTest` abstract with two nested/concrete subclasses, `@SpringBootTest(properties = "archetypes.inventory.wiring=direct")` and `=events`; every Task 2 test runs in both.
  - Add a test in the events subclass asserting an `OrderEventProcessed` was published (`@RecordApplicationEvents`) and in the direct subclass that none was.
  - `AboutControllerTest`: `/api/about` has `inventoryWiring` `direct` by default, `events` with the property set.
  - An unknown value (`archetypes.inventory.wiring=sideways`) fails startup (context test expecting failure).
- [ ] **Step 2: Run** `./gradlew :example-spring:test --tests '*OrderStockApiTest*' --tests '*AboutControllerTest'` — Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew :example-spring:test` — Expected: PASS.
- [ ] **Step 5: Commit** `feat: choose the stock wiring at startup and show it in about`

### Task 4: Demo stock

**Files:**
- Create: `example-spring/src/main/java/dev/archetypes/example/spring/InventoryRunner.java`
- Test: `example-spring/src/test/java/dev/archetypes/example/spring/InventoryRunnerTest.java`

**Interfaces:**
- Consumes: Task 1's `SerialNumbers`, `OrderStock.orderAdded`, the order manager.
- Produces: `@Order(4)`, gated by `WidgetSaleRunner.ENABLED`. Seeds the WIDGET-1 entry (cancellation `NOT paid`; restock `cover < reorderLevel`, `reorderLevel=25`), 20 instances `WIDGET-1-0001..0020`, a supplier organization (name: "Northern Widget Works"), and an OPEN purchase order from it to Acme for 10 WIDGET-1, all stamped with the runner's start time.

- [ ] **Step 1: Write the failing test** `InventoryRunnerTest`: after startup, WIDGET-1 stock `available=20, onOrder=10, needsRestock=false`, serials `WIDGET-1-0001..0020`; the purchase order is OPEN; the existing seeded sales order (Bob's, closed) has no `stock` entries. Fix any existing runner tests whose counts change (orders list, parties list).
- [ ] **Step 2: Run** `./gradlew :example-spring:test --tests '*InventoryRunnerTest'` — Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./gradlew :example-spring:test` — Expected: PASS.
- [ ] **Step 5: Commit** `feat: demo stock and an open purchase order`

### Task 5: Back office

**Files:**
- Create: `example-web/src/api/stock.ts`, `example-web/src/products/StockCard.tsx` (+ test), `example-web/src/orders/OrderStockPanel.tsx` (+ test)
- Modify: `example-web/src/api/types.ts`, `example-web/src/products/ProductPage.tsx`, `example-web/src/orders/OrderPage.tsx` (+ test), `example-web/src/components/About.tsx` (+ test), `example-web/src/overview/OverviewPage.tsx` (+ test), `example-spring/src/test/java/dev/archetypes/example/spring/web/DemoPageTest.java` (path set)

**Interfaces:**
- Consumes: Tasks 1–3's JSON shapes.
- Produces: `getStock(id)`, `addStock(id, count)` in `stock.ts` (path literals `/api/products/{id}/stock`); types `StockView`, `OrderStockView`; `About.inventoryWiring`.

Copy (exact): Stock card title "Stock"; counts "Available N · Reserved N · On order N"; warning "Needs restock: available + on order is below the reorder level (25)"; button "Add stock"; section "Waiting list"; order panel states "Reserved: …", "On the waiting list (Nth)", "Delivered", "Released"; despatch disabled hint "Waiting for stock"; purchase order button "Receive"; footer `· stock wiring: direct`; Overview tile "Needs restock" (count of products needing restock, only rendered when > 0). The Overview needs the stock of tracked products: use `GET /api/products` then `getStock` per product, or add nothing server-side and accept N requests (builder's call; there is one product in the demo).

- [ ] **Step 1: Write the failing tests** (MSW): Stock card shows the counts, the warning only when `needsRestock`, adds stock and refreshes; hidden when `tracked=false`. Order panel shows serials / waiting position; Despatch disabled with "Waiting for stock" while waiting; "Receive" on an open purchase order sends `{"type":"RECEIPT"}`. Footer shows the wiring. Overview shows "Needs restock" only when a product needs it. DemoPageTest path set gains `/api/products/` stock paths if its matcher needs it.
- [ ] **Step 2: Run** `cd example-web && npx vitest run` — Expected: FAIL.
- [ ] **Step 3: Implement**, reusing `PageHeader`, `Card withBorder`, `ProblemAlert` and the existing order event mutation.
- [ ] **Step 4: Run** `./gradlew build` — Expected: BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** `feat: stock in the back office`

### Task 6: Journey and docs

**Files:**
- Create: `example-e2e/src/test/resources/features/journey/stock.feature`
- Modify: `ROADMAP.md` (Phase 16 section, Status), `README.md` only if it lists the API

**Interfaces:**
- Consumes: the generic steps (`I POST to … with:`, `I GET …`, `the response JSON has:`, `I remember the response JSON at … as …`).

- [ ] **Step 1: Write the feature**: Background lists WIDGET-1 (as `widget-sale.feature` does), tracks it with the restock rule and `reorderLevel` 25, adds 20 stock, and creates Acme and Bob. Scenarios: (1) Bob orders 6 and opens it → reserved, stock 14/6, needs restock; (2) Bob orders 25 → waiting, despatch 409 "waiting for stock"; a purchase order for 10 is opened and received → the sales order is reserved; despatch → delivered; (3) cancel before payment releases stock, cancel after payment is 409; (4) close while reserved is 409.
- [ ] **Step 2: Run** `./gradlew :example-e2e:test` — Expected: PASS, and the e2e JaCoCo floors hold.
- [ ] **Step 3: Update ROADMAP.md** with a Phase 16 section in the style of Phase 15 and the Status lines.
- [ ] **Step 4: Run** `./gradlew build` — Expected: BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** `feat: stock journey and docs`
