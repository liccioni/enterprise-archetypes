# Phase 5b: Product Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The core of the Product archetype (ch 7) in a new `dev.archetypes.product` package: product types and
instances with their identifiers, product features, rule-based prices (§7.22), arbitrary prices for single
instances, and the product catalog. The terminal story gains a catalog with a volume price.

**Architecture:** A `ProductType` is data the business registers, like a `PartyRoleType`: a record with its identifier,
feature types and one or more possible `Price`s. A price holds Money, a validity period and an optional `RuleSet`
precondition evaluated against a `RuleContext` (Phase 3), so "who may have this price" is business data, not code. A
`ProductInstance` holds its type, its chosen feature values and, once sold, the price it was sold at: an agreed `Price`
or an `ArbitraryPrice`. The `ProductCatalog` is a manager (interface + in-memory) keyed by catalog identifier for
selling and by product identifier for stock.

**Tech Stack:** Java 25, Gradle (existing build), JUnit Jupiter, AssertJ, jqwik.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` (§5.1 modelling, §5.2 core vs extras — note it names
Price's preconditions as core to pricing, §5.3 tests). Book source: chapter 7,
`~/.cache/enterprise-archetypes/book/html/ch07.html`; the core diagrams are `graphics/07fig04.gif`, `07fig05.gif`,
`07fig07.gif`, `07fig09.gif`, `07fig12.gif`, `07fig20.gif`, tables `07tab05.jpg`, `07tab06.jpg`.

**Phase 5 is three plans:** `2026-12-02-phase-5a-crm.md` → **5b Product (this plan)** →
`2026-12-02-phase-5c-order-inventory-payment.md`. 5b depends only on what is on `main` (Rule, Money, Party); it does not
need 5a, so the two can be built in either order.

## Core and extras (spec §5.2)

- **Core:** ProductIdentifier and SerialNumber (§7.8–7.9); ProductType and ProductInstance (§7.6); ProductFeatureType
  and ProductFeatureInstance (§7.10); Price with RuleSet preconditions and ArbitraryPrice (§7.22); ProductCatalog and
  CatalogEntry with the identifier, name and category finders (§7.11–7.12).
- **Extras, later, in this order** (all marked optional or presented as separable by the book): Batch (§7.9);
  ProductRelationship and its six kinds (§7.20); measured products (§7.24); services — ServiceType, ServiceInstance and
  its delivery lifecycle (§7.25–7.26), needed before 5c's service inventory; packages — PackageType, PackageInstance,
  ProductSet, propositions of inclusion, PricingStrategy (§7.14–7.19, §7.23; the biggest, with an unsettled
  semantics question about repeated propositions, see the roadmap); feature- and price-range catalog search;
  the "pleomorph" variants (§7.27) are alternatives to this model and won't be built.
- **Left to 5c:** reservations on instances (§8.9) — 5c keeps reservation state in Inventory, not on the instance.

## Global Constraints

Everything in the Phase 1–2 plan's Global Constraints still applies (immutability, `List.copyOf`/`Set.copyOf`, nullable
optional components documented as such, `Preconditions.requireNonBlank`, NPE naming the field / IAE for malformed
values, `RuleViolationException` with a `§` section for cross-object book rules, `NoSuchElementException` for unknown
references, display names citing sections and never quoting the book, identity equality for things with identity,
a one-line comment where the Java shape departs from the UML). In addition:

- New package `dev.archetypes.product`. It may depend on `common`, `party` (for `PartySignature`), `rule`, `quantity`
  and `money`; it must not depend on `partyrelationship` or `crm`.
- Dates are `java.time.Instant`; validity is `ValidityPeriod`.
- **Git:** branch `phase-5b-product` off `main` (after 5a is merged, if it is). **Never commit** unless the user asks in
  that moment. Each task ends at a checkpoint.

## Decisions this plan makes (Claude's calls on book ambiguities)

1. **Identifiers** follow `PartyIdentifier`: `ProductIdentifier` and `SerialNumber` are records implementing
   `UniqueIdentifier`, letters, digits, hyphens and dots (GTINs and ISBNs fit), with `random()`. No GTIN/ISBN check-digit
   validation (§7.8 lists the schemes as sources; it doesn't require checking them).
2. **A product type is data with identity.** `ProductType` is a record; two versions with the same identifier are equal.
   The name needn't be unique (§7.8). An instance holds its type as a value, as `PartyRole` holds its `PartyRoleType`.
3. **Feature values are strings.** The book's `Object` has no Java meaning that a record can check; a feature type lists
   its possible values as non-blank strings (at least one). Feature type names are unique within a product type,
   across mandatory and optional (removal is by name in the book). The book's figures disagree on whether mandatory
   features are 0..* or 1..*; a type may have none.
4. **An instance's features must fit its type:** one value for every mandatory feature type, at most one for an
   optional one, nothing outside the two, and each value among the feature type's possible values. Refused with IAE
   naming the feature. The book implies this rather than stating it (§7.10).
5. **Prices (§7.22).** `Price(Money amount, ValidityPeriod validity, RuleSet preconditions)`; preconditions nullable,
   meaning anyone may have the price (the diagram makes it 0..1). `isValid(RuleContext context, Instant at)` is true when
   `at` is inside the validity and the preconditions, if any, evaluate true. Overrides travel in the `RuleContext` or the
   `RuleSet`, as Phase 3 built them, so there is no separate overrides parameter. A fact the preconditions need but the
   context lacks is an error (`NoSuchElementException`, Phase 3 Decision 6), not "price not available".
6. **A product type has at least one possible price**, all in one currency (a catalog listing mixed currencies for one
   type is a currency-conversion question the book leaves to ch 11). `pricesFor(context, at)` returns the valid ones,
   cheapest first.
7. **Agreed XOR arbitrary is a sealed type.** `sealed interface SalePrice permits Price, ArbitraryPrice { Money amount(); }`.
   An `ArbitraryPrice(Money amount, String reason, List<PartySignature> approvedBy)` doesn't inherit preconditions or
   validity (they mean nothing for a one-off). An instance's `salePrice` is nullable until the instance is sold; once set,
   an agreed `Price` must be one of its type's possible prices and an arbitrary one must be in their currency.
8. **Catalog entries hold product identifiers**, the catalog holds the types (§5.1, refer by identifier). An entry's
   catalog identifier is unique; `addProductType(type)` makes an entry whose catalog identifier is the product identifier
   (§7.12 says they may coincide). Removing a type's last entry membership removes the entry if it's then empty (Table
   7.6). Finders return results in insertion order; the book's "ordered by match quality" needs fuzzy search, which isn't
   in scope. A type re-added with the same identifier replaces the stored version (types are immutable; this is how a
   price change is recorded).

## Review Focus

1. **A price whose preconditions need a fact the context lacks** → `NoSuchElementException` naming the fact, never a
   silent "not offered". Pinned in Task 2.
2. **Feature values outside the type's possible values, missing mandatory features, unknown features** → IAE naming the
   feature. Pinned in Task 3.
3. **Selling an instance at a price its type doesn't offer, or an arbitrary price in another currency** → IAE. Pinned in Task 3.
4. **Price validity edges** (the instant `validTo` is excluded; an open-ended price) → as `ValidityPeriod` defines.
   Pinned in Task 2.
5. **Catalog removal** (removing one of two types from a shared entry keeps it; removing the last deletes it; removing
   an unknown identifier) → as Table 7.6. Pinned in Task 4.

---

### Task 1: Identifiers and feature types

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/product/{ProductIdentifier,SerialNumber,ProductFeatureType,ProductFeatureInstance}.java`
- Test: `archetypes/src/test/java/dev/archetypes/product/{IdentifierTest,ProductFeatureTest}.java`

