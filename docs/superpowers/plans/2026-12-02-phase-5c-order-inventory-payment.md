# Phase 5c: Order, Inventory and Payment Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The cores of Order (ch 9) and Inventory (ch 8), and Payment (§11.9, moved here from Phase 4): purchase and
sales orders with lines, charges and taxes, the order lifecycle driven by an audit trail of events (open, close,
cancel, amend, despatch, receipt, invoice and payment), payments and payment methods, stock held per product type, and
reservations with a waiting list. The terminal story ends with Bob ordering twelve widgets.

**Architecture:** An order is an immutable record whose status is **derived** from the events it has accepted, never
stored (§9.12). While INITIALIZING it is assembled directly; once open, it changes only by accepting an `OrderEvent`,
which returns a new order with the event appended to its audit trail or throws a `RuleViolationException` naming the
section. Quantities despatched, received and paid are folds over that trail. Inventory is a manager that holds product
instances per product type and keeps reservation state itself, so `ProductInstance` stays a pure value. Payment sits
in `money`; Order depends on Product, Money and PartySummary; Inventory depends on Product; neither Order nor
Inventory depends on the other.

**Tech Stack:** Java 25, Gradle (existing build), JUnit Jupiter, AssertJ, jqwik.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` (§5.1 modelling, §5.2 core vs extras, §5.3 tests).
Book source: chapters 8 and 9 and §11.9, `~/.cache/enterprise-archetypes/book/html/ch08.html`, `ch09.html`, `ch11.html`.
Key images: Order `graphics/09fig01.gif`, `09fig03.gif`–`09fig07.gif`, `09fig10.gif`–`09fig14.gif`, `09fig18.gif`–`09fig20.gif`,
tables `09tab07.jpg`, `09tab10.jpg`–`09tab14.jpg`; Inventory `08fig04.gif`, `08fig08.gif`, `08fig09.gif`, tables
`08tab02.jpg`, `08tab03.jpg`, `08tab06.jpg`; Payment `11fig07.gif`, `11tab07.jpg`–`11tab09.jpg`.

**Phase 5 is three plans:** `2026-12-02-phase-5a-crm.md` → `2026-12-02-phase-5b-product.md` → **5c (this plan)**.
5c needs 5b (`ProductIdentifier`, `SerialNumber`, `ProductType`, `ProductInstance`) merged first; it doesn't need 5a.

## Core and extras (spec §5.2)

- **Core, Payment (§11.9):** Payment with its optional dates; PaymentMethod: Cash, Check, PaymentCard with credit and
  debit details.
- **Core, Order (ch 9):** Order with purchase and sales kinds (§9.3–9.4), OrderIdentifier, OrderLine,
  OrderLineIdentifier, ChargeLine, TaxOnLine (§9.5, §9.8–9.9), the party roles and DeliveryReceiver (§9.6–9.7),
  OrderStatus and the lifecycle events (§9.12), the three amend events (§9.13–9.16), despatch and receipt with rejected
  and returned items (§9.18–9.19), the five payment events and OrderPayment (§9.20), OrderManager (§9.10).
- **Core, Inventory (ch 8):** Inventory and InventoryEntry for goods (§8.4–8.5), ReservationRequest,
  ReservationIdentifier, Reservation and the reservation flow with an availability policy and a waiting list (§8.8–8.9).
- **Extras, later:** discounts — Discount, DiscountEvent, DiscountType and the order's discount context (§9.17;
  optional in the diagrams, and the book's add/remove and "latest wins" readings conflict); SalesTaxPolicy (§9.9,
  a lookup table; TaxOnLine stands alone); the optional account snapshots on OrderPayment; adding returned items to an
  event after the fact; inventory's outstanding purchase orders and restock policy (§8.5, optional, and they would make
  Inventory depend on Order); service inventory and the capacity manager (§8.6–8.7, need 5b's service extra).
- **Not code:** payment strategies (§9.21), the order processes (§9.22–9.28, used here as test scenarios), order
  documents (§9.29), the shopping basket (§9.30.3).

## Global Constraints

Everything in the Phase 1–2 plan's Global Constraints still applies (immutability, `List.copyOf`, nullable optional
components documented as such, `Preconditions.requireNonBlank`, NPE naming the field / IAE for malformed values,
`RuleViolationException` with a `§` section for cross-object book rules, `NoSuchElementException` for unknown
references, display names citing sections and never quoting the book, identity equality for things with identity,
a one-line comment where the Java shape departs from the UML). In addition:

- `Payment` and `PaymentMethod` go in `dev.archetypes.money` (still depending only on `common` and `quantity`).
- New package `dev.archetypes.order` may depend on `common`, `party`, `partyrelationship` (for `PartySummary`), `money`
  and `product`. New package `dev.archetypes.inventory` may depend on `common`, `partyrelationship`, `rule` and `product`.
  `order` and `inventory` must not depend on each other.
- Amounts are `Money`; counts of items are `int`; dates are `Instant`.
- **Git:** branch `phase-5c-order-inventory-payment` off `main` once 5b is merged. **Never commit** unless the user asks
  in that moment. Each task ends at a checkpoint.

## Decisions this plan makes (Claude's calls on book ambiguities)

**Payment**

1. **Payment holds Money; it isn't a kind of Money.** Figure 11.7 draws Payment as a subtype of Money; records can't
   extend, and a payment *has* an amount. `Payment(Money amount, Instant dateMade, Instant dateReceived, Instant dateDue, Instant dateCleared, PaymentMethod method)`,
   all but `amount` nullable. Payer and payee aren't fields (the book draws no party link); an order's roles supply
   them, which keeps `money` free of `party`.
2. **PaymentMethod is sealed over `Cash`, `Check` and `PaymentCard`.** A card's credit or debit details are a nullable
   sealed `CardAccount` (`CreditAccount(Money creditLimit, Money dailyWithdrawalLimit)`, `DebitAccount(Money dailyWithdrawalLimit)`),
   null for the other card types the book mentions. **The card verification code is left out**: card-industry rules
   forbid storing it after authorization, and a library type invites storing it.

**Order**

3. **One `Order` record with an `OrderKind` (PURCHASE, SALES)**, not two subclasses: the kinds differ by three fields
   (`dateSent` for a purchase order; `datePurchaseOrderReceived`, `customerPurchaseOrderReference` for a sales order,
   all nullable and refused on the other kind) and by which events they accept. Identity equality on `OrderIdentifier`.
4. **Status is derived** from the trail: no lifecycle event → INITIALIZING; open → OPEN; open then close → CLOSED;
   open then cancel → CANCELLED. Each lifecycle event at most once; close and cancel need OPEN (Figure 9.12 has no
   cancel from INITIALIZING — a draft is discarded with `OrderManager.removeOrder`).
5. **Assembly vs amendment (§9.13).** While INITIALIZING, `withLine`, `withoutLine`, `withChargeLine`, `withParty`,
   `withOrderReceiver`, `withTermsAndConditions` edit the order directly and leave no trail; in any other status they
   throw `RuleViolationException("§9.13", ...)`. After opening, changes go only through amend events.
6. **Opening checks completeness** (`RuleViolationException("§9.12", ...)`): at least one line (Figure 9.1, 1..*);
   VENDOR, PAYMENT_RECEIVER, ORDER_INITIATOR and PURCHASER present (Figure 9.5, multiplicity 1); every line resolves to
   a delivery receiver, its own or the order's (§9.7).
7. **Lines (§9.5).** `numberOrdered ≥ 1`; a line with a serial number has exactly 1; every line and charge line has at
   least one `TaxOnLine` (§9.9, 1..*), so it's checked at construction. `OrderLineIdentifier`s are unique within an
   order across lines, line charges and order charges (§9.8). `unitPrice` is Money, as the book draws it.
8. **Totals** (the book defines none; payments need one): line value = unit price × number ordered; each tax =
   `taxationRate`% of the amount it's on; order total = lines + all charge lines + all taxes. Every amount in an order
   is in one currency (IAE otherwise). Unrounded; callers round.
9. **Events** form a sealed `OrderEvent` family. Each carries `Authorization(List<PartySignature> signatures, Instant dateAuthorized)`
   (§9.11; `Authorization.NONE` when none is needed). The book's `orderIdentifier` is implied by the trail holding it, and
   `processed` by synchronous processing, so neither is a field. `Order accept(OrderEvent)` returns the new order.
10. **Amend events record what they replaced** (§9.14–9.16): the caller builds the event with the new value; `accept`
    appends a copy that also holds the original (line, party summary or terms). Line replacement gives the new line its
    own identifier in the old line's position, as Figure 9.14 shows. Removing a mandatory party role, or the order
    receiver while a line has no receiver of its own, is refused. `DeliveryReceiver` wraps a `PartySummary` (records
    can't extend); the receiver roles take one, the other roles a plain summary (Table 9.13).
11. **Which kind accepts which event** (Tables 9.11–9.14): despatch, accept-payment and make-refund only on sales
    orders; receipt, make-payment and accept-refund only on purchase orders; invoice, lifecycle and amend events on
    both. All need OPEN, except that refunds are also accepted once CANCELLED (§9.12 has refunds follow a cancellation).
    Wrong kind or status → `RuleViolationException` with the table's section.
12. **Rejections and assessment change a past event.** `Order rejectItems(String despatchOrDeliveryIdentifier, OrderLineIdentifier, List<RejectedItem>)`
    and `Order markAssessed(String deliveryIdentifier, OrderLineIdentifier)` replace that event in the trail with an
    updated copy (§9.18–9.19), in any status after opening. They're the only edits to a past event.
13. **Derived quantities:** per line, `numberDespatched` (sales) or `numberReceived` and `numberAccepted` = received −
    rejected (purchase); `numberOutstanding` = ordered − despatched (sales) or − accepted (purchase), never below 0.
    Over-delivery isn't refused (§9.19 expects surplus). Money: `amountPaid` = payments in − refunds out for the order's
    kind; `balance` = total − amount paid (negative when overpaid).
14. **A payment event with no line identifier is for the whole order** (§9.20). Invoice identifiers aren't checked
    against earlier invoice events (a payment may precede its invoice under some payment strategies, §9.21).

**Inventory**

15. **Instances are values; Inventory holds reservation state.** The book puts a reservation status on each
    ProductInstance; here the manager keeps a serial-number → reservation map, and an instance's status is a query.
    Instances in stock must have a serial number, since reservations refer to them by it (Figure 8.8); identical goods
    get generated ones.
16. **One entry per product type.** `InventoryEntry(ProductType type, RuleSet availabilityPolicy, RuleSet cancellationPolicy)`,
    both policies nullable (no rules = always allowed). The book's `findInventoryEntry` returns an array; here it's an
    `Optional`. Adding an instance whose type has no entry creates one with no policies (Table 8.2).
17. **Reserving is all or nothing.** `makeReservation(request, at)` checks the availability policy against the request's
    context (`RuleViolationException("§8.8", ...)` if it fails), then reserves `numberRequested` available instances
    oldest-first, or puts the whole request on the waiting list. It returns a sealed
    `ReservationOutcome` (`Reserved(Reservation)` or `WaitListed(ReservationRequest)`); the book returns a Reservation
    and leaves waiting implicit.
18. **The waiting list is first come, first served** by `dateReceived`, retried whenever instances are added or a
    reservation is cancelled; a reservation made from the list is actioned at the instant of that event.
19. **Cancelling** (§8.9, Table 8.3) evaluates the reservation's cancellation policy (copied from the entry when the
    reservation is made) against the given context; `false` if it fails, otherwise the instances become available and
    the waiting list is retried. `fulfilReservation(id)` removes a reservation's instances from stock (delivery); a
    fulfilled reservation can't be cancelled. `removeProductInstance` refuses a reserved instance.
20. **Counts:** available = in stock and unreserved; reserved = in stock and reserved. Goods arriving later don't count
    (that needs the outstanding-purchase-order extra).

## As built (2026-12-02)

Additions made during the build or after review, beyond the Decisions above:

- Order: a new line may not take an identifier the trail already refers to (a deleted line's history must not pass
  to a newcomer); a refund can't exceed the amount paid (§9.20); `rejectItems` needs at least one item; payment
  events name order lines only, not charge lines; amounts on order payments must be positive.
- Inventory: `cancelReservation` also withdraws a request still on the waiting list (no policy check), so an
  oversized request can't block its product for good; reservation identifiers are never reused; cancelling can't
  predate the reservation; `Reservation` and `ReservationRequest` compare by identifier. Re-adding an entry
  replaces its policies and keeps its stock; an entry with waiting requests can't be removed.
- Known limits, left as they are: arrival instants are not used to filter stock (calls are assumed to arrive in
  time order); a waiting request is checked against the availability policy only when it arrives.

## Review Focus

1. **Events in the wrong status or on the wrong kind** (despatch on a purchase order, amend while INITIALIZING, a
   second open, close after cancel) → `RuleViolationException` citing the section; the order is unchanged. Pinned in Tasks 4–6.
2. **Opening an incomplete order** (no lines, no purchaser, a line with no receiver anywhere) → refused. Pinned in Task 3.
3. **Mixed currencies** across lines, charges and payments → IAE, never a total in two currencies. Pinned in Tasks 2, 3 and 6.
4. **Over- and under-payment** (total 100: pay 60 → balance 40; pay 120 → −20, then refund 20 → 0). Pinned in Task 6.
5. **Reservation contention** (two requests for the last items; cancel releases them to the waiting list in arrival
   order; a reserved instance can't be sold out from under its reservation). Pinned in Task 9.

---

### Task 1: Payment and payment methods

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/money/{Payment,PaymentMethod,Cash,Check,PaymentCard,CardAccount,CreditAccount,DebitAccount}.java`
- Test: `archetypes/src/test/java/dev/archetypes/money/PaymentTest.java`

