# Phase 7c: Batch Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The optional Batch archetype (§7.9, Figure 7.8, Table 7.4): a set of product instances of one product
type tracked together, usually for quality control or recalls, with its produced, sell-by, use-by and
best-before dates, an optional serial-number range, comments and the signatures of those who checked it. A
product instance may say which batch it came from.

**Why next:** first in the roadmap's agreed order of Product extras, and it is the book's own (optional) model.

**Architecture:** Two new records in `dev.archetypes.product`: `BatchIdentifier` and `Batch`. `ProductInstance`
gains a nullable `batch` component, with a constructor of the old shape so existing callers don't change.

**Tech Stack:** Java 25, Gradle (existing build), JUnit Jupiter, AssertJ, jqwik.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` (§5.1–5.3). Phase 5b plan:
`docs/superpowers/plans/2026-12-02-phase-5b-product.md`. Book: ch 7 §7.9; Figure 7.8 and Table 7.4 are images
(`graphics/07fig08.gif`, `graphics/07tab04.jpg`).

## Global Constraints

Everything in the earlier plans' Global Constraints still applies. In addition:

- Changes stay in `dev.archetypes.product`, which already depends on `dev.archetypes.party` (for signatures).
- **Git:** branch `phase-7c-batch`, made from `main` at `eb4bdce`. Never commit unless the user asks in that moment.

## Decisions this plan makes (Claude's calls)

1. **`BatchIdentifier`** is a `UniqueIdentifier` with the same character rule as `SerialNumber` and
   `ProductIdentifier`, so batch numbers print on labels the same way.
2. **Field types:** `batchOf` is a `ProductIdentifier` (as the diagram says); the four dates are `Instant`
   (the library's TimeDate everywhere); the serial range uses `SerialNumber`, not strings; `checkedBy` is a
   list of `PartySignature` (0..*), copied and never null.
3. **`numberInBatch` is at least 1**: an instance belongs to a batch (1..* on the diagram), so an empty batch
   tracks nothing.
4. **The serial range is both or neither.** Table 7.4 defines it as first and last, so half a range means
   nothing. The book assumes serials are consecutive; nothing else about them is checked.
5. **No ordering is enforced between the dates.** The book doesn't relate them, and real products are sold
   past best-before. Queries answer the questions it does raise: `isSellableAt(Instant)` and
   `isUsableAt(Instant)`, true when the date is absent (inclusive of the date itself).
6. **A batch has identity:** it equals another with the same identifier, as a serial-numbered instance does.
7. **`ProductInstance.batch`** is nullable. When present, `batch.batchOf()` must equal the instance's type id,
   else IAE citing §7.9. `soldAt` keeps the batch. An instance without a serial number counts its batch in its
   value equality.
8. **Not in this phase:** a batch registry or recall workflow (the book has none), the Spring app storing
   batches (it doesn't store instances at all yet), and summing `numberInBatch` across batches (one line for
   the caller).

## Review Focus

1. **Half a serial range** → IAE. Pinned in Task 1.
2. **`numberInBatch` of 0 or less** → IAE. Pinned in Task 1.
3. **Sell-by and use-by boundaries:** sellable on the sell-by instant itself, not after; absent dates mean always.
   Pinned in Task 1.
4. **An instance whose batch is of another product type** → IAE §7.9. Pinned in Task 2.
5. **Existing callers** of `ProductInstance`'s four-argument constructor compile and behave unchanged.

### Task 1: BatchIdentifier and Batch

**Files:** create `product/BatchIdentifier.java`, `product/Batch.java`; test `product/BatchTest.java`, add
`BatchIdentifier` cases to `product/IdentifierTest.java`.

- [ ] Write failing tests for every rule in Decisions 1–6, plus null-field NPEs naming the field and a copied
      `checkedBy` list.
- [ ] Implement; `./gradlew :archetypes:test` green.

### Task 2: A product instance's batch

**Files:** modify `product/ProductInstance.java`; test `product/ProductInstanceTest.java`.

- [ ] Write failing tests: an instance from a batch of its type; a batch of another type → IAE §7.9; `soldAt`
      keeps the batch; two unnumbered instances from different batches aren't equal; the four-argument
      constructor gives no batch.
- [ ] Implement; `./gradlew build` green.

### Task 3: Close out

- [ ] Independent review against the Review Focus; tick 7c on `ROADMAP.md`; ask before committing.
