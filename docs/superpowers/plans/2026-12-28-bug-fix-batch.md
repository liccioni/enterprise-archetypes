# Bug-fix batch (#87, #90, #92–#100) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix the eleven deferred bugs from Phases 16b and 17 so orders, stock and service slots behave as a back-office user expects.

**Architecture:** Each fix lives where the bug is: order amendments in `web/NewOrderEvent` and `inventory/OrderStock`, history text in `web/OrderHistory`, slots in `inventory/OrderStock`, `web/StockView` and `web/NewSlotEvent`, and two small web changes. No library change: where the library lacks a hook (#95), the app works around it.

**Tech Stack:** Java 25, Spring Boot 4.2.1 (JPA/Flyway on H2), React 19 + Mantine 9 + TanStack Query, Vitest/MSW, Cucumber.

**Spec:** the GitHub issues themselves (#87, #90, #92, #93, #94, #95, #96, #97, #98, #99, #100); each task quotes the behaviour it must reach. There is no design doc: rulings below are the design.

## Global Constraints

- Every change is shown through the Spring app; library (`archetypes/`) code is not changed.
- JaCoCo floors on example-spring stay at 0.99 line / 0.98 branch; prefer if/else.
- Errors: `IllegalArgumentException` → 400, `RuleViolationException` → 409 (`web/ApiErrors`).
- Web: `npx prettier --write src`; MantineProvider `env="test"` in tests; build expected money strings with `formatMoney`.
- Commits use Conventional Commits with `fix:` (one per task), ending `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`; each closes its issues (`Closes #87, #90`). Nothing is committed without the user's go-ahead.
- `./gradlew build` passes at the end of every task.

## Rulings (the design these issues leave open)

- **#96:** a service whose booked slot was cancelled can't be despatched: `DespatchEvent` on such an order is refused (409, "slot <serial> of <product> was cancelled: book another before despatching"). This beats remembering cancelled serials after fulfilment, and the order's panel keeps reading Reserved with the slot's CANCELLED status until then.
- **#95:** the library never re-runs the capacity check, so the app serves the waiting list itself: `OrderStock.serveWaitingList(Instant at)` re-requests, in waiting-list order, each waiting service request that now has enough slots on sale, keeping its reservation id. It runs every minute (`@Scheduled(fixedDelay = 60_000)`, with `@EnableScheduling` on the application) and after every slot event.
- **#92:** a receipt with some lines assessed reads ", N of M lines assessed"; all assessed still reads ", assessed". Mark assessed is offered only while a receipt line is unassessed.
- **#93:** the purchase order's Pay stays in Next steps (prefilled with the balance); the Money card stops offering Pay on purchase orders.
- **#97:** fixed only if the library can list the product's reservations in one call (e.g. `findReservations(ValidityPeriod, requester)` with every requester); otherwise left with a comment and #97 closed as won't-fix with the reason. Existing bookings tests prove behaviour is unchanged; no query-count test.

## Review Focus

- An amendment that only lowers a line's quantity on an order with no order-level receiver: still 200, receiver kept (#87).
- A purchase order amended to add a second line of a tracked product it already has: on order counts both lines once, not twice (#90).
- A waiting request for 2 slots when only 1 comes on sale: stays waiting, keeps its position, and a later request for 1 slot isn't served ahead of it (#95).
- A reschedule whose start is now-ish (within the same second) but its end is in the future: accepted; only a start before now is refused (#100).
- A demo invoice in a currency with no minor unit (JPY) or three (BHD): rounded to that currency's digits (#94).

---

### Task 1: Order amendments keep the line's details and count as on order (#87, #90)

**Files:**
- Modify: `example-spring/src/main/java/dev/archetypes/example/spring/web/NewOrderEvent.java` (`amendLine`)
- Modify: `example-spring/src/main/java/dev/archetypes/example/spring/inventory/OrderStock.java` (`eventProcessed`)
- Test: `example-spring/src/test/java/dev/archetypes/example/spring/web/OrderEventsApiTest.java` (or the existing amendment test class), `example-spring/src/test/java/dev/archetypes/example/spring/inventory/OrderStockTest.java`

**Interfaces:** Produces nothing later tasks use.

- [ ] **Step 1: Write the failing tests**
  - `aQuantityAmendmentKeepsTheLinesReceiverDateAndComment`: open a sales order with no order receiver, AMEND_PARTY a receiver onto line 1, set the line's expectedDeliveryDate and comment, then AMEND_LINE target 1 to quantity 1 → 200, and GET shows line 1 with the same receiver, expectedDeliveryDate and comment, quantity 1.
  - `aTrackedLineAddedByAmendmentIsOnOrder`: a purchase order of an untracked product, opened; AMEND_LINE adds a line of 5 of a tracked product → `quantityOnOrder(tracked)` rises by 5. Review Focus: adding a second line of an already-tracked product counts both lines once.
- [ ] **Step 2: Run them**: `./gradlew :example-spring:test --tests '*OrderEvents*' --tests '*OrderStockTest'` — Expected: the two new tests FAIL (receiver lost / on order unchanged).
- [ ] **Step 3: Implement**
  - `amendLine`: when replacing a target, copy the target line's receiver party, `expectedDeliveryDate` and `comment` into the replacement (the `OrderLine` constructor arguments `NewOrder.line` passes as null today).
  - `eventProcessed`: on an `AmendOrderLineEvent` of a purchase order whose `after` has tracked quantities, register it with `inventory.addPurchaseOrder(after)` if `inventory.purchaseOrders(product)` doesn't already list it (same as `orderAdded`).
- [ ] **Step 4: Run** `./gradlew :example-spring:check` — Expected: PASS.
- [ ] **Step 5: Commit** `fix: line amendments keep the line's receiver and count new tracked lines as on order` (Closes #87, #90).

### Task 2: History, payment buttons and the demo invoice (#92, #93, #94)

**Files:**
- Modify: `example-spring/src/main/java/dev/archetypes/example/spring/web/OrderHistory.java:115-117`
- Modify: `example-spring/src/main/java/dev/archetypes/example/spring/OrderEventsRunner.java:104`
- Modify: `example-web/src/orders/HistoryCard.tsx` (Mark assessed), `example-web/src/orders/MoneyActions.tsx:165-175` (Pay)
- Test: `OrderHistoryTest` (or the history API test), `OrderEventsRunnerTest`, `example-web/src/orders/HistoryCard.test.tsx`, `example-web/src/orders/MoneyActions.test.tsx`

- [ ] **Step 1: Write the failing tests**
  - History: a receipt of 2 lines with 1 assessed reads `"Received 5 items (D-1), 1 of 2 lines assessed"`; both assessed still ends `", assessed"`; none assessed has no suffix.
  - Runner: INV-1's amount has at most the currency's default fraction digits (`amount.scale() <= currency.defaultFractionDigits()` after stripping zeros).
  - HistoryCard: with every receipt line assessed, no "Mark assessed" button; with one unassessed, it is offered.
  - MoneyActions: a purchase order shows no "Pay" button in the Money card; a sales order's actions are unchanged.
- [ ] **Step 2: Run** `./gradlew :example-spring:test --tests '*History*' --tests '*OrderEventsRunner*'` and `cd example-web && npx vitest run src/orders` — Expected: the new cases FAIL.
- [ ] **Step 3: Implement** the history suffix, round the runner's `discountedTotal()` with `RoundingMode.HALF_EVEN` to the currency's default fraction digits before invoicing, show Mark assessed only while a receipt line is unassessed, and drop the `!sales` Pay `AmountAction` from MoneyActions.
- [ ] **Step 4: Run** `./gradlew build` — Expected: PASS.
- [ ] **Step 5: Commit** `fix: partial assessment in history, one Pay on purchase orders, demo invoice in whole pennies` (Closes #92, #93, #94).

### Task 3: Service slots — waiting list, cancelled slots, past reschedules (#95, #96, #100)

**Files:**
- Modify: `example-spring/src/main/java/dev/archetypes/example/spring/inventory/OrderStock.java` (new `serveWaitingList`, `despatch`)
- Create: `example-spring/src/main/java/dev/archetypes/example/spring/inventory/WaitingListServer.java` (the `@Scheduled` caller)
- Modify: the Spring Boot application class (`@EnableScheduling`), `web/ServiceController.java` (call `serveWaitingList` after a slot event), `web/NewSlotEvent.java` (`applyTo`)
- Test: `inventory/OrderStockServiceTest.java` (or the existing service stock test), `web/ServiceApiTest.java`

**Interfaces:**
- Produces: `public List<ReservationIdentifier> serveWaitingList(Instant at)` on `OrderStock`, returning the requests it served, in order.

- [ ] **Step 1: Write the failing tests**
  - `aSlotReleasedOverTimeServesTheWaitingList`: a service whose capacity manager holds back slots more than two weeks out; an order waits for 1 slot; at `now + 15 days` `serveWaitingList(at)` returns that request and the order's stock is RESERVED with the released slot. Review Focus: a request for 2 with 1 released stays WAITING at position 1, and a later request for 1 isn't served ahead of it.
  - `aCancelledBookedSlotBlocksDespatch`: book a slot, CANCEL it via `POST /api/products/{id}/slots/{serial}/events`, then despatch the order → 409 with detail containing "was cancelled"; the order's stock still lists the slot with status CANCELLED.
  - `aRescheduleIntoThePastIs400`: RESCHEDULE with start = now − 1 hour → 400, detail "a slot can't be rescheduled to start in the past"; start = now + 1 minute → 200.
- [ ] **Step 2: Run** `./gradlew :example-spring:test --tests '*Service*'` — Expected: the three FAIL.
- [ ] **Step 3: Implement**
  - `serveWaitingList`: for each `inventory.waitingList()` request of a service product, in order, skipping any product once one of its requests can't be served (keeps the queue fair): if `availableServiceInstances(product, …, at)` has enough slots, `cancelReservation` then `makeReservation` with the same request.
  - `WaitingListServer`: `@Component`, `@Scheduled(fixedDelay = 60_000)` → `orderStock.serveWaitingList(clock.instant())`; also called by `ServiceController` after each slot event.
  - `despatch`: before despatching a service line, refuse (RuleViolationException) if a reserved slot's status is CANCELLED.
  - `NewSlotEvent.applyTo`: RESCHEDULE with `start.isBefore(now)` → IllegalArgumentException.
- [ ] **Step 4: Run** `./gradlew :example-spring:check` — Expected: PASS.
- [ ] **Step 5: Commit** `fix: serve the waiting list as slots come on sale, block despatch of a cancelled slot, refuse past reschedules` (Closes #95, #96, #100).

### Task 4: Slot details — released by, bookings lookup, waiting list on the card (#97, #98, #99)

**Files:**
- Modify: `example-spring/src/main/java/dev/archetypes/example/spring/web/StockView.java:102-103` (releasedBy), `inventory/OrderStock.java:309-317` (bookings)
- Modify: `example-web/src/products/SlotsCard.tsx`
- Test: `web/ServiceApiTest.java` (releasedBy), `example-web/src/products/SlotsCard.test.tsx`

- [ ] **Step 1: Write the failing tests**
  - `releasedByFallsBackToTheBeanName`: a service whose capacity manager isn't `Described` → `releasedBy` is its bean name (as `CapacityManagers` lists it).
  - SlotsCard: with `waitingList` of two requests, the card shows a "Waiting" section listing each requester and number in order; with none, no section.
- [ ] **Step 2: Run** the Java test and `npx vitest run src/products/SlotsCard` — Expected: FAIL.
- [ ] **Step 3: Implement** the bean-name fallback (reuse `CapacityManagers`' name lookup), the SlotsCard waiting section from `StockView.waitingList`, and #97 per the ruling above.
- [ ] **Step 4: Run** `./gradlew build` — Expected: PASS.
- [ ] **Step 5: Commit** `fix: released-by falls back to the bean name, slots card shows the waiting list` (Closes #98, #99, and #97 per the ruling).

Finally, add a line under the ROADMAP's extras noting the bug-fix batch (2026-12-28, issues #87–#100) and leave **Current phase** on 19 (#36).