**Interfaces:**
- Produces:
  - `record ProductIdentifier(String identifier) implements UniqueIdentifier` with `random()`; `record SerialNumber(String identifier) implements UniqueIdentifier` with `random()` (Decision 1)
  - `record ProductFeatureType(String name, String description, Set<String> possibleValues)` (description nullable; at least one value)
  - `record ProductFeatureInstance(ProductFeatureType type, String value)` with `name()` and `description()` delegating to the type; value must be one of `possibleValues` (§7.10)

- [ ] **Step 1: Write the failing tests**
  - `"§7.8 a product identifier is unique text"`: `"9780201770605"`, `"0-201-77060-1"`, `"WIDGET-1"` accepted; blank or containing spaces → IAE; equality by value
  - `"§7.9 a serial number identifies one instance"`: same rules
  - `"§7.10 a feature type lists its possible values"`: the Karlanda sofa: upholstery colour {sand, black, blue, red}, legs {birch, aluminum}; empty values → IAE; blank value → IAE
  - `"§7.10 a feature's value must be one the type allows"`: black accepted; green → IAE naming `"upholstery colour"`; `name()` is the type's
- [ ] **Step 2:** `./gradlew :archetypes:test` → FAIL.
- [ ] **Step 3:** Implement per Interfaces.
- [ ] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [ ] **Step 5: Checkpoint.**

