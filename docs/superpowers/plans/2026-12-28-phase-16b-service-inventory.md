# Phase 16b: Service inventory Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Show service inventory and capacity management (§8.6–8.7) through the Spring app: bookable slots, a capacity manager that holds slots back, and orders that book slots through Phase 16's `OrderStock`.

**Architecture:** App-level only. A `ServiceController` over the existing `JpaInventory` service methods; a `TwoWeeksAhead` `CapacityManager` bean; `OrderStock` extended to report booked slots and map reservations back to orders; a `ServiceRunner` seed; a Slots card and a Track-as-a-service form; a Cucumber journey.

**Tech Stack:** Java 25, Spring Boot 4.2.1, JPA/Flyway on H2, React 19 + Mantine 9.9.1 + TanStack Query, Vitest + MSW, Cucumber.

**Spec:** `docs/superpowers/specs/2026-12-28-service-inventory-design.md`

## Global Constraints

- No change to `archetypes/`. One new Flyway migration only: `V11__order_stock_request_order.sql` (adds `order_id varchar(100)` to `order_stock_request`).
- Goods behaviour unchanged: `OrderStockApiTest` (both wirings), `StockApiTest` and `stock.feature` pass unmodified.
- Capacity manager bean name `twoWeeksAhead`; releases a slot when `scheduledStart − at ≤ 14 days`; description "Puts a slot on sale 14 days before it starts".
- Slot serials `<productId>-%04d`, continuing `serial_number_high_water`.
- Slot request bounds: count 1–200, minutes 1–1440, everyMinutes ≥ minutes (default minutes). Listing window default now → now + 28 days.
- Every view uses one `Instant now` per request for on-sale decisions.
- Refusals: 409 tracking twice (either kind), 409 goods endpoints on a service ("is a service: schedule slots instead"), 409 illegal slot step (library §7.26), 400 unknown capacity manager, 400 slot outside the period of operation, 404 unknown/untracked product or serial.
- Every API path literal in the web app lives in `example-web/src/api/*.ts` (`DemoPageTest`).
- Every task leaves `./gradlew build` green with JaCoCo floors (Spring 0.99 line / 0.98 branch). Prefer if/else to enum switches where a switch adds an unreachable default branch.
- Conventional Commits.

## Review Focus

- A slot rescheduled from inside the 14-day horizon to beyond it while unbooked: it moves from "on sale" to "held back" in the list and the stock counts at once.
- A booked slot that is cancelled (slot event CANCEL): the order's stock panel must not claim it as still booked on a live slot; the reservation stays (library behaviour) and the panel shows the slot's status.
- Scheduling slots for a product tracked as goods: 409, nothing added.
- An order for 2 × service when only 1 slot is on sale but 5 are held back: waits; held-back slots never get booked.
- The demo seed run on a weekend or late in the day: "starting tomorrow, weekdays only" still yields ~40 slots and Bob's booking succeeds (the earliest slot is within 14 days).

---

### Task 1: Track a service, list capacity managers, stock view by kind

**Files:**
- Create: `example-spring/src/main/java/dev/archetypes/example/spring/inventory/TwoWeeksAhead.java`, `.../web/ServiceController.java`, `.../web/NewServiceInventory.java`, `.../web/CapacityManagerView.java`
- Modify: `.../inventory/CapacityManagers.java` (add `List<Named> all()` with `record Named(String name, CapacityManager manager)`), `.../web/StockController.java`, `.../web/StockView.java`
- Test: `example-spring/src/test/java/dev/archetypes/example/spring/web/ServiceStockApiTest.java` (abstract; `DirectWiringServiceStockApiTest`, `EventsWiringServiceStockApiTest`), `.../inventory/TwoWeeksAheadTest.java`

**Interfaces:**
- Produces:
  - `TwoWeeksAhead implements CapacityManager` as `@Component("twoWeeksAhead")`, `String description()`.
  - `GET /api/capacity-managers` → `[CapacityManagerView(String name, String description)]`.
  - `PUT /api/products/{id}/service-inventory` body `NewServiceInventory(Instant operatesFrom, Instant operatesUntil, NewRuleText cancellation, String capacityManager)` (all nullable; both period ends null = always) → 201 `StockView`.
  - `StockView` gains `String kind` (`GOODS`|`SERVICE`|null) and `int heldBack`.