**Interfaces:**
- Produces:
  - `record Payment(Money amount, Instant dateMade, Instant dateReceived, Instant dateDue, Instant dateCleared, PaymentMethod method)` with `Payment(Money amount)` (Table 11.7; Decision 1)
  - `sealed interface PaymentMethod permits Cash, Check, PaymentCard`; `record Cash()`;
    `record Check(String accountName, String accountNumber, String checkNumber, String payee, Instant dateWritten, String bankName, String bankAddress, String bankIdentificationNumber)` (Table 11.8, all mandatory);
    `record PaymentCard(String cardAssociationName, String cardNumber, String nameOnCard, Instant expiryDate, String billingAddress, Instant validFrom, String issueNumber, CardAccount account)` (Table 11.9; last three nullable; Decision 2)
  - `sealed interface CardAccount permits CreditAccount, DebitAccount`

- [ ] **Step 1: Write the failing tests**
  - `"§11.9 a payment is an amount, with optional dates and method"`: null amount → NPE; dates optional
  - `"§11.9 a payment's dates are in order"`: `dateCleared` before `dateMade` → IAE (the only ordering the table implies)
  - `"§11.9.1 cash carries nothing"`; `"§11.9.2 a check names its account, payee and bank"`: blank payee → IAE
  - `"§11.9.3 a card has a number, holder and expiry"`: `validFrom` after `expiryDate` → IAE; credit account limits in one currency (IAE otherwise)
