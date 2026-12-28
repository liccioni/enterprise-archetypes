# Phase 17: The rest of the order events Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Show every order event and after-the-fact correction (ch 9) through the Spring app: API, order history, order page actions and a Cucumber journey.

**Architecture:** App-level only. `NewOrderEvent` grows eight types mapped to library events; an `OrderCorrectionsController` wraps `OrderManager.rejectItems/markAssessed/returnItems`; `OrderView` gains money fields and a `history` built by an `OrderHistory` summariser; `OrderStock` refuses amending held stock-tracked lines; the order page gains History, line/party/terms editors and money forms; an `OrderEventsRunner` seeds a showcase order.

**Tech Stack:** Java 25, Spring Boot 4.2.1, JPA/Flyway on H2, React 19 + Mantine 9.9.1 + TanStack Query, Vitest + MSW, Cucumber.

**Spec:** `docs/superpowers/specs/2026-12-28-order-events-design.md`

## Global Constraints

- No change to `archetypes/`. No Flyway migration expected (`OrderEventsJson` stores every event already).
- Events are unsigned (`Authorization.NONE`) except `DISCOUNT`: `new Authorization(List.of(), now)`.
- Event types (exact): `AMEND_LINE`, `AMEND_PARTY`, `AMEND_TERMS`, `DISCOUNT`, `INVOICE`, `MAKE_PAYMENT`, `MAKE_REFUND`, `ACCEPT_REFUND`, alongside the existing six. `NewOrderEvent.TYPES` lists all fourteen.
- Corrections: `POST /api/orders/{id}/rejections` `{event, line, count, reason?}`; `POST /api/orders/{id}/assessments` `{event, line}`; `POST /api/orders/{id}/returns` `{event: <history index>, items: [{line, reason?}]}`.
- `OrderView` adds `discounts`, `discountedTotal`, `amountInvoiced`, `termsAndConditions`, `history: [{index, type, summary, identifier}]`; `type` = library class simple name minus "Event".
- Invoice id default `INV-<n>` (n = invoices in the trail + 1). New line id = highest numeric line id in the trail + 1.
- Amending a stock-tracked line while its stock is held → 409 containing "release its stock first", rolled back.
- Refusals: library `RuleViolationException` 409, `IllegalArgumentException` 400, `NoSuchElementException` from corrections → 404, unknown order 404.
- Every web API path literal in `example-web/src/api/*.ts` (`DemoPageTest` set gains nothing new unless a new prefix appears: `/api/orders/` already covers these).
- `./gradlew build` green after every task, JaCoCo floors (Spring 0.99 line / 0.98 branch). Prefer if/else to enum switches with unreachable defaults.
- Conventional Commits; commit only when the user asks.

## Review Focus

- Amending a line on a *purchase* order with a stock-tracked product that is on order: the purchase order's on-order quantity follows the amended line (library reads the order), no refusal.
- `AMEND_LINE` replacing a line that was partly despatched: the replacement keeps the id and the despatched count; outstanding = new quantity − despatched (never negative shown as such; the library rule decides refusal).
- A discount larger than the total (monetary): the library's behaviour stands (likely floors at zero or refuses); the view must not show a negative discounted total without the library producing it.
- Returns with an index pointing at a despatch (not a cancellation/amendment): 400 with a clear message, nothing changed.
- Currency mismatch (invoice or refund in USD on a GBP order): library refusal surfaces as 400/409, not 500.

---

### Task 1: Money events: discount, invoice, payments, refunds

**Files:**
- Modify: `example-spring/src/main/java/dev/archetypes/example/spring/web/NewOrderEvent.java`, `.../web/OrderView.java`
- Test: `example-spring/src/test/java/dev/archetypes/example/spring/web/OrderEventsApiTest.java`

**Interfaces:**
- Produces: `NewOrderEvent` gains fields `List<NewDiscount> discounts, Boolean add, LocalDate due, String line, String invoiceIdentifier` with `record NewDiscount(String kind, BigDecimal percentage, BigDecimal amount, String currency, String reason)`; `OrderView` gains `List<DiscountView> discounts` (`DiscountView(String kind, BigDecimal percentage, MoneyView amount, String reason)`), `MoneyView discountedTotal`, `MoneyView amountInvoiced`.

