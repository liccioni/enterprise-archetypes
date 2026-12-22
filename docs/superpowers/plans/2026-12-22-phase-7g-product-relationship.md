# Phase 7g: ProductRelationship Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fixed relationships between product types that aren't packaging (§7.20, Figure 7.19, Table 7.8):
upgradable to, substituted by, replaced by, complemented by, compatible with and incompatible with. A registry
answers the questions §7.21 raises: what can this be up-sold to (UpgradableTo), cross-sold with (ComplementedBy),
swapped for (SubstitutedBy), is it obsolete (ReplacedBy), and do two products go together.

**Why next:** #4 in the agreed order of extras, first of the Product extras.

**Architecture:** In `dev.archetypes.product`: an enum `ProductRelationshipKind` for the six subclasses, a record
`ProductRelationship(kind, client, suppliers)`, and an in-memory `ProductRelationships` registry.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md`. Phase 5b plan for product types and the
catalog. Book: ch 7 §7.20–7.21; Figure 7.19 and Table 7.8 are images (`graphics/07fig19.gif`,
`graphics/07tab08.jpg`, `graphics/07tab08a.jpg`).

## Global Constraints

- Earlier plans' constraints apply; JaCoCo floors hold.
- **Git:** branch `phase-7g-product-relationship`, from `main` once 7f lands. Never commit unless the user asks.

## Decisions this plan makes (Claude's calls)

1. **The six subclasses become an enum**, `ProductRelationshipKind`: they add no attributes or behaviour, only
   meaning, the same call Phase 5c made for PurchaseOrder/SalesOrder.
2. **Product types are referred to by `ProductIdentifier`**, not by `ProductType` value, as `Batch.batchOf` does:
   a product type is re-priced and re-versioned, and a relationship holds across versions. One client, one or
   more suppliers (the diagram's 1 and 1..*), as a set; the client can't be one of its own suppliers.
3. **Relationships are directed** (client → suppliers), as the diagram is: a widget upgradable to a deluxe widget
   says nothing about the reverse. Compatibility is the exception the registry handles: `areCompatible(a, b)` and
   `areIncompatible(a, b)` look both ways, since the book gives no direction for them.
4. **A pair can't be both compatible and incompatible.** Adding a relationship that contradicts one already kept,
   in either direction, is IAE citing §7.20.
5. **Registry queries** (`ProductRelationships`): `add`, `remove`, `relationshipsOf(client)`,
   `suppliersOf(client, kind)`, `upgradesFor` (up-selling), `complementsFor` (cross-selling), `substitutesFor`,
   `isReplaced(client)` and `replacementsFor(client)`. Several relationships of one kind for one client merge in
   the queries.
6. **Not in this phase:** checking package specifications against relationships (needs the packages extra, #8),
   and storing relationships in the Spring app.

## Review Focus

1. A client among its own suppliers, or no suppliers → IAE.
2. Compatible and incompatible on the same pair, either direction → IAE.
3. Directed kinds aren't reversed; compatibility is checked both ways.
4. Up-sell and cross-sell queries return UpgradableTo and ComplementedBy suppliers only, never mixed (§7.21).

### Task 1: ProductRelationshipKind and ProductRelationship
- [x] Failing tests (`product/ProductRelationshipTest.java`), then implement.

### Task 2: ProductRelationships
- [x] Failing tests (`product/ProductRelationshipsTest.java`) for Decisions 3–5, then implement.
      `./gradlew build` green, coverage floors met.

### Task 3: Close out
- [x] Independent review; tick 7g on `ROADMAP.md`; ask before committing.
