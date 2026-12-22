# Phase 7k: Packages Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Products sold together as one unit (§7.13–7.19, §7.23; Figures 7.13, 7.18, 7.22; Table 7.10), e.g. a
set menu of one starter, one main and one dessert, or a PC built from options. A package type names product sets
and propositions of inclusion that say which combinations of their products a package instance may contain, and
a pricing strategy that says whether the package has its own prices or sums its contents' prices.

**Why next:** #8 in the agreed order of extras, the biggest Product extra; 7g's relationships were built for it.

**Architecture:** In `dev.archetypes.product`: a record `ProductSet(name, productReferences)`; a sealed interface
`PropositionOfInclusion` with records `IsSubsetOf`, `IsSelectionOf` and `ConditionalPropositionOfInclusion`; an
enum `PricingStrategy` (ASSIGNED, AGGREGATED); records `PackageType(type, propositions, pricingStrategy)` and
`PackageInstance(type, instance, contents)`, each wrapping the plain record as 7h does.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` §5. Phase 5b (product types, prices), 7g
(relationships) and 7h (composition over subclassing) plans. Book: ch 7 §7.13–7.19, §7.23; Figures 7.13, 7.18 and
7.22 and Table 7.10 are images (`graphics/07fig13.gif`, `07fig18.gif`, `07fig22.gif`, `07tab10.jpg`).

## Global Constraints

- Earlier plans' constraints apply; JaCoCo floors hold (library 99%/99%). No new package dependencies.
- **Git:** branch `phase-7k-packages` from `main` once 7h–7q land. Never commit unless the user asks.

## Decisions this plan makes (Claude's calls)

1. **Composition, not subclassing** (as 7h Decision 1). `PackageType(ProductType type, List<PropositionOfInclusion>
   propositions, PricingStrategy pricingStrategy)` and `PackageInstance(PackageType type, ProductInstance instance,
   List<ProductInstance> contents)`. The wrapped type goes in the catalog like any other; the instance's type must
   be the package's type (same `ProductIdentifier`), else IAE §7.14. `PackageType` equals by its type's id.
2. **Components are derived, by identifier.** A `ProductSet` is a name and one or more `ProductIdentifier`s, as the
   book defines it. A package type's product sets are those its propositions use (conditions and bodies
   included), and its components are their union, so the two can't disagree. Two different sets with one name →
   IAE §7.17; a package type that is its own component → IAE §7.14; no propositions → IAE §7.17 (1..*).
3. **Propositions are tests that count the contents**, and each is a record behind a sealed interface with
   `isSatisfiedBy(List<ProductIdentifier>)` (the book's `isSubsetOf()`, with the target passed in, since nothing
   is mutable):
   - `IsSubsetOf(name, productSet, minimum, maximum)`: between min and max contents are of types in the set, no
     two of the same type; `0 <= min <= max <= |S|` else IAE §7.18.
   - `IsSelectionOf(name, productSet, minimum, maximum)`: the same count, duplicates allowed; `0 <= min <= max`.
     The book names it as the concise idiom for duplicates (§7.18).
   - `ConditionalPropositionOfInclusion(name, condition, body)`: if the condition holds, every body proposition
     must; otherwise it holds. Body 1..*; any proposition may nest.
   Counting is what the conditional examples need (a body of `isSubsetOf(T, S3, 0, 0)` must forbid S3, and the
   book's legal configurations exclude a second ip2), so the book's other idiom, several `isSubsetOf` on one set
   to allow duplicates, doesn't work here; `IsSelectionOf` does that job. No Rule archetype: Figure 7.18's
   condition is itself a proposition of inclusion.
4. **A valid package** (`validatePackage(contents)`, Figure 7.13) has only contents some applicable proposition
   admits (see Rulings) and satisfies every proposition. The empty package is legal when the propositions allow it, as the book's worked
   example says, though Figure 7.13 draws contents as 1..*. `PackageInstance` rejects invalid contents with
   IAE §7.18 naming the broken propositions.
5. **ProductRelationships are checked, on request.** `validatePackage(contents, ProductRelationships)` also fails
   when two contents are recorded as incompatible (§7.15, §7.20). The registry is mutable and outside the type,
   so, as §5.1 says of rules that look at other objects, the caller who holds it asks; the plain check and the
   `PackageInstance` constructor don't. Specification-time checks (could any legal configuration hold an
   incompatible pair?) are combinatorial (§7.15) and left out.
6. **Pricing (§7.23, Table 7.10):** `PackageType.priceFor(contents, context, at)` gives an `Optional<Money>`.
   ASSIGNED: the cheapest of the package type's own prices valid in the context, whatever the contents.
   AGGREGATED: the sum of each content's cheapest price valid in the context (the caller puts the "bought in this
   package" facts the components' preconditions test into it); empty if any content has none; a content priced in
   another currency → IAE §7.23. `ProductType` needs a price, so an aggregated package type still has one (a
   catalog "from" price), which `priceFor` ignores; since the sum isn't one of the type's prices, a host sells at
   it with an `ArbitraryPrice`. `PackageInstance.price(context, at)` delegates. Reductions are §7.22.1's.
7. **Not in this phase:** packages inside packages; the package configuration process (§7.16, a UI concern);
   ProductSet's `count(reference)` (0 or 1 in a set: `contains` covers it); price adjustments per option (Table
   7.7, which the book ignores); a package-aware catalog; storing packages in the Spring app.

## Rulings during the build

1. **Propositions admit, as well as count.** Counting alone lets the §7.19 PC take a CD-RW with a combo drive: CDRW
   appears only in the DVD branch, so nothing forbids it. The book defines a proposition of inclusion as what
   determines the types a package may include, so each proposition also `admitted(contents)` types: an
   `IsSubsetOf`/`IsSelectionOf` its set's (none if its maximum is zero), a conditional its body's only while its
   condition holds, never its condition's own. `PackageType.unadmitted(contents)` lists the rest, and replaces a
   plain "only component types" check. The book's three worked examples give exactly its listed results.
2. **Diagnostics are public:** `unmetPropositions(contents)`, `unadmitted(contents)` and
   `incompatibleContents(contents, relationships)`, which a configuration UI (§7.16) needs and the
   `PackageInstance` IAE message uses.
3. **One unconditional proposition per product set** (review fix). The book's preferred duplicates idiom, several
   top-level `isSubsetOf` on one set, would silently mean "all at once" under counting, so a package type with two
   non-conditional propositions on one set is IAE §7.18 pointing to `IsSelectionOf`. A set may still appear again
   inside conditionals.
4. **AGGREGATED packages aren't sold at their own prices** (review fix): a `PackageInstance` whose type is
   AGGREGATED and whose instance has a `Price` sale price is IAE §7.23; it must carry an `ArbitraryPrice` (the sum).
   Note that 7l's price-range catalog search reads a type's own prices, so it matches an aggregated package on its
   "from" price, not on any sum of contents.
5. **Smaller review fixes:** the two §7.18 worked examples also run through `PackageType.validatePackage`, so
   admission is exercised; Javadoc notes that a conditional admitting its own condition's types is ungrounded, and
   that AGGREGATED takes each content's cheapest valid price; one serial-numbered product can't be in a package's
   contents twice (IAE §7.14); `priceFor` null-checks contents under ASSIGNED too.

## Review Focus

1. `IsSubsetOf` bounds (`min <= max <= |S|`, no negatives) and its no-duplicates rule; `IsSelectionOf` allows them.
2. Conditionals: a false condition holds vacuously; a body of (0, 0) forbids. The book's two worked examples give
   exactly the configurations it lists.
3. Contents no applicable proposition admits, or an incompatible pair when relationships are given, fail validation.
4. ASSIGNED ignores contents; AGGREGATED sums cheapest valid prices, empty when one has none, IAE on currency.

### Task 1: ProductSet and the propositions of inclusion
- [x] Failing tests (`product/PropositionOfInclusionTest.java`) for Decision 3, then implement.

### Task 2: PricingStrategy, PackageType and its validation
- [x] Failing tests (`product/PackageTypeTest.java`) for Decisions 2, 4 and 5, incl. the book's set menu and PC
      examples, then implement.

### Task 3: PackageInstance and package pricing
- [x] Failing tests (`product/PackageInstanceTest.java`) for Decisions 1 and 6, then implement.
      `./gradlew build` green, coverage floors met.

### Task 4: Close out
- [ ] Independent review; tick 7k on `ROADMAP.md`; ask before committing.