- [ ] **Step 2:** `./gradlew :archetypes:test` → FAIL.
- [ ] **Step 3:** Implement per Interfaces.
- [ ] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [ ] **Step 5: Checkpoint.**

### Task 2: Order lines, charges and taxes

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/order/{OrderIdentifier,OrderLineIdentifier,TaxOnLine,ChargeLine,DeliveryReceiver,PartySummaryRoleInOrder,OrderLine}.java`
- Test: `archetypes/src/test/java/dev/archetypes/order/OrderLineTest.java`

**Interfaces:**
- Consumes: `ProductIdentifier`, `SerialNumber` (5b), `Money`, `PartySummary`
- Produces:
  - `record OrderIdentifier(String identifier) implements UniqueIdentifier` with `random()`; `record OrderLineIdentifier(String identifier) implements UniqueIdentifier` with `of(int sequence)` (§9.5: a sequence number suffices)
  - `record TaxOnLine(String taxationType, BigDecimal taxationRate, String comment)` with `Money calculateTax(Money amount)` (rate a percentage ≥ 0; comment nullable)
  - `record ChargeLine(OrderLineIdentifier id, Money amount, String description, String comment, List<TaxOnLine> taxes)` (taxes 1..*) with `Money taxTotal()`
  - `record DeliveryReceiver(PartySummary summary, String deliveryInstructions)` (instructions nullable)
  - `enum PartySummaryRoleInOrder { VENDOR, SALES_AGENT, PAYMENT_RECEIVER, ORDER_INITIATOR, PURCHASER, ORDER_RECEIVER, ORDER_LINE_RECEIVER }` (Table 9.7)
  - `record OrderLine(OrderLineIdentifier id, ProductIdentifier productType, SerialNumber serialNumber, String description, String comment, int numberOrdered, Money unitPrice, Instant expectedDeliveryDate, DeliveryReceiver receiver, List<TaxOnLine> taxes, List<ChargeLine> charges)`
    (nullable: serial number, comment, expected date, receiver) with `Money value()`, `Money total()` (value + its taxes + its charges and their taxes), `withNumberOrdered(int)`; Decision 7

- [ ] **Step 1: Write the failing tests**
  - `"§9.9 tax is a percentage of the amount it's on"`: UK VAT 17.5% of £100 = £17.50; zero rate gives £0; negative rate → IAE
  - `"§9.5 identical items share a line, tracked items get one each"`: 5 identical → `numberOrdered` 5, no serial; a line with a serial and `numberOrdered` 2 → IAE; 0 → IAE
  - `"§9.9 every line and charge carries a tax, even a zero one"`: empty taxes → IAE
  - `"§9.8 a line can carry its own charges"`: a £5 packaging charge with 17.5% VAT on a £100 line → `total()` = 100 + 17.50 + 5 + 0.875
  - `"§9.8 a line's charges use identifiers distinct from the line"`: a charge with the line's own id → IAE
  - Mixed currencies within a line (unit price £, charge €) → IAE
- [ ] **Step 2:** `./gradlew :archetypes:test` → FAIL.
- [ ] **Step 3:** Implement per Interfaces.
- [ ] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [ ] **Step 5: Checkpoint.**

### Task 3: Orders: assembly, totals and opening

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/order/{Order,OrderKind,OrderStatus,OrderEvent,Authorization,OpenEvent,CloseEvent,CancelEvent,ReturnedItem}.java`
- Test: `archetypes/src/test/java/dev/archetypes/order/{OrderAssemblyTest,OrderLifecycleTest}.java`

