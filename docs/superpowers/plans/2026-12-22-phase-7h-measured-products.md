# Phase 7h: Measured Products Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Products sold as a measure rather than as units (§7.24, Figure 7.23), e.g. flooring by the square metre,
fuel by the litre, produce by the kilogram: a measured product type names the metrics it may be measured in and
the one it prefers, and a measured product instance is a quantity of it. Its price follows from 7b's cost per unit.

**Why next:** #5 in the agreed order of extras; it is where Quantity (ch 10) and 7b's `CostPerUnit` meet Product.

**Architecture:** In `dev.archetypes.product`: records `MeasuredProductType(type, preferredMetric,
possibleMetrics)` and `MeasuredProductInstance(instance, quantity)`, each wrapping the existing record.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md`. Phase 4 (Quantity) and 7b (cost per unit)
plans. Book: ch 7 §7.24; Figure 7.23 is an image (`graphics/07fig23.gif`).

## Global Constraints

- Earlier plans' constraints apply; JaCoCo floors hold. `dev.archetypes.product` already depends on `money`;
  it gains a dependency on `dev.archetypes.quantity`, which depends on nothing in product.
- **Git:** branch `phase-7h-measured-products` from `main` once 7g lands. Never commit unless the user asks.

## Decisions this plan makes (Claude's calls)

1. **Composition, not subclassing.** The book's MeasuredProductType and MeasuredProductInstance are subclasses;
   `ProductType` and `ProductInstance` are records and can't be extended, and adding measure fields to them would
   change every host's mapping. So each measured record wraps the plain one: `MeasuredProductType(ProductType
   type, Unit preferredMetric, Set<Unit> possibleMetrics)` and `MeasuredProductInstance(ProductInstance instance,
   Quantity quantity)`.
2. **Metrics are `Unit`s** (ch 10's concrete metrics). The preferred metric is one of the possible ones (1..*),
   and is added to them if the caller leaves it out.
3. **An instance's quantity** is more than zero and in one of its type's possible metrics, and the instance is of
   that type (same `ProductIdentifier`), else IAE citing §7.24.
4. **Prices are per preferred metric:** a measured type's catalog price is the cost of one preferred unit, so
   `MeasuredProductType.costPerUnit(Price)` gives a `CostPerUnit` (7b), and `MeasuredProductInstance.cost(Price,
   UnitConverter)` converts the quantity to the preferred metric first when it is measured in another.
5. **Not in this phase:** `getQuantityOnHand` (the stock of a measured product is inventory's concern, and
   Inventory counts units today); order lines for measured quantities (an `OrderLine` holds a whole
   `numberOrdered`); storing measured products in the Spring app.

## Review Focus

1. A preferred metric outside the possible ones is added, not refused; an empty set with a preferred metric works.
2. A quantity in a metric the type doesn't allow, zero or negative → IAE §7.24; an instance of another type → IAE.
3. Cost in the preferred metric is price × amount; in another metric it converts first, and a missing conversion
   fails loudly.

## Rulings during the build

1. **The instance holds its measured type:** `MeasuredProductInstance(MeasuredProductType type, ProductInstance
   instance, Quantity quantity)`, not `(instance, quantity)`. Decisions 3 and 4 need the possible and preferred
   metrics, which a plain `ProductInstance` (holding a plain `ProductType`) can't supply; the instance's type must
   have the measured type's `ProductIdentifier`.
2. **`costPerUnit(Price)` only takes a price the type offers** (IAE §7.24 otherwise), matching how
   `ProductInstance` checks an agreed `Price` (§7.22). `cost(Price, UnitConverter)` inherits that check and needs a
   non-null converter even when the quantity is already in the preferred metric.

### Task 1: MeasuredProductType
- [x] Failing tests (`product/MeasuredProductTypeTest.java`), then implement.

### Task 2: MeasuredProductInstance and its cost
- [x] Failing tests (`product/MeasuredProductInstanceTest.java`), then implement. `./gradlew build` green.

### Task 3: Close out
- [ ] Independent review; tick 7h on `ROADMAP.md`; ask before committing.
