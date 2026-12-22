# Phase 7n: Returned Items Added After the Fact Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Record items that come back after a cancellation or a line amendment by adding `ReturnedItem`s to that
`CancelEvent` or `AmendOrderLineEvent` once it is already in the order's trail, as the book's return-items
processes do (§9.25.4, Figure 9.28, Table 9.20 for purchase orders; §9.28.5, Figure 9.37, Table 9.28 for sales
orders). Phase 5c let returned items be given only when the event is first accepted and deferred this.

**Why next:** #11 in the agreed order of extras; batch 2 (7n) in ROADMAP Phase 7.

**Architecture:** In `dev.archetypes.order`: two `Order.returnItems` overloads, one taking the `CancelEvent` and one
the `AmendOrderLineEvent` from the trail, each replacing that event with a copy holding the extra items, the way
5c's `rejectItems` and `markAssessed` change a past despatch or receipt (5c Decision 12). No new event type, so the
sealed `OrderEvent`, every exhaustive switch and the Spring app's `OrderEventsJson` stay as they are; the Spring
fixtures gain an after-the-fact return so the JPA and JSON round trips cover it.

**Tech Stack:** Java 25, Gradle, JUnit Jupiter, AssertJ, jqwik; JaCoCo floors (`build.gradle.kts`) apply.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` §5. Phase 5c plan
(`docs/superpowers/plans/2026-12-02-phase-5c-order-inventory-payment.md`, "Extras, later" and Decision 12). Book:
ch 9 §9.12 (ReturnedItem), §9.14, §9.25.4, §9.28.5; Figures 9.28 and 9.37 and Tables 9.20 and 9.28 are images
(`graphics/09fig28.gif`, `09fig37.gif`, `09tab20.jpg`, `09tab28.jpg`).

## Global Constraints

- Earlier plans' constraints apply; JaCoCo floors hold (library 99%/99%, Spring 99%/98%).
- **Git:** branch `phase-7n-returned-items` from `main` at `ebb7f8b`. Never commit unless the user asks in that moment.
- Keep to `order`: 7o (account snapshots on OrderPayment) may touch the same package later.

## Decisions this plan makes (Claude's calls)

1. **Returns are added to the event that caused them, in place.** The book's processes add ReturnedItems to the
   CancelEvent or AmendOrderLineEvent (Tables 9.20, 9.28). `Order returnItems(CancelEvent, List<ReturnedItem>)` and
   `Order returnItems(AmendOrderLineEvent, List<ReturnedItem>)` replace that event in the trail with a copy whose
   `returnedItems` are the old ones followed by the new; the trail keeps its length and order. Two typed overloads
   rather than one taking any `OrderEvent`, so no other event can be passed.
2. **The event is named by value, as it sits in the trail.** Events have no identifiers; the caller passes the
   event taken from `events()` (for an amendment that is the accepted copy, holding `originalOrderLine`). An event
   not in the trail → `NoSuchElementException`. Two equal amendments can't be told apart; the first is changed,
   which leaves an equal trail either way.
3. **At least one item** → otherwise `IllegalArgumentException("§9.12 ...")` for a cancellation and
   `"§9.14 ..."` for an amendment, matching `rejectItems`.
4. **Which lines an item may name.** On a cancellation: a line of the order, as when the event is accepted. On an
   amendment: a line of the order, or any line identifier the trail refers to (the one `accept` already keeps from
   being reused, §9.5), since a replaced line's, or a line added and later deleted, items can still come back. Otherwise `NoSuchElementException`. *(Goes beyond the
   book, which gives no rule.)*
5. **Any status once the event exists, either kind of order.** A cancellation leaves the order CANCELLED, and
   returns arrive after it (§9.12); an amendment's surplus may come back after the order is closed. Both
   processes exist for purchase (§9.25.4) and sales (§9.28.5) orders. Same as `rejectItems` (5c Decision 12).
6. **No cap on how many items come back, and derived quantities don't change.** Accepting a cancel or amendment
   with returned items never checked them against deliveries (5c tests return items nothing delivered), so adding
   them later doesn't either; the book records returns without counting them against despatches or receipts.
   `numberOutstanding`, `numberAccepted` and money stay as 5c defines them; refunds remain separate events
   (§9.25.5, §9.28.6). Returned items are not rejected items (Table 9.28 tells them apart) and stay separate.
7. **No new event and no `OrderManager` method.** Like `rejectItems`, this is an `Order` method; the Spring app
   already stores `returnedItems` on both events, so it needs no code, only a fixture that exercises it.

## Review Focus

1. Existing returned items are kept and the new ones follow; the event keeps its place in the trail. Pinned in
   Task 1.
2. An event not in the trail, an empty list, or an item on a line the order never had → refused, order unchanged.
   Pinned in Task 1.
3. A line deleted, replaced, or added and later deleted still takes returns on an amendment. Pinned in Task 1.
4. Status and the derived counts are the same before and after. Pinned in Task 1.
5. Spring round trips keep the after-the-fact items. Pinned in Task 2.

### Task 1: Order.returnItems
- [x] Failing tests (`order/ReturnedItemsTest.java`) for Decisions 1–6, watched fail, then implement in
      `Order.java` (with `CancelEvent.withReturned` and `AmendOrderLineEvent.withReturned`). Library tests green.

### Task 2: Spring fixtures
- [x] `OrderFixtures.cancelledPurchaseOrder()` adds a return to its cancellation after the fact, and
      `closedSalesOrder()` one to its amendment; the mapper, JSON and JPA round trips stay green.
      `./gradlew build -q` green, coverage floors met.

### Task 3: Close out
- [ ] Independent review; tick 7n on `ROADMAP.md`; ask before committing.