**Interfaces:**
- Consumes: Task 2; `PartySignature`
- Produces:
  - `enum OrderKind { PURCHASE, SALES }`; `enum OrderStatus { INITIALIZING, OPEN, CLOSED, CANCELLED }`
  - `record Authorization(List<PartySignature> signatures, Instant dateAuthorized)` with `NONE` (dateAuthorized nullable only when there are no signatures)
  - `sealed interface OrderEvent { Authorization authorization(); }` — permits grow in Tasks 4–6; this task adds `record OpenEvent(Authorization)`, `record CloseEvent(Authorization)`, `record CancelEvent(Authorization, String reason, List<ReturnedItem> returnedItems)`
  - `record ReturnedItem(OrderLineIdentifier line, String reason)` (reason nullable; one per item)
  - `record Order(OrderIdentifier id, OrderKind kind, Instant dateCreated, String salesChannel, String termsAndConditions, Map<PartySummaryRoleInOrder, PartySummary> parties, DeliveryReceiver orderReceiver, List<OrderLine> lines, List<ChargeLine> charges, Instant dateSent, Instant datePurchaseOrderReceived, String customerPurchaseOrderReference, List<OrderEvent> events)`
    with `static Order purchaseOrder(OrderIdentifier, Instant dateCreated, String salesChannel)`, `static Order salesOrder(...)` (same), the INITIALIZING editors of Decision 5,
    `OrderStatus status()`, `Money total()`, `Optional<OrderLine> line(OrderLineIdentifier)`, `Order accept(OrderEvent)`
    (`parties` holds the five non-receiver roles; receivers live on the order and its lines)

