# Phase 7m: Outstanding Purchase Orders and RestockPolicy Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The two things §8.5 gives a ProductInventoryEntry beyond the core (Figure 8.5): links to the purchase
orders bringing more of its product type, from which the quantity on order and the quantity expected by a date are
derived; and a RestockPolicy, rules plus a context of levels, that says when the stock needs reordering.

**Why next:** #10 in the agreed order of extras, first of batch 2.

**Architecture:** In `dev.archetypes.inventory`: a record `RestockPolicy(restockRules, restockContext)`;
`InventoryEntry` gains a nullable `restockPolicy`; `Inventory` gains `addPurchaseOrder`, `purchaseOrders`,
`outstandingPurchaseOrders`, `quantityOnOrder`, `quantityExpectedBy` and `needsRestock`, implemented in
`InMemoryInventory`. The queries that need an order's current state take the `OrderManager` that keeps it.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` §5.1 (refer across archetypes by identifier).
Phase 5c plan for inventory and orders. Book: ch 8 §8.5 (Figure 8.5 is `graphics/08fig05.gif`); ch 9 §9.5 and
§9.19 for order lines and receipts; ch 12 for rules.

## Global Constraints

- Earlier plans' constraints apply; JaCoCo floors hold.
- **Git:** branch `phase-7m-restock-policy`, from `main`. Never commit unless the user asks.

## Decisions this plan makes (Claude's calls)

1. **`inventory` may now depend on `order`; `order` still must not depend on `inventory`.** Phase 5c kept the two
   apart because the core needed no link. §8.5 links an entry to its outstanding purchase orders and derives
   quantities from their lines, so inventory needs `Order`, `OrderIdentifier` and `OrderManager`. The direction is
   one way, so there's no cycle, and the 5c rule that the caller links a reservation to an order is unchanged.
   *Confirmed 2026-12-22 as Claude's call (hands-off project); it amends a 5c constraint.*
2. **An entry holds order identifiers, not orders** (§5.1): an order changes with every receipt, so a stored copy
   would go stale. `addPurchaseOrder(Order)` links the order's identifier to every entry whose type one of its lines
   orders; the queries resolve the identifiers through an `OrderManager` passed to them. The book's
   `getPurchaseOrder(id)` is left out: the caller has the manager.
3. **What `addPurchaseOrder` checks:** a sales order is IAE (§8.5); an order with no line for a product type the
   inventory has an entry for is `NoSuchElementException`, as elsewhere in inventory (no entry is created, unlike
   Table 8.2's add instance). Adding an order again is harmless; adding it again after an amendment links any new
   product types. Removing an entry drops its links.
4. **Outstanding means OPEN with a line for the type not fully delivered** (§8.5), using `Order.numberOutstanding`
   (ordered less accepted). A draft isn't on order yet; a closed or cancelled order brings nothing more. A linked
   order the manager no longer keeps (a discarded draft) is skipped.
5. **Quantities:** `quantityOnOrder` sums `numberOutstanding` over the type's lines on outstanding orders;
   `quantityExpectedBy(date)` sums only lines whose `expectedDeliveryDate` is on or before `date`. A line with no
   expected date isn't expected by any date.
6. **`RestockPolicy(restockRules, restockContext)`**, both required, as Figure 8.5's multiplicities say. The rules
   are a `RuleSet`; the context holds the business's levels (e.g. a reorder level and an optimal level).
7. **The book's `restock(context): Boolean` becomes `needsRestock(product, context, orders)`**: it only answers
   whether to reorder. The rules are evaluated against the policy's context, the caller's (nullable; e.g. a demand
   forecast) and three facts the inventory supplies: `numberAvailable`, `numberReserved` and `quantityOnOrder`
   (constants on `RestockPolicy`), so a rule can weigh outstanding orders as §8.5 asks. A restock context holding
   one of those names is IAE (§8.5); a clash with the caller's context is the rule package's IAE. No policy means
   never restock (`false`); no entry is `NoSuchElementException`.
8. **`InventoryEntry` keeps its 1- and 3-argument constructors** so existing callers compile; the new canonical
   constructor adds `restockPolicy` last.
9. **Not in this phase:** placing the reorder (the caller raises a purchase order), how much to reorder, and
   inventory in the Spring app (7v).

## Review Focus

1. No cycle: `order` imports nothing from `inventory`.
2. Draft, closed and cancelled orders, and fully accepted lines, add nothing on order; rejected items stay on order.
3. Lines for other product types on the same order aren't counted.
4. A restock context can't shadow the facts the inventory supplies.

### Task 1: RestockPolicy and the entry's policy
- [x] Failing tests (`inventory/RestockPolicyTest.java`) for Decisions 6 and 8, then implement.

### Task 2: Purchase orders on an entry
- [x] Failing tests (`inventory/PurchaseOrdersTest.java`) for Decisions 2–5, then implement in `Inventory` and
      `InMemoryInventory`.

### Task 3: needsRestock
- [x] Failing tests (`inventory/PurchaseOrdersTest.java`, the needsRestock group) for Decision 7, then implement.
      `./gradlew build` green, coverage floors met.

### Task 4: Close out
- [ ] Independent review; tick 7m on `ROADMAP.md`; ask before committing.