### Task 2: Prices

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/product/{SalePrice,Price,ArbitraryPrice}.java`
- Test: `archetypes/src/test/java/dev/archetypes/product/PriceTest.java`

**Interfaces:**
- Consumes: `Money`, `ValidityPeriod`, `RuleSet`, `RuleContext`, `PartySignature`
- Produces:
  - `sealed interface SalePrice permits Price, ArbitraryPrice { Money amount(); }`
  - `record Price(Money amount, ValidityPeriod validity, RuleSet preconditions) implements SalePrice` with
    `Price(Money amount)` (always valid, no preconditions) and `boolean isValid(RuleContext context, Instant at)` (Decision 5)
  - `record ArbitraryPrice(Money amount, String reason, List<PartySignature> approvedBy) implements SalePrice` (reason nullable)

- [ ] **Step 1: Write the failing tests** (rules built with the Phase 3 API, e.g. a rule `quantity >= 10`)
  - `"§7.22 a price with no preconditions is available to anyone"`
  - `"§7.22 a price is available only if its preconditions hold"`: volume price £2.25 with `quantityOrdered >= 10`: true for 12, false for 9
  - `"§7.22 a price is available only within its validity"`: a summer price valid `[Jun 1, Sep 1)`: true on Jun 1, false on Sep 1
  - `"§7.22.2 an override lets a price through"`: the CEO-upgrade example: preconditions fail, the same context with a `RuleOverride` for that rule → true
  - `"§7.22 a missing fact is an error"`: context without `quantityOrdered` → `NoSuchElementException` naming it
  - `"§7.22.1 an arbitrary price stands alone"`: shop-soiled sofa at £300 approved by a manager's `PartySignature`; blank reason → IAE
  - Null amount or validity → NPE
- [ ] **Step 2:** `./gradlew :archetypes:test` → FAIL.
- [ ] **Step 3:** Implement per Interfaces.
- [ ] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [ ] **Step 5: Checkpoint.**

### Task 3: Product types and instances

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/product/{ProductType,ProductInstance}.java`
- Test: `archetypes/src/test/java/dev/archetypes/product/{ProductTypeTest,ProductInstanceTest}.java`

**Interfaces:**
- Consumes: Tasks 1–2
- Produces:
  - `record ProductType(ProductIdentifier id, String name, String description, List<ProductFeatureType> mandatoryFeatures, List<ProductFeatureType> optionalFeatures, List<Price> prices)`
    (§7.6; description nullable; identity equality on `id`; Decisions 2–3, 6) with
    `List<Price> pricesFor(RuleContext context, Instant at)` (valid prices, cheapest first) and
    `Optional<ProductFeatureType> featureType(String name)`
  - `record ProductInstance(SerialNumber serialNumber, ProductType type, List<ProductFeatureInstance> features, SalePrice salePrice)`
    (§7.6; serial number and sale price nullable; identity equality on serial number when present, else record
    equality; Decisions 4, 7) with `ProductInstance soldAt(SalePrice price)`

- [ ] **Step 1: Write the failing tests**
  - `"§7.6 a product type has an identifier, a name and at least one price"`: no prices → IAE; prices in two currencies → IAE
  - `"§7.8 a product type is identified by its identifier, not its name"`: two types named "Widget" with different ids are different; two versions of one id are equal
  - `"§7.10 feature names are unique within a type"`: a name in both mandatory and optional → IAE
  - `"§7.22 a type offers the prices whose preconditions hold"`: list £2.50 and volume £2.25 (≥ 10): `pricesFor` with 12 → [£2.25, £2.50]; with 3 → [£2.50]
  - `"§7.10 an instance carries a value for every mandatory feature"`: Karlanda black + aluminum accepted; missing legs → IAE naming "legs"; a feature type the sofa doesn't have → IAE; two values for one feature → IAE
  - `"§7.22 an instance is sold at an agreed or an arbitrary price"`: `soldAt(list price)` accepted; `soldAt(a Price the type doesn't list)` → IAE; `soldAt(ArbitraryPrice in euros)` for a pound-priced type → IAE; `soldAt` returns a new instance, the original unchanged
  - `"§7.9 serial numbers are optional"`: an instance without one is allowed