- [ ] **Step 1: Write failing tests:** `TwoWeeksAheadTest.releasesASlotStartingWithin14Days` / `holdsBackASlotStartingLater` (boundary: exactly 14 days → released); `ServiceStockApiTest.trackingAServiceReportsItsKind` (stock `kind=SERVICE`, zeros), `trackingTwiceIsRefused` (409, also after goods tracking), `anUnknownCapacityManagerIsRefused` (400), `listsTheCapacityManagers` (contains `twoWeeksAhead` with its description), `goodsStockCantBeAddedToAService` (POST stock → 409 "is a service"), `goodsTrackingOfAServiceIsRefused` (PUT inventory → 409).
- [ ] **Step 2: Run** `./gradlew :example-spring:test --tests '*ServiceStockApiTest' --tests '*TwoWeeksAheadTest'` — Expected: FAIL (404s / missing classes).
- [ ] **Step 3: Implement.** `StockView` for a service: `available = availableServiceInstances(p, window, now).size()`, `reserved = numberReserved(p)`, `heldBack` = scheduled unbooked minus available; window = `ValidityPeriod` from now to far future.
- [ ] **Step 4: Run** `./gradlew :example-spring:test` — Expected: PASS, goods tests unchanged.
- [ ] **Step 5: Commit** `feat: track a product as a service with a capacity manager`

### Task 2: Slots: schedule, list, lifecycle events, booking owner

**Files:**
- Create: `.../web/NewSlots.java`, `.../web/SlotView.java`, `.../web/NewSlotEvent.java`, `example-spring/src/main/resources/db/migration/V11__order_stock_request_order.sql`
- Modify: `.../web/ServiceController.java`, `.../inventory/OrderStock.java` (add `void addSlots(ProductIdentifier, Instant firstStart, Duration length, Duration every, int count, Instant at)`, `Optional<OrderIdentifier> orderOf(ReservationIdentifier)`; save `order_id` with each request), `.../inventory/OrderStockRequestEntity.java`
- Test: `ServiceStockApiTest`, `SchemaMigrationTest`

**Interfaces:**
- Consumes: Task 1's tracking endpoint.
- Produces:
  - `POST /api/products/{id}/slots` body `NewSlots(Instant start, int minutes, int count, Integer everyMinutes)` → 200 `[SlotView]` of the new slots.
  - `GET /api/products/{id}/slots?from=&to=` → `[SlotView(String serial, Instant scheduledStart, Instant scheduledEnd, String status, Instant start, Instant end, Booking booking, boolean onSale)]`, `Booking(String reservationId, String orderId)`.
  - `POST /api/products/{id}/slots/{serial}/events` body `NewSlotEvent(String type, Instant start, Instant end)`, type `RESCHEDULE|START|COMPLETE|CANCEL` → 200 `SlotView`.

- [ ] **Step 1: Write failing tests:** `schedulesSlotsNumberedInSequence` (3 slots every 120 min → serials `-0001..-0003`, times as asked), `slotsBeyondTwoWeeksAreHeldBack` (one at +1 day, one at +20 days → `onSale` true/false; stock `available=1, heldBack=1`), `slotBoundsAreChecked` (count 0, 201, minutes 0, everyMinutes < minutes → 400), `aSlotOutsideThePeriodOfOperationIsRefused` (400), `schedulingForGoodsIsRefused` (409), `listsOnlyTheWindow`, `reschedulingBeyondTheHorizonHoldsTheSlotBack`, `startThenCompleteASlot` (status EXECUTING then COMPLETED), `completingAScheduledSlotIsRefused` (409), `anUnknownSlotIs404`.
- [ ] **Step 2: Run** the service tests — Expected: FAIL.
- [ ] **Step 3: Implement.** `addSlots` shares the high-water numbering with `addInstances` (extract `nextSerials(product, count)`); each slot `ServiceInstance.schedule(...)` + `addServiceInstance(slot, at)`. Map library `IllegalArgumentException` → 400 and `RuleViolationException` → 409 via existing `ApiErrors`.
- [ ] **Step 4: Run** `./gradlew :example-spring:test` — Expected: PASS.
- [ ] **Step 5: Commit** `feat: schedule and run service slots`

### Task 3: Orders book slots

**Files:**
- Modify: `.../inventory/OrderStock.java` (`ProductStock` gains `List<Slot> slots`, `record Slot(SerialNumber serial, Instant scheduledStart, Instant scheduledEnd, ServiceDeliveryStatus status)`), `.../web/OrderStockView.java` (gains `slots`)
- Test: `ServiceStockApiTest`

**Interfaces:**
- Consumes: Tasks 1–2.
- Produces: `OrderView.stock[i].slots: [{serial, scheduledStart, scheduledEnd, status}]` for services, `[]` for goods.

- [ ] **Step 1: Write failing tests** (service tracked with `twoWeeksAhead`, cancellation `NOT paid`): `openingAnOrderBooksTheEarliestSlotOnSale` (slots at +1d, +2d, +20d; order 1 → booked +1d; slot list `booking.orderId` = the order), `heldBackSlotsAreNeverBooked` (one on sale, order 2 → WAITING), `aNewSlotServesTheWaitingList` (then POST one slot at +3d → order RESERVED with 2 slots), `despatchingDeliversTheBooking` (FULFILLED; slots leave stock), `cancellingBeforePaymentFreesTheSlot` (slot `booking=null`, `onSale=true`), `closingWhileBookedIsRefused` (409, order still OPEN), `reschedulingABookedSlotKeepsTheBooking`. Both wirings via the abstract class.
- [ ] **Step 2: Run** — Expected: FAIL on `slots` / `booking`.
- [ ] **Step 3: Implement** slot lookup via `inventory.findServiceInstance(serial)` for each reserved serial.
- [ ] **Step 4: Run** `./gradlew :example-spring:test` — Expected: PASS, `OrderStockApiTest` unchanged except views now carrying `slots: []`.
- [ ] **Step 5: Commit** `feat: sales orders book service slots`