- [ ] **Step 1: Write the failing tests**
  - `"§9.3 a new order is initializing and can be assembled"`: the Figure 9.9 purchase order: 1 trap, 10 bandages, 3 splints totalling $100.00 with zero-rated tax
  - `"§9.5 line identifiers are unique within an order"`: a second line or order charge with a used id → IAE
  - `"§9.4 kind-specific fields"`: `customerPurchaseOrderReference` on a purchase order → IAE; `dateSent` on a sales order → IAE
  - `"§9.12 opening needs lines, the four mandatory roles and a receiver for every line"`: each missing piece → `RuleViolationException` starting `"§9.12"`; with an order receiver, lines need none; without one, a line lacking its own is refused
  - `"§9.12 status follows the lifecycle events"`: none → INITIALIZING; open → OPEN; open+close → CLOSED; open+cancel("customer changed mind") → CANCELLED
  - `"§9.12 each lifecycle event happens once, in order"`: second open, close or cancel while INITIALIZING, anything after CLOSED → refused; the refused order is unchanged
  - `"§9.13 an open order is no longer assembled directly"`: `withLine` on an OPEN order → `RuleViolationException` starting `"§9.13"`
  - `"§9.30.2 a requisition opens with its approvals"`: an `OpenEvent` carrying a manager's `PartySignature` and `dateAuthorized`; signatures with no date → IAE
  - `"§9.3 an order's amounts are in one currency"`: a € line on a £ order → IAE
  - Identity: two versions of one order are `equals`; the events list is copied
- [ ] **Step 2:** `./gradlew :archetypes:test` → FAIL.
- [ ] **Step 3:** Implement per Interfaces and Decisions 3–9.
- [ ] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [ ] **Step 5: Checkpoint.**

### Task 4: Amend events

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/order/{AmendOrderLineEvent,AmendPartySummaryEvent,AmendTermsAndConditionsEvent}.java`
- Modify: `OrderEvent.java` (permits), `Order.java` (`accept`)
- Test: `archetypes/src/test/java/dev/archetypes/order/AmendEventTest.java`

**Interfaces:**
- Produces (Decision 10; `reason` nullable on all three; the `original…` components are null when built and filled by `accept`):
  - `record AmendOrderLineEvent(Authorization, String reason, OrderLineIdentifier target, OrderLine newOrderLine, OrderLine originalOrderLine, List<ReturnedItem> returnedItems)` — target + new line = replace; no target + new line = add; target + no new line = delete; neither → IAE (Table 9.12)
  - `record AmendPartySummaryEvent(Authorization, String reason, PartySummaryRoleInOrder role, OrderLineIdentifier line, PartySummary newSummary, DeliveryReceiver newReceiver, PartySummary originalSummary, DeliveryReceiver originalReceiver)` — `line` only with ORDER_LINE_RECEIVER; receiver roles use `newReceiver`, others `newSummary`; both null = delete (Table 9.13)
  - `record AmendTermsAndConditionsEvent(Authorization, String reason, String newTermsAndConditions, String oldTermsAndConditions)` — null new value deletes (§9.16)

- [ ] **Step 1: Write the failing tests** (an OPEN order with lines 1–4)
  - `"§9.14 replacing a line keeps its place and records the original"`: replace 2 with 5 → lines 1,5,3,4; the trail's event holds line 2 as original
  - `"§9.14 adding and deleting lines"`: add 5 → 1,2,3,4,5 with no original; delete 2 → 1,3,4, the event holds line 2; deleting the only line → refused (§9.12, 1..*)
  - `"§9.15 the six party-summary amendments"`: replace, add and delete a line receiver (line set, role ORDER_LINE_RECEIVER) and the sales agent (no line); a line id with SALES_AGENT → IAE; a plain summary for a receiver role → IAE; deleting the purchaser → refused
  - `"§9.16 amending terms keeps the old ones"`: add "delivery within 28 days", change to 30 days (event holds 28), delete
  - `"§9.13 amendments need an open order"`: on INITIALIZING and on CLOSED → refused
  - `"§9.14 surplus items go back"`: an amendment from 10 to 6 carrying four `ReturnedItem`s keeps them on the event
- [ ] **Step 2:** `./gradlew :archetypes:test` → FAIL.
- [ ] **Step 3:** Implement per Interfaces.
- [ ] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [ ] **Step 5: Checkpoint.**

### Task 5: Despatch and receipt

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/order/{DespatchEvent,DespatchLine,ReceiptEvent,ReceiptLine,RejectedItem}.java`
- Modify: `OrderEvent.java`, `Order.java` (`accept`, `rejectItems`, `markAssessed`, derived counts)
- Test: `archetypes/src/test/java/dev/archetypes/order/DeliveryTest.java`

