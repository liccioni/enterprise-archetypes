# Phase 7p: ExchangeRateType Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Exchange rate types (§11.8.1, Figure 11.6): a category of exchange rate, with its own validity and a set of
applicability rules (ch 12), that says when a rate may be offered, e.g. a better rate for banks than for
individuals. A rate may name a type; the currency converter keeps the types (§11.8.2) and finds the rates that apply
to a given party's situation. Callers that never use types see no change.

**Why next:** #13 in the agreed order of extras (ROADMAP Phase 7, batch 2).

**Architecture:** In `dev.archetypes.money`: a new `ExchangeRateType` record; `ExchangeRate` gains an optional
`rateType` (the type's identifier); `CurrencyConverter` and `InMemoryCurrencyConverter` gain type management and a
typed lookup. No Spring change: `example-spring` doesn't use `CurrencyConverter` (grepped 2026-12-22).

**Tech Stack:** Java 25, Gradle, JUnit Jupiter, AssertJ, jqwik; JaCoCo floors (`build.gradle.kts`) apply.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` §5. Phase 4 plan:
`docs/superpowers/plans/2026-12-02-phase-4-quantity-money.md` (Decision 14 deferred types). Book: ch 11 §11.8.1–11.8.2;
Figure 11.6 is an image (`graphics/11fig06.gif`): ExchangeRateType has `identifier`, optional `description`,
`validFrom`, `validTo`, `isApplicable(RuleContext)` and 0..* `applicabilityRules` RuleSets; a rate has 0..1 type; the
converter has `addExchangeRateType` and `getExchangeRateTypes`.

## Global Constraints

- Earlier plans' constraints apply. **One is lifted:** Phase 4 said `money` may not depend on `rule`. It now may:
  `rule` depends only on `common` and `party`, and neither of those depends on `money`, so there is no cycle. `money`
  still may not depend on `party` directly.
- **Git:** branch `phase-7p-exchange-rate-type` from `main` at `2382bb9`. Never commit unless the user asks in that
  moment.

## Decisions this plan makes (Claude's calls)

1. **`ExchangeRateType(identifier, description, validity, applicabilityRules)`.** `description` is nullable but not
   blank; the book's `validFrom`/`validTo` become one `ValidityPeriod` (as for ExchangeRate); `applicabilityRules`
   is a list of `RuleSet`s, null meaning empty. Plain record equality, like `DiscountType`.
2. **`isApplicable(context)`** is true when every rule set holds; with no rule sets the type applies to everyone (the
   book's "single type in operation" case). A rule naming a fact the context lacks throws
   `NoSuchElementException`, as `DiscountType` does: a missing fact is an error, not a refusal. Validity is checked
   separately (`isValidAt(Instant)`), since the book's `isApplicable` takes only a context.
3. **A rate refers to its type by identifier** (spec §5.1): `ExchangeRate` gains a nullable `String rateType`, and a
   four-argument constructor keeps every existing caller compiling and meaning an untyped rate.
4. **The converter keeps the types.** Identifiers are unique (IAE). A rate naming a type the converter doesn't keep
   is refused (IAE), so the typed lookup can always find a rate's rules.
5. **No overlap per pair and type.** Rates for the same pair and the same type (untyped counting as one type) may
   not overlap; a bank rate and an individual rate may. Untyped-only use behaves exactly as before.
6. **The existing three-argument queries mean untyped rates.** `exchangeRateAt(from, to, at)` and
   `exchangeRates(from, to, window)` see only untyped rates, so they still return at most one rate per instant and
   don't change meaning when typed rates are added. Overloads taking a type identifier query one type's rates.
7. **`applicableExchangeRates(from, to, at, context)`** returns every rate valid at `at` whose type is valid at `at`
   and applicable to `context`, typed ones first in the order their types were added, then the untyped rate (it
   applies to everyone). Picking one, e.g. the best for the customer, is the caller's business call.
8. **A type's validity doesn't bound its rates' validity on add.** A typed rate is only offered while both are
   valid (Decision 7); refusing rates that outlive their type would block updating a type's dates later.

## Rulings during the build

1. **Review fix (2026-12-22):** `applicableExchangeRates` first ran a type's rules only when that type had a rate for
   the pair, so a missing fact threw for one pair and returned empty for another. Now the rules of every type valid
   at `at` are evaluated before rates are looked up, so a missing fact always throws (pinned in
   `CurrencyConverterTest.applicableMissingFact`, USD→EUR with no typed rate). Unknown type identifiers in the typed
   `exchangeRateAt`/`exchangeRates` overloads return empty, now documented.

## Review Focus

1. Callers that never use types: `CurrencyConverterTest`'s existing tests pass unchanged. Pinned in Task 2.
2. Overlapping rates of different types for one pair → accepted; same type → IAE. Pinned in Task 2.
3. A type with no rule sets applies to any context; a missing fact → `NoSuchElementException`. Pinned in Task 1.
4. A rate whose type has expired, or whose rules don't hold, is not applicable. Pinned in Task 2.
5. Dependency direction: `rule` imports nothing from `money`.

### Task 1: ExchangeRateType and the rate's type
- [x] Failing tests (`money/ExchangeRateTypeTest.java`) for Decisions 1–3, then implement. Library tests green.

### Task 2: Types in the currency converter
- [x] Failing tests (`money/CurrencyConverterTest.java`) for Decisions 4–8, then implement. Existing tests unchanged.

### Task 3: Close out
- [x] `./gradlew build -q` green, coverage floors met. Review, ROADMAP tick and commit are left to the user's session.