### Task 4: Demo data

**Files:**
- Create: `example-spring/src/main/java/dev/archetypes/example/spring/ServiceRunner.java`
- Test: `example-spring/src/test/java/dev/archetypes/example/spring/ServiceRunnerTest.java`

**Interfaces:**
- Consumes: Tasks 1–3; `WidgetSaleRunner.ENABLED`; parties seeded by earlier runners (Bob, Acme).
- Produces: `@Order(5)`, `@Transactional` runner: product `INSTALL-1` "Widget installation" 45.00 GBP; tracked with `twoWeeksAhead`, cancellation `NOT paid`; weekday slots 10:00 and 14:00 UTC, 120 min, for 28 days from tomorrow; Bob's opened sales order for 1 × INSTALL-1.

- [ ] **Step 1: Write failing test** `ServiceRunnerTest.seedsBookableSlotsAndOneBooking`: stock `kind=SERVICE`, `available ≥ 1`, `heldBack ≥ 1`, `reserved = 1`; slot count between 38 and 42; Bob's order stock RESERVED with one slot.
- [ ] **Step 2: Run** — Expected: FAIL.
- [ ] **Step 3: Implement** with a `Clock`-free `Instant.now()` and day iteration in UTC.
- [ ] **Step 4: Run** `./gradlew :example-spring:test` — Expected: PASS (existing counts in other runner/demo tests may need +1 product; update them).
- [ ] **Step 5: Commit** `feat: demo installation slots`

### Task 5: Back office

**Files:**
- Create: `example-web/src/api/services.ts`, `example-web/src/products/SlotsCard.tsx` (+ test), `example-web/src/products/TrackServiceForm.tsx` (+ test)
- Modify: `example-web/src/api/types.ts`, `example-web/src/products/ProductPage.tsx` (+ test), `example-web/src/products/StockCard.tsx` (offer "Track as a service" beside "Track stock" when untracked), `example-web/src/orders/OrderStockPanel.tsx` (+ test)

**Interfaces:**
- Consumes: Tasks 1–3 endpoints.
- Produces: `listCapacityManagers()`, `trackService(id, body)`, `listSlots(id, from?, to?)`, `addSlots(id, body)`, `sendSlotEvent(id, serial, body)`; query keys `["slots", id]`, `["capacity-managers"]`; slot mutations invalidate `["slots"]` and `["stock"]`.

- [ ] **Step 1: Write failing tests:** `SlotsCard` shows "On sale 1 · Held back 1 · Booked 1", "Released by: Puts a slot on sale 14 days before it starts", rows with "On sale"/"Held back", Booking link to `/orders/<id>`; "Add slots" posts `{start, minutes: 120, count: 1}` by default; row menu offers Reschedule/Start/Cancel for SCHEDULED, Complete/Cancel for EXECUTING, nothing for COMPLETED/CANCELLED. `TrackServiceForm` posts `{capacityManager: "twoWeeksAhead", cancellation: null}`. `ProductPage` shows SlotsCard when `kind === "SERVICE"`, StockCard otherwise. `OrderStockPanel` renders "Booked: " plus formatted slot times for a service.
- [ ] **Step 2: Run** `cd example-web && npx vitest run src/products src/orders` — Expected: FAIL.
- [ ] **Step 3: Implement** with Mantine `Card`, `Table`, `Menu`, `NumberInput`, `DateTimePicker` only if already a dependency (else a `TextInput type="datetime-local"`).
- [ ] **Step 4: Run** `npx prettier --write src && ./gradlew :example-web:build` — Expected: PASS.
- [ ] **Step 5: Commit** `feat: slots in the back office`

### Task 6: Journey and docs

**Files:**
- Create: `example-e2e/src/test/resources/features/journey/services.feature` (+ steps in the existing journey step class or a new `ServiceSteps`)
- Modify: `ROADMAP.md` (Phase 16b section, Status), `CHANGELOG.md` untouched (release-please)

- [ ] **Step 1: Write the four scenarios** from the spec's Testing section.
- [ ] **Step 2: Run** `./gradlew :example-e2e:test` — Expected: FAIL until steps exist, then PASS.
- [ ] **Step 3: Update ROADMAP** with a ticked Phase 16b section mirroring Phase 16's.
- [ ] **Step 4: Run** `./gradlew build` — Expected: PASS, all floors.
- [ ] **Step 5: Commit** `test: service slots journey` and `docs: roadmap for phase 16b`