**Interfaces:**
- Produces:
  - `record RejectedItem(String reason)` (one per item, §9.18)
  - `record DespatchLine(OrderLineIdentifier line, int numberDespatched, List<RejectedItem> rejectedItems)`; `record DespatchEvent(Authorization, String despatchIdentifier, Instant date, String shippingInstructions, List<DespatchLine> lines)` (lines 1..*)
  - `record ReceiptLine(OrderLineIdentifier line, int numberReceived, boolean isAssessed, List<RejectedItem> rejectedItems)` with `numberAccepted()`; `record ReceiptEvent(Authorization, String deliveryIdentifier, Instant date, List<ReceiptLine> lines)`
  - On `Order`: `rejectItems`, `markAssessed` (Decision 12); `int numberDespatched(OrderLineIdentifier)`, `numberReceived`, `numberAccepted`, `numberOutstanding` (Decision 13)

- [ ] **Step 1: Write the failing tests**
  - `"§9.18 a sales order despatches against its lines"`: 3 of 5 despatched → outstanding 2; a second despatch of 2 → 0; a despatch line for an unknown line id → `NoSuchElementException`
  - `"§9.19 a purchase order receives and assesses"`: 10 received, 2 rejected with reasons → accepted 8, outstanding counts accepted; `markAssessed` flips `isAssessed`
  - `"§9.18 rejections are recorded on the despatch they came in"`: `rejectItems("D-1", line, …)` on a CLOSED order still works; an unknown despatch id → `NoSuchElementException`
  - `"§9.18 despatch is for sales orders, receipt for purchase orders"`: the other way → `RuleViolationException`
  - `"§9.19 over-delivery is recorded, not refused"`: 12 received of 10 → outstanding 0
  - Duplicate despatch identifier → IAE; `numberDespatched` 0 → IAE
- [ ] **Step 2:** `./gradlew :archetypes:test` → FAIL.
- [ ] **Step 3:** Implement per Interfaces.
- [ ] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [ ] **Step 5: Checkpoint.**

### Task 6: Invoices and payments

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/order/{OrderPayment,PaymentEvent,InvoiceEvent,MakePaymentEvent,AcceptRefundEvent,AcceptPaymentEvent,MakeRefundEvent}.java`
- Modify: `OrderEvent.java`, `Order.java` (`accept`, `amountPaid`, `balance`)
- Test: `archetypes/src/test/java/dev/archetypes/order/PaymentEventTest.java`

**Interfaces:**
- Consumes: `Payment` (Task 1)
- Produces:
  - `record OrderPayment(Payment payment)` (the optional account snapshots are an extra)
  - `sealed interface PaymentEvent extends OrderEvent permits InvoiceEvent, MakePaymentEvent, AcceptRefundEvent, AcceptPaymentEvent, MakeRefundEvent { OrderLineIdentifier line(); String invoiceIdentifier(); OrderPayment payment(); }` (line and invoice id nullable)
  - each subtype a record of `(Authorization, OrderLineIdentifier line, String invoiceIdentifier, OrderPayment payment)`; `InvoiceEvent` adds `String despatchIdentifier` (nullable)
  - On `Order`: `Money amountInvoiced()`, `Money amountPaid()`, `Money balance()` (Decision 13)

- [ ] **Step 1: Write the failing tests** (a sales order totalling £100)
  - `"§9.20 accepting payment reduces the balance"`: accept £100 → balance 0; accept £60 → 40; accept £120 → −20, then make refund £20 → 0
  - `"§9.20 an invoice asks for payment but isn't one"`: invoice "INV-1" for £100 tied to despatch "D-1" → `amountInvoiced` 100, `amountPaid` 0
  - `"§9.20 payments match invoices by identifier and may name a line"`: an accept-payment naming "INV-1" and line 1 is recorded; a line id the order lacks → `NoSuchElementException`
  - `"§9.20 who pays depends on the order's kind"`: make-payment on a sales order and accept-payment on a purchase order → `RuleViolationException`; the purchase-order mirror of the first test passes with make-payment/accept-refund
  - `"§9.12 refunds may follow a cancellation"`: cancel after a £100 payment, then make refund £100 → accepted, balance back to total; accept-payment after cancel → refused
  - A payment in euros on a pound order → IAE
- [ ] **Step 2:** `./gradlew :archetypes:test` → FAIL.
- [ ] **Step 3:** Implement per Interfaces and Decisions 11, 13–14.
- [ ] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [ ] **Step 5: Checkpoint.**

### Task 7: The order manager

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/order/{OrderManager,InMemoryOrderManager}.java`
- Test: `archetypes/src/test/java/dev/archetypes/order/OrderManagerTest.java`

