# Phase 7d: Discounts Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Discounts on an order's total price (§9.17, Figure 9.17): monetary and percentage discounts, recorded by
a `DiscountEvent` in the audit trail, with the most recently authorized event in force. Discount types whose
eligibility is a rule set offer a discount for a given context. The Spring app stores the new event.

**Why next:** #1 in the agreed order of extras (ROADMAP Phase 7).

**Architecture:** In `dev.archetypes.order`: a sealed `Discount` (`MonetaryDiscount`, `PercentageDiscount`), a
`DiscountEvent` joining the sealed `OrderEvent`, `Order.discounts()` and `Order.discountedTotal()`, and a
`DiscountType` with an in-memory `DiscountTypes` registry. In `example-spring`, `OrderEventsJson` stores the event.

**Tech Stack:** Java 25, Gradle, JUnit Jupiter, AssertJ, jqwik; JaCoCo floors (`build.gradle.kts`) apply.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md`. Phase 5c plan:
`docs/superpowers/plans/2026-12-02-phase-5c-order-inventory-payment.md`. Book: ch 9 §9.17; Figure 9.17 is an image
(`graphics/09fig17.gif`).

## Global Constraints

- Earlier plans' constraints apply. `dev.archetypes.order` already depends on `money`, `rule` and `party`.
- **Git:** branch `phase-7d-discounts` from `main` at `1c2401d`. Never commit unless the user asks in that moment.

## Decisions this plan makes (Claude's calls)

1. **Discounts work on `Money`, not `Price`.** The book's `calculateDiscountedPrice(Price)` discounts the order's
   total, and the order's total is money; `Price` (ch 7) is a catalog price with validity and rules.
   `Discount.apply(Money total)` returns the discounted money.
2. **A monetary discount never takes the total below zero**; it is in the order's currency (checked with the
   order's other amounts, §9.3). **A percentage discount** is greater than 0 and at most 100. Both need a reason
   (the book's `reason`).
3. **`DiscountEvent(authorization, discounts, add)`**: one or more discounts (1..*). It needs a `dateAuthorized`,
   because the book puts in force the event with the most recent one; signatures may be empty for automated
   discounts. Ties go to the event later in the trail. `add = false` withdraws: when the event in force has
   `add = false`, no discounts apply, and its list records what was withdrawn.
4. **Accepted only while OPEN**, on purchase and sales orders alike (§9.13's rule for changes once open).
5. **`discountedTotal()`** applies the discounts in force in listed order, each to the running total. `total()`
   keeps meaning the price before discounts. **`balance()` now uses the discounted total**, since that is what the
   purchaser owes; orders without discounts are unchanged.
6. **`DiscountType(name, eligibility, discount)`** offers its discount when its `RuleSet` holds for a context. The
   book hangs discount types and the order's `discountContext` on the OrderManager and Order; here a
   `DiscountTypes` registry holds them and the caller passes the context, so `OrderManager` stays a store and
   `Order` gains no component that every host would have to persist.
7. **Spring:** `DiscountEvent` stored as JSON like the other events; discount types aren't stored (the Spring app
   has no registry to persist).

## Review Focus

1. A monetary discount larger than the total → zero, not negative. Pinned in Task 1.
2. Percentage 0, negative or above 100 → IAE. Pinned in Task 1.
3. The most recent `dateAuthorized` wins, regardless of trail order; a withdrawal in force means no discounts.
   Pinned in Task 2.
4. A discount in another currency → IAE (§9.3); a discount on a non-OPEN order → `RuleViolationException`.
   Pinned in Task 2.
5. Orders without discounts: `total()`, `balance()` and the stories unchanged.

### Task 1: Discount, MonetaryDiscount, PercentageDiscount
- [ ] Failing tests (`order/DiscountTest.java`), then implement. `./gradlew :archetypes:test` green.

### Task 2: DiscountEvent and the order
- [ ] Failing tests (`order/DiscountEventTest.java`) for Decisions 3–5, then implement. Library tests green.

### Task 3: DiscountType and DiscountTypes
- [ ] Failing tests (`order/DiscountTypeTest.java`), then implement.

### Task 4: Spring JSON
- [ ] Failing round-trip test in `OrderEventsJsonTest`, then implement. `./gradlew build` green, coverage floors met.

### Task 5: Close out
- [ ] Independent review; tick 7d on `ROADMAP.md`; ask before committing.
