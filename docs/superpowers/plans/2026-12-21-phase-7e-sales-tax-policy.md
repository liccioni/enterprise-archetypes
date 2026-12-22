# Phase 7e: SalesTaxPolicy Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The prevailing rate for each category of sales tax (§9.9, Figure 9.7, Table 9.8), e.g. UK VAT's standard
rate of 17.5%, reduced 5%, zero and exempt, kept so that a `TaxOnLine` can be taken as a snapshot of the rate in
force when the line is written. A later change of rate leaves existing lines alone.

**Why next:** #2 in the agreed order of extras; it sits beside discounts (7d) on order lines.

**Architecture:** In `dev.archetypes.order`: a record `SalesTaxPolicy(taxationType, taxationRate)` and an
in-memory `SalesTaxPolicies` registry with `taxOnLine(taxationType, comment)`.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md`. Book: ch 9 §9.9; Figure 9.7 and Table 9.8 are
images (`graphics/09fig07.gif`, `graphics/09tab08.jpg`).

## Global Constraints

- Earlier plans' constraints apply; JaCoCo floors hold.
- **Git:** branch `phase-7e-sales-tax`, started on top of the uncommitted 7d work (it touches none of 7d's files
  apart from `ROADMAP.md`). Never commit unless the user asks in that moment.

## Decisions this plan makes (Claude's calls)

1. **A registry, not the OrderManager**, as with 7d's `DiscountTypes`: the book's OrderManager keeps the policies
   (add, get and remove by taxationType); here `SalesTaxPolicies` does, so `OrderManager` stays a store of orders.
2. **`taxationType` names the category** (Table 9.8's `standardRate`, `reducedRate`, `zeroRate`, `exempt`); the
   rate is a percentage, not negative, as `TaxOnLine`'s is. Zero-rated and exempt both have rate 0 and stay
   separate types, since the book says they mean different things for taxable turnover.
3. **Types are unique** in a registry; changing a rate is remove-then-add, as the book's operations allow, and
   `TaxOnLine`s already written keep the old rate because they are snapshots.
4. **`taxOnLine(taxationType, comment)`** gives a `TaxOnLine` with the policy's type and rate; an unknown type is
   `NoSuchElementException`.
5. **Not in this phase:** applying policies to orders automatically (callers pick the category per line), and
   storing policies in the Spring app (it has no registry to persist).

## Review Focus

1. A negative rate → IAE; a duplicate type → IAE; an unknown type → `NoSuchElementException`.
2. A `TaxOnLine` taken before a rate change keeps the old rate. Pinned in Task 1.
3. Table 9.8's four VAT categories work as given, including the two zero-rate ones.

### Task 1: SalesTaxPolicy and SalesTaxPolicies
- [ ] Failing tests (`order/SalesTaxPolicyTest.java`) for Decisions 2–4, then implement. `./gradlew build` green.

### Task 2: Close out
- [ ] Independent review; tick 7e on `ROADMAP.md`; ask before committing.
