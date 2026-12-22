# Phase 7l: Catalog Search Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The last two finders of the ProductCatalog (§7.11, Table 7.6, Figure 7.12): find the product types that
match a set of wanted features, and those that match the features and have a price in a given range. §7.11 calls
these the finders that decide the catalog's business value; §7.22.2 uses them as the "find possible ProductTypes
based on requirements" step of rules-based pricing.

**Why next:** #9 in the agreed order of extras, the last Product extra.

**Architecture:** In `dev.archetypes.product`: a record `PriceRange(minimum, maximum)` that checks the range's ends,
two predicates on `ProductType` that say whether a type offers the wanted features (`offers`) and whether it has a
price in a range (`hasPriceIn`), and two finders on the `ProductCatalog` interface that
filter the catalog's types with them. Both implementations — `InMemoryProductCatalog` and the Spring app's
`JpaProductCatalog` — implement the finders by filtering their types in insertion order, so the matching rules
live in one place.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` §5. Phase 5b plan for product types and the
catalog. Book: ch 7 §7.11 (Figure 7.12 `graphics/07fig12.gif`, Table 7.6 `graphics/07tab06.jpg`), §7.22.2
(Figure 7.21).

## Global Constraints

- Earlier plans' constraints apply; JaCoCo floors hold (library 99%/99%, Spring 99%/98%).
- **Git:** branch `phase-7l-catalog-search`, from `main` once 7k lands. Never commit unless the user asks.

## What the book says, and where it stops

Figure 7.12 gives two operations: `findProductTypeByProductFeatureType(features : ProductFeatureType[])` and
`findProductTypeByProductFeatureTypeAndPrice(features, minimum : Money, maximum : Money)`, both returning product
types; Table 7.6 says only that they return the types that "match" the features and, for the second, are "in the
given price range". §7.11 adds that the simplest case is the one modelled, that smarter searches (prioritised or
fuzzy requirements) are possible, and that results are usually ordered by how well they match. The book does not
say what "match" means, how a range meets a type with several prices, or whether price validity and preconditions
count. Decisions 2–6 fill those gaps and are **beyond the book**.

## Decisions this plan makes (Claude's calls)

1. **Names and signatures follow Figure 7.12**: `findProductTypeByProductFeatureType(Collection<ProductFeatureType>)`
   and `findProductTypeByProductFeatureTypeAndPrice(Collection<ProductFeatureType>, Money minimum, Money maximum,
   Instant at)`. The `at` parameter is **beyond the book** (Decision 5).
2. **A feature matches by name and value (beyond the book).** A wanted `ProductFeatureType` lists the values the
   customer would accept; a type matches it when one of its features, mandatory or optional, has the same name and
   at least one of those values among its possible values. A type matches the search when it matches every wanted
   feature. Descriptions are ignored. No wanted features means every type matches, so the price finder can search
   by price alone.
3. **A type is in a price range if any one of its prices is (beyond the book)**: minimum ≤ amount ≤ maximum, both
   ends inclusive. The book's "best match with the highest price first" is a business policy and isn't applied.
4. **Currencies (beyond the book).** Minimum and maximum must be in the same currency, and minimum ≤ maximum, or
   IAE citing §7.11, raised by `PriceRange` before any type is looked at, so an empty catalog still rejects a bad
   range. `PriceRange` is a helper of this library's; the finder keeps the book's two Money arguments. A type priced in another currency (a type has one, §7.22) is not in the range — no error, no
   conversion: the catalog doesn't know exchange rates.
5. **Validity counts, preconditions don't (beyond the book).** Only prices whose validity period contains `at`
   are considered: an expired or future price isn't on offer. Preconditions are not evaluated: in §7.22.2 the
   catalog search comes before "find Prices for customer", and the finder has no RuleContext. So a type can be
   returned whose only in-range price the customer may turn out not to qualify for; the caller follows up with
   `ProductType.pricesFor(context, at)`.
6. **Order is insertion order**, as the other finders: every result matches fully, so there's no fidelity to rank
   by. Prioritised, optional-vs-mandatory or fuzzy requirements and match ranking are **not in this phase**.
7. **The JPA catalog filters in Java**, loading types in `seq` order and applying the same `ProductType` predicates:
   the features and prices are stored as embeddables, and one rule for both catalogs matters more than pushing the
   search into SQL at this size. Noted as a known gap in its Javadoc.

## Review Focus

1. A wanted feature with a value the type lacks, or a name it lacks, excludes the type; one shared value is enough.
2. Optional features match as well as mandatory ones.
3. Range ends are inclusive; mismatched or inverted ends → IAE; a type in another currency is silently left out.
4. A price outside its validity at `at` doesn't count; preconditions are never evaluated (a price with
   preconditions on facts not supplied doesn't throw).
5. Both catalogs return the same results in the same order.

### Task 1: ProductType predicates
- [x] Failing tests (`product/ProductTypeTest.java`) for `offers(features)`, `PriceRange` and `hasPriceIn(range, at)`
      (Decisions 2–5), then implement.

### Task 2: ProductCatalog finders
- [x] Failing tests (`product/ProductCatalogTest.java`), then add both finders to the interface and
      `InMemoryProductCatalog` (Decisions 1, 6).

### Task 3: JpaProductCatalog
- [x] Failing tests (`JpaProductCatalogTest.java`), then implement (Decision 7). `./gradlew build` green, coverage
      floors met.

### Task 4: Close out
- [ ] Independent review; tick 7l on `ROADMAP.md`; ask before committing.
