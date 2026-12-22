# Phase 7o: Account Snapshots on an Order Payment Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let an `OrderPayment` record which accounts the money left and arrived in, as the two optional
attributes `toAccount` and `fromAccount` that Figure 9.20 gives it and §9.20 calls a snapshot of the accounts in
the payment transaction. Phase 5c built `OrderPayment(Payment payment)` and deferred these.

**Why next:** #12 in the agreed order of extras; batch 2 (7o) in ROADMAP Phase 7.

**Architecture:** In `dev.archetypes.order`: `OrderPayment` gains two nullable `String` components after
`payment`, with a one-argument constructor kept for a payment with no snapshots. Nothing else in the library
changes: `Order` never reads them, so balances, the five payment events and every switch stay as they are. No new
package and no new cross-package edge: `OrderPayment` now imports `common.Preconditions`, which `order` already uses, and `order` → `money` already exists. The Spring app's
`OrderEventsJson` writes and reads the two fields beside each payment event's `payment`, and its fixtures carry
snapshots so the mapper, JSON and JPA round trips cover them.

**Tech Stack:** Java 25, Gradle, JUnit Jupiter, AssertJ, jqwik; JaCoCo floors (`build.gradle.kts`) apply.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` §5. Phase 5c plan
(`docs/superpowers/plans/2026-12-02-phase-5c-order-inventory-payment.md`, "Extras, later" and Task 6). Book:
ch 9 §9.20 and Figure 9.20 (an image, `graphics/09fig20.gif`: both attributes optional, typed `String`); ch 11
§11.9.2, which leaves Accounts to a future book.

## Global Constraints

- Earlier plans' constraints apply; JaCoCo floors hold (library 99%/99%, Spring 99%/98%).
- **Git:** branch `phase-7o-account-snapshots` from `main` at `075a2c5`. Never commit unless the user asks in that moment.
- Keep to `order` and the Spring app's order mapping; don't touch `money`.

## Decisions this plan makes (Claude's calls)

1. **The snapshots are text, not an Account type.** Figure 9.20 types both as an optional `String`, and the book
   has no Account archetype (§11.9.2 defers Accounts to a future book), so there is no `account` package to link
   to. A snapshot is what the account was called when the payment happened, so a later change to the account
   can't rewrite the payment's record. No new dependency between packages.
2. **Components in the figure's order:** `record OrderPayment(Payment payment, String toAccount, String
   fromAccount)`. `toAccount` is where the money goes, `fromAccount` where it comes from; javadoc says so.
3. **Both optional, never blank.** Null means no snapshot; a blank string → `IllegalArgumentException` via
   `Preconditions.requireNullOrNonBlank`, as for other optional strings. Either may be given alone.
4. **No rules between them or against the method.** The same account on both sides is allowed, and nothing is
   checked against a `Check`'s or card's own account details: the book gives no rule, and a check's account is
   the payer's while the snapshot may be a ledger account. *(Leaves out rules the book doesn't state.)*
5. **`new OrderPayment(payment)` stays** and means no snapshots, so the 23 existing callers, the terminal story and
   the Spring runner don't change.
6. **`Order` ignores them.** Amounts paid, invoiced, refunded and the balance are as 5c defines them; two payments
   differing only in snapshots are different values, so the trail keeps both.
7. **Spring: two fields on the payment event's JSON,** `toAccount` and `fromAccount`, beside `payment` (which stays
   the `Payment` alone). Rows written before 7o lack them and read back as no snapshots.

## Review Focus

1. Null allowed, blank refused, for each field; the one-argument constructor gives two nulls. Pinned in Task 1.
2. Snapshots don't change any balance and are kept on the accepted event in the trail. Pinned in Task 1.
3. JSON writes and reads both fields; old JSON without them still reads. Pinned in Task 2.
4. Mapper and JPA round trips keep the snapshots (via `OrderFixtures`). Pinned in Task 2.

## Tasks

### Task 1: OrderPayment snapshots
- [x] Failing tests (`order/OrderPaymentTest.java`) for Decisions 2–6, watched fail (compile error), then
      implement in `OrderPayment.java`. Library tests green.

### Task 2: Spring mapping
- [x] Failing `OrderEventsJsonTest` cases (snapshots round trip; JSON without the fields reads as none); give
      payments in `OrderFixtures.closedSalesOrder()` and the all-events list snapshots; implement in
      `OrderEventsJson`. `./gradlew build -q` green, coverage floors met.

### Task 3: Close out
- [ ] Independent review; tick 7o on `ROADMAP.md`; ask before committing.