- [ ] **Step 1: Write failing tests:** `aPercentageDiscountLowersTheBalance` (10% on a £30 order → discountedTotal 27, balance 27), `aMonetaryDiscountAndItsWithdrawal` (£5 off then `add:false` → discounts empty, discountedTotal = total), `aDiscountNeedsAKind` (400), `invoicingCountsTowardsAmountInvoicedNotPaid` (identifier defaults `INV-1`, second `INV-2`), `aSalesOrderRefundsAfterPayment` (pay 10, refund 4 → amountPaid 6), `aCancelledSalesOrderCanStillBeRefunded`, `aPurchaseOrderPaysAndAcceptsRefunds`, `makePaymentOnASalesOrderIsRefused` (library refusal → 4xx, order unchanged), `anInvoiceInAnotherCurrencyIsRefused` (4xx).
- [ ] **Step 2: Run** `./gradlew :example-spring:test --tests '*OrderEventsApiTest'` — Expected: FAIL ("type must be one of").
- [ ] **Step 3: Implement** the four money types and the view fields. Payment amounts reuse `Requests.currency`.
- [ ] **Step 4: Run** `./gradlew :example-spring:check` — Expected: PASS (update `WidgetSaleApiTest`'s TYPES message and `OrderControllerTest`'s exact JSON for the new view fields).

### Task 2: Amendments: lines, parties, terms, and the stock rule

**Files:**
- Modify: `.../web/NewOrderEvent.java`, `.../web/NewOrder.java` (extract the line builder and party summariser as package-private statics), `.../web/OrderView.java` (`termsAndConditions`), `.../inventory/OrderStock.java` (AmendOrderLineEvent case)
- Test: `OrderEventsApiTest`, `OrderStockApiTest`

**Interfaces:**
- Consumes: Task 1's `NewOrderEvent` shape.
- Produces: fields `String target, NewOrder.NewLine newLine, String role, String party, String terms` on `NewOrderEvent`. AMEND_LINE reads its line object from `"newLine"`, because the scalar `"line"` is already the line id used by payments, invoices and AMEND_PARTY. Also `OrderStock.refuseHeldAmendment(Order before, AmendOrderLineEvent)`.

- [ ] **Step 1: Write failing tests:** `amendingALineKeepsItsIdAndHistory` (despatch 1 of 3, change to 5 → line id same, outstanding 4), `addingALineTakesTheNextId` (lines 1,2 → new "3"), `removingALine`, `anAmendmentNeedsATargetOrALine` (400), `amendingThePartyOfARole` (VENDOR changes; history shows it), `removingAnOptionalRole` (SALES_AGENT), `changingTheOrderReceiver`, `aLineReceiverNeedsALine` (400), `settingAndClearingTerms`. In `OrderStockApiTest`: `amendingAHeldTrackedLineIsRefused` (409 "release its stock first", line unchanged), `amendingATrackedLineAfterDeliveryIsFine`, `amendingBeforeOpeningIsFine`.
- [ ] **Step 2: Run** — Expected: FAIL.
- [ ] **Step 3: Implement.** The stock refusal runs in `eventProcessed` (before-state holds), so the order manager's change rolls back with the transaction.
- [ ] **Step 4: Run** `./gradlew :example-spring:check` — Expected: PASS.

### Task 3: History

**Files:**
- Create: `.../web/OrderHistory.java` (`static List<HistoryEntry> of(Order order)`, `record HistoryEntry(int index, String type, String summary, String identifier)`)
- Modify: `.../web/OrderView.java` (`history`)
- Test: `example-spring/src/test/java/dev/archetypes/example/spring/web/OrderHistoryTest.java` (unit, builds `Order`s directly)

- [ ] **Step 1: Write failing tests**, one per event class (14), asserting `type` and `summary`, e.g. `Open` "Opened"; `Despatch` "Despatched 2 items (D-1)" identifier "D-1"; `Receipt` "Received 10 items (delivery-…)" with "2 rejected" / "assessed" suffixes when present; `AcceptPayment` "Payment of £10.00 accepted"; `MakeRefund` "Refund of £4.00 made"; `Invoice` "Invoice INV-1 for £12.00, due 31 Jan 2027"; `Discount` "10% off (loyal customer)" / "Discounts withdrawn"; `AmendOrderLine` "Line 2 changed to 5 × Gadget" / "Line 3 added: 1 × Widget" / "Line 1 removed"; `AmendPartySummary` "Vendor is now Acme Ltd" / "Sales agent removed"; `AmendTermsAndConditions` "Terms set" / "Terms removed"; `Cancel` "Cancelled: changed my mind" plus "2 items returned"; `Close` "Closed".
- [ ] **Step 2: Run** — Expected: FAIL.
- [ ] **Step 3: Implement** with `instanceof` chains (one branch per class, no default switch). Money formatted as `£12.00` via the currency symbol, dates `d MMM yyyy` UTC.
- [ ] **Step 4: Run** `./gradlew :example-spring:check` — Expected: PASS.

### Task 4: Corrections