- [ ] **Step 2:** `./gradlew :archetypes:test` → FAIL.
- [ ] **Step 3:** Implement per Interfaces.
- [ ] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [ ] **Step 5: Checkpoint.**

### Task 4: The product catalog

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/product/{CatalogEntry,ProductCatalog,InMemoryProductCatalog}.java`
- Test: `archetypes/src/test/java/dev/archetypes/product/ProductCatalogTest.java`

**Interfaces:**
- Consumes: Task 3
- Produces:
  - `record CatalogEntry(String catalogIdentifier, String description, Set<String> categories, List<ProductIdentifier> products)` (§7.12; at least one product; description nullable)
  - `interface ProductCatalog` (§7.11, Tables 7.5–7.6):
    `CatalogEntry addProductType(ProductType type)`;
    `CatalogEntry addEntry(String catalogIdentifier, String description, Set<String> categories, ProductType first)`;
    `CatalogEntry addProductType(String catalogIdentifier, ProductType type)` (attach to an existing entry);
    `void removeProductType(ProductIdentifier id)`;
    `List<ProductType> findProductTypeByCatalogIdentifier(String catalogIdentifier)`;
    `Optional<ProductType> findProductTypeByProductIdentifier(ProductIdentifier id)`;
    `List<ProductType> findProductTypeByName(String name)` (ignoring case);
    `List<ProductType> findProductTypeByCategory(String category)`;
    `Optional<CatalogEntry> findEntry(String catalogIdentifier)`
  - `final class InMemoryProductCatalog implements ProductCatalog` (Decision 8)

- [ ] **Step 1: Write the failing tests**
  - `"§7.12 adding a type makes an entry keyed by its product identifier"`
  - `"§7.12 one entry may stand for several types"`: generic aspirin: entry `"ASPIRIN-300"` with two manufacturers' types; `findProductTypeByCatalogIdentifier` returns both
  - `"§7.12 catalog identifiers are unique"`: `addEntry` with an existing identifier → IAE; attaching to an unknown entry → `NoSuchElementException`
  - `"§7.11 removing a type removes an entry it leaves empty"`: remove one aspirin → entry stays with one; remove the other → entry gone; unknown id → `NoSuchElementException`
  - `"§7.11 finders by name and by category"`: name ignores case; category matches any of an entry's categories
  - `"§7.11 re-adding a type records its new version"`: a price change is visible through `findProductTypeByProductIdentifier`; the entry is unchanged
- [ ] **Step 2:** `./gradlew :archetypes:test` → FAIL.
- [ ] **Step 3:** Implement per Interfaces.
- [ ] **Step 4:** `./gradlew :archetypes:test` → PASS.
- [ ] **Step 5: Checkpoint.**

### Task 5: Terminal story and roadmap

**Files:**
- Modify: `example-terminal/src/main/java/dev/archetypes/example/terminal/Story.java`,
  `example-terminal/src/test/java/dev/archetypes/example/terminal/StoryTest.java`, `ROADMAP.md`

- [ ] **Step 1:** Extend `StoryTest` with one line after the last existing one (line 10 if 5a is merged, else 7; the
  number follows on):
  `"N. Acme lists Widget (WIDGET-1): £2.50 each, or £2.25 each for 10 or more"`.
- [ ] **Step 2:** `./gradlew :example-terminal:test` → FAIL.
- [ ] **Step 3:** In `Story`: a GBP `Widget` type with a list price and a volume price whose precondition is the rule
  `quantityOrdered >= 10`; add it to an `InMemoryProductCatalog`; print from `pricesFor` with contexts for 1 and 12.
- [ ] **Step 4:** `./gradlew build` → PASS; `./gradlew :example-terminal:run` prints the new line.
- [ ] **Step 5:** `ROADMAP.md`: tick Product with the plan path; list the extras from *Core and extras* under Phase 5
  in the order given; set *Last updated*.
- [ ] **Step 6: Checkpoint.**