**Interfaces:**
- Produces: `interface OrderManager` (§9.10):
  `void addOrder(Order)` (new id; IAE if known); `Order saveDraft(Order)` (replace an INITIALIZING order);
  `Order process(OrderIdentifier, OrderEvent)` (`accept` and store); `boolean removeOrder(OrderIdentifier)` (INITIALIZING only, else `RuleViolationException("§9.12", ...)`);
  `Optional<Order> findOrder(OrderIdentifier)`; `List<Order> findOrders(PartyIdentifier, PartySummaryRoleInOrder)`;
  `List<Order> findOrders(ValidityPeriod created)`; plus `InMemoryOrderManager`

- [ ] **Step 1: Write the failing tests**
  - `"§9.10 the manager finds orders by identifier, party role and creation date"`: party matched through `PartySummary.identifier()` (a summary with no identifier matches nothing); the receiver roles search the order and line receivers
  - `"§9.10 processing stores the new version"`; a refused event leaves the stored order unchanged
  - `"§9.12 only a draft can be removed"`; `saveDraft` of an open order → refused
- [ ] **Step 2:** `./gradlew :archetypes:test` → FAIL.
- [ ] **Step 3:** Implement per Interfaces.
- [ ] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [ ] **Step 5: Checkpoint.**

### Task 8: Inventory entries and stock

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/inventory/{InventoryEntry,Inventory,InMemoryInventory}.java`
- Test: `archetypes/src/test/java/dev/archetypes/inventory/InventoryTest.java`

**Interfaces:**
- Consumes: `ProductType`, `ProductInstance`, `ProductIdentifier`, `SerialNumber` (5b); `RuleSet`
- Produces:
  - `record InventoryEntry(ProductType type, RuleSet availabilityPolicy, RuleSet cancellationPolicy)` (policies nullable; Decision 16)
  - `interface Inventory` (§8.4, Table 8.2) — this task's part:
    `void addInventoryEntry(InventoryEntry)`; `void removeInventoryEntry(ProductIdentifier)` (refused while it holds stock);
    `Optional<InventoryEntry> findInventoryEntry(ProductIdentifier)`; `List<ProductType> productTypes()`;
    `void addProductInstance(ProductInstance, Instant at)`; `void removeProductInstance(SerialNumber)`;
    `List<ProductInstance> productInstances(ProductIdentifier)`; `int numberAvailable(ProductIdentifier)`; `int numberReserved(ProductIdentifier)`
  - `final class InMemoryInventory implements Inventory`

- [ ] **Step 1: Write the failing tests**
  - `"§8.4 an entry holds the instances of one product type"`: add 20 widgets → available 20; `productInstances` returns them in arrival order
  - `"§8.4 adding an instance of an unknown type creates its entry"` (Table 8.2)
  - `"§8.9 instances in stock need serial numbers"`: an instance without one → IAE; the same serial twice → IAE
  - `"§8.4 selling removes the instance"`: `removeProductInstance` → available 19; unknown serial → `NoSuchElementException`
  - `"§8.4 an entry holding stock can't be removed"`
- [ ] **Step 2:** `./gradlew :archetypes:test` → FAIL.
- [ ] **Step 3:** Implement per Interfaces.
- [ ] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [ ] **Step 5: Checkpoint.**

### Task 9: Reservations

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/inventory/{ReservationIdentifier,ReservationRequest,Reservation,ReservationStatus,ReservationOutcome}.java`
- Modify: `Inventory.java`, `InMemoryInventory.java`
- Test: `archetypes/src/test/java/dev/archetypes/inventory/ReservationTest.java`