**Files:**
- Create: `.../web/OrderCorrectionsController.java`, `.../web/NewRejection.java`, `.../web/NewAssessment.java`, `.../web/NewReturn.java`
- Test: `example-spring/src/test/java/dev/archetypes/example/spring/web/OrderCorrectionsApiTest.java`

**Interfaces:**
- Consumes: Task 3's history indices.
- Produces: the three endpoints, each returning the `OrderView`.

- [ ] **Step 1: Write failing tests:** `rejectingItemsOnADespatch` (history summary gains "2 rejected"), `rejectingMoreThanWereSentIsRefused` (400), `anUnknownDespatchIs404`, `assessingADelivery` (purchase order receipt → "assessed"), `returnsAfterACancellation` (summary "2 items returned"), `returnsAfterALineAmendment`, `returnsAgainstAnotherKindOfEventAre400`, `aHistoryIndexOutOfRangeIs404`, `returnsNeedAtLeastOneItem` (400).
- [ ] **Step 2: Run** — Expected: FAIL.
- [ ] **Step 3: Implement**; map `NoSuchElementException` to 404 locally in the controller (don't widen `ApiErrors`).
- [ ] **Step 4: Run** `./gradlew :example-spring:check` — Expected: PASS.

### Task 5: Demo data

**Files:**
- Create: `example-spring/src/main/java/dev/archetypes/example/spring/OrderEventsRunner.java`
- Test: `example-spring/src/test/java/dev/archetypes/example/spring/OrderEventsRunnerTest.java`

- [ ] **Step 1: Write failing test** `bobsShowcaseOrderHasEveryKindOfAmendment`: an OPEN sales order for Bob with history types in order `AmendTermsAndConditions, AmendOrderLine, Discount, Open, Invoice` (amend 3→4 before opening), discountedTotal = 90% of total, amountInvoiced = discountedTotal, its WIDGET-1 stock RESERVED with 4 serials.
- [ ] **Step 2: Run** — Expected: FAIL.
- [ ] **Step 3: Implement** through `OrderStockTrigger` so stock applies. Adjust other tests that count orders/reservations (`InventoryRunnerTest` available 20 → 16 if affected; update with a comment).
- [ ] **Step 4: Run** `./gradlew :example-spring:check` — Expected: PASS.

### Task 6: Order page

**Files:**
- Create: `example-web/src/orders/HistoryCard.tsx`, `example-web/src/orders/MoneyActions.tsx`, `example-web/src/orders/LineEditor.tsx`, `example-web/src/orders/PartyEditor.tsx`, `example-web/src/orders/TermsEditor.tsx` (each + test)
- Modify: `example-web/src/api/types.ts`, `example-web/src/api/orders.ts` (`sendRejection`, `sendAssessment`, `sendReturn`), `example-web/src/orders/OrderPage.tsx` (+ test), `example-web/src/orders/lifecycle.ts` (+ test)

**Interfaces:**
- Consumes: Tasks 1–4 API shapes.
- Produces: every mutation invalidates `["order", id]`, `["orders"]` and `["stock"]`.

- [ ] **Step 1: Write failing tests:** History lists summaries in order and offers Reject items on Despatch/Receipt entries, Mark assessed on Receipt, Return items on Cancel/AmendOrderLine; each posts the exact body from the spec. MoneyActions: Discount posts `{type: "DISCOUNT", discounts: [{kind: "PERCENTAGE", percentage: "10", reason}]}`; Withdraw posts `add: false`; Invoice posts `{type: "INVOICE", amount, currency}`; sales order shows Refund, purchase shows Pay and Accept refund. LineEditor: Change posts `AMEND_LINE` with target and `newLine`; Remove posts target only; Add posts `newLine` only. PartyEditor and TermsEditor likewise. Editors hidden unless the order is OPEN (lines/parties/terms also while INITIALIZING, since the library allows amendment before opening — verify in the library and match).
- [ ] **Step 2: Run** `cd example-web && npx vitest run src/orders` — Expected: FAIL.
- [ ] **Step 3: Implement**; totals line: "Total · Discounted · Invoiced · Paid · Balance".
- [ ] **Step 4: Run** `npx prettier --write src && ./gradlew :example-web:build` — Expected: PASS.

### Task 7: Journey and docs

**Files:**
- Create: `example-e2e/src/test/resources/features/journey/order-events.feature` (+ steps if needed)
- Modify: `ROADMAP.md`

- [ ] **Step 1: Write the six scenarios** from the spec's Testing section.
- [ ] **Step 2: Run** `./gradlew :example-e2e:test` — Expected: PASS.
- [ ] **Step 3: Roadmap:** a ticked Phase 17 section; Status points at Phase 18.
- [ ] **Step 4: Run** `./gradlew build` — Expected: PASS.
