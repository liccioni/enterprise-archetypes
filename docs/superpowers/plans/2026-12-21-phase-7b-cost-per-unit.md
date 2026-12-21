# Phase 7b: Cost per Unit Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Dividing money by a non-monetary quantity gives a cost per unit, e.g. £18.37 per man-hour or €4 per
kilo, as Table 11.5 allows. Phase 4 left this out ("left for later" in `Money`'s Javadoc). Then the terminal
story's hourly rate becomes a real cost per man-hour instead of a bare `Money` multiplied by a number.

**Why next:** it is the smallest remaining item, and it is the book's own core (Table 11.5), not an extension.

**Architecture:** A new record `CostPerUnit(Money cost, Unit unit)` in `dev.archetypes.money`: the cost of one
`unit`. `Money.divide(Quantity)` makes one; `CostPerUnit.costOf(Quantity)` turns it back into money.

**Tech Stack:** Java 25, Gradle (existing build), JUnit Jupiter, AssertJ, jqwik.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` (§5.1–5.3). Phase 4 plan:
`docs/superpowers/plans/2026-12-02-phase-4-quantity-money.md`. Book: ch 11 §11.7, Table 11.5 (an image,
`graphics/11tab05.jpg`); ch 10 Table 10.5 for quantity division.

## Global Constraints

Everything in the earlier plans' Global Constraints still applies. In addition:

- Changes stay in `dev.archetypes.money` (which already depends on `dev.archetypes.quantity`) and the terminal
  story. No new package dependencies.
- **Git:** branch `phase-7b-unit-cost`, made from `main` at `f339f7b`. Never commit unless the user asks in that
  moment.

## Decisions this plan makes (Claude's calls)

1. **A cost per unit is its own record, not a `Quantity`.** The book's result is a Quantity whose metric is
   "currency per unit". Here `Money` isn't a `Quantity` (Phase 4), and a currency isn't a `Unit`, so the honest
   shape is `CostPerUnit(Money cost, Unit unit)`: the price of one `unit`.
2. **"Non-monetary" is enforced by the types.** `Money.divide(Quantity)` only accepts a `Quantity`, which can't
   hold money, so money ÷ money stays impossible (Table 11.5).
3. **Exactness as elsewhere:** the division keeps 34 significant digits (`DECIMAL128`); zero quantity →
   `ArithmeticException`.
4. **`costOf(Quantity)` requires the same unit**, IAE citing Table 11.5 otherwise. Converting units first is the
   caller's job, with `UnitConverter`, as for adding quantities.
5. **`round(RoundingPolicy)`** rounds the cost, as `Money.round` does. Equality follows `Money`'s (by value, not
   scale) and the unit's.
6. **Name:** `costOf`, not `multiply`. The book says multiplying money by a quantity isn't meaningful; multiplying
   a *rate* by a quantity is, and a distinct name keeps the two apart.

## Review Focus

1. **Zero quantity** → `ArithmeticException`, never a silent result. Pinned in Task 1.
2. **Wrong unit** in `costOf` (kg rate, metres quantity) → IAE naming both units. Pinned in Task 1.
3. **Scale:** £2.50 per kg equals £2.500 per kg. Pinned in Task 1.
4. **Round trip:** for any money m and non-zero quantity q, `m.divide(q).costOf(q)` equals m to within
   `DECIMAL128` (property). Pinned in Task 1.
5. **No behaviour change in the story:** `StoryTest` passes unchanged after Task 2.

### Task 1: CostPerUnit and Money.divide(Quantity)

**Files:** create `money/CostPerUnit.java`; modify `money/Money.java`; test `money/CostPerUnitTest.java`,
`money/CostPerUnitProperties.java`.

- [ ] Write failing tests: £10 ÷ 4 kg = £2.50 per kg; costOf(3 kg) = £7.50; ÷ 0 kg → `ArithmeticException`;
      costOf(3 m) on a per-kg cost → IAE naming both units; null fields → NPE naming them; £2.50/kg equals
      £2.500/kg; round(2 places) of £10 ÷ 3 kg is £3.33 per kg; dividing by a derived unit (m²) keeps the unit.
- [ ] Property: `m.divide(q).costOf(q)` equals m after rounding both to 20 decimal places.
- [ ] Implement; update `Money`'s Javadoc (it no longer says "left for later").
- [ ] `./gradlew :archetypes:test`: green.

### Task 2: The story's hourly rate

**Files:** modify `example-terminal/.../Story.java`.

- [ ] Make the rate `new CostPerUnit(£18.37, MAN_HOUR)` and the pay `rate.costOf(7.5 man-hours)`; the printed
      line is unchanged.
- [ ] `./gradlew build`: green, `StoryTest` unchanged.

### Task 3: Close out

- [ ] Independent review against the Review Focus; tick 7b on `ROADMAP.md`; ask before committing.