**Interfaces:**
- Consumes: Task 8; `PartySummary`, `RuleContext`
- Produces:
  - `record ReservationIdentifier(String identifier) implements UniqueIdentifier` with `random()`
  - `record ReservationRequest(ReservationIdentifier id, ProductIdentifier product, Instant dateReceived, int numberRequested, PartySummary requester, List<PartySummary> receivers, RuleContext context)` (Table 8.6; receivers 1..*, may include the requester; context nullable = no facts)
  - `record Reservation(ReservationRequest request, Instant dateActioned, List<SerialNumber> instances, RuleSet cancellationPolicy)` (policy nullable)
  - `enum ReservationStatus { AVAILABLE, RESERVED }`
  - `sealed interface ReservationOutcome permits ReservationOutcome.Reserved, ReservationOutcome.WaitListed`
  - On `Inventory` (Table 8.3; Decisions 15, 17–19): `ReservationOutcome makeReservation(ReservationRequest, Instant at)`;
    `boolean cancelReservation(ReservationIdentifier, RuleContext cancellationContext, Instant at)`;
    `void fulfilReservation(ReservationIdentifier)`; `Optional<Reservation> findReservation(ReservationIdentifier)`;
    `List<Reservation> findReservations(ValidityPeriod received, String requesterName)` (name nullable = any; ignores case);
    `List<ReservationRequest> waitingList()`; `ReservationStatus reservationStatus(SerialNumber)`

- [ ] **Step 1: Write the failing tests**
  - `"§8.9 a reservation holds available instances for its receivers"`: 20 widgets, Bob requests 12 → `Reserved`, 12 serials, actioned at `at`; available 8, reserved 12; those serials are RESERVED
  - `"§8.9 a request that can't be met waits"`: then request 10 → `WaitListed`; nothing reserved for it
  - `"§8.9 the waiting list is served in arrival order"`: two waiting requests (5 then 3); adding 3 instances serves neither (first come, first served, all or nothing); adding 2 more serves the 5; the reservation is actioned at the add instant, after `dateReceived`
  - `"§8.8 the availability policy can refuse"`: an over-18 rule on a wine entry: context with age 17 → `RuleViolationException` starting `"§8.8"`; age 30 → reserved; no context → `NoSuchElementException` naming the fact
  - `"§8.9 cancelling releases the instances and serves the waiting list"`: cancel Bob's 12 → `true`, available 20 again, the waiting request is then reserved
  - `"§8.9 the cancellation policy can forbid cancelling"`: a "no cancellation within 1 day" rule failing → `false`, still reserved
  - `"§8.9 a reserved instance can't be sold from under its reservation"`: `removeProductInstance` on a reserved serial → `RuleViolationException`; `fulfilReservation` removes the 12 and the reservation, and a later cancel → `NoSuchElementException`
  - `"§8.9 reservations are found by identifier, or by date received and requester"`
  - Receivers empty → IAE; `numberRequested` 0 → IAE; a duplicate reservation identifier → IAE
- [ ] **Step 2:** `./gradlew :archetypes:test` → FAIL.
- [ ] **Step 3:** Implement per Interfaces.
- [ ] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [ ] **Step 5: Checkpoint.**

### Task 10: Terminal story and roadmap

**Files:**
- Modify: `example-terminal/src/main/java/dev/archetypes/example/terminal/Story.java`,
  `example-terminal/src/test/java/dev/archetypes/example/terminal/StoryTest.java`, `ROADMAP.md`

- [ ] **Step 1:** Extend `StoryTest` with four lines after the last existing one (numbering follows on):
  - `"N. Acme stocks 20 widgets and reserves 12 for Bob Jones"`
  - `"N+1. Sales order for Bob Jones opened: 12 x Widget at £2.25 + VAT 17.5% = £31.73"` (27.00 + 4.725, rounded half-up)
  - `"N+2. Despatched 12 widgets; Bob Jones paid £31.73 by card; balance £0.00"`
  - `"N+3. Order closed"`
- [ ] **Step 2:** `./gradlew :example-terminal:test` → FAIL.
- [ ] **Step 3:** In `Story`: stock 20 widgets in an `InMemoryInventory`, reserve 12, build a sales order from Acme
  (vendor, payment receiver) to Bob (order initiator, purchaser, order receiver) at the catalog's volume price, open it,
  despatch, accept a card payment of the rounded total, fulfil the reservation, close. The payment is the total rounded
  to pence, so the printed balance is the rounded difference.
- [ ] **Step 4:** `./gradlew build` → PASS; `./gradlew :example-terminal:run` prints the new lines.
- [ ] **Step 5:** `ROADMAP.md`: tick Order + Inventory and Payment with the plan path; record the extras from
  *Core and extras*; set *Current phase* to 6 and *Last updated*.
- [ ] **Step 6: Checkpoint.**
