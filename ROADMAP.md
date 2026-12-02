# Enterprise Archetypes: Roadmap

A Java implementation of the archetype patterns from *Enterprise Patterns and MDA: Building Better
Software with Archetype Patterns and UML* by Jim Arlow and Ila Neustadt (chapters 4–12).

Tick items off as they land, so this file shows where the project stands.

## Status

- **Current phase:** 5 (Customers, products and orders), split into 5a/5b/5c; 5a done and committed on `phase-5a-crm` (2026-12-02); 5b and 5c plans awaiting review
- **Last updated:** 2026-12-02

## Ground rules for agents

- **Design first.** No scaffolding or code until the user approves the written design (Phase 0).
- **Git:** commit only when the user asks. Never push to `main`; use a feature branch and a PR once a remote exists.
- **The book is copyrighted.** Read the chapters to get each model and its rules right, and write tests from
  them, but don't copy long passages into code, comments, docs or chat. Where to find it is in the agent memory
  and the session note; ask the user if you can't find it. Reading it in place triggers a macOS privacy prompt
  on every access, so ask once, read the copy at `~/.cache/enterprise-archetypes/book/html/` (re-copy there once if missing; never into the repo).
- Proposals below marked *(proposed)* are Claude's suggestions that the user has **not** confirmed yet.
  Confirm them during design.

## Decisions so far

Confirmed by the user (2026-10-21):

- **Why:** a personal project to see the book's archetypes working in real code. No deadline, no production users.
- **What:** a reusable library that follows the book's concepts and rules, plus a small runnable example
  (e.g. a shop where Parties order Products priced in Money) that uses several patterns together.
- **Reuse:** generic and framework-free, so the user's own projects (Spring or otherwise) can pull it in as a
  dependency. Persistence stays out of the library.
- **Style:** idiomatic modern Java over a class-for-class copy of the book's UML. The book defines what the
  model means; Java decides how it's written.
- **Java 25.** All nine patterns in the end.
- **Core first:** each pattern starts with a tight core model; the book's optional extras
  (e.g. preferences, capabilities, responsibilities) come later, one at a time.
- **Library owns the types (confirmed 2026-10-22):** concrete records and sealed types that host apps use as
  their domain model; persistence entities stay in the host app and map to and from them at the edge.
- **Distribution:** `mavenLocal` for now; maybe GitHub later.

Claude's calls (user delegated): Gradle with Kotlin DSL, JUnit 5, AssertJ, jqwik for property-based tests.

## Phase 0: Design

- [x] Create repo and initial commit (`4c15d25`)
- [x] Brainstorm purpose: learning/exploration, reusable library + runnable example (see *Decisions so far*)
- [x] Settle tooling and Java version
- [x] Map dependencies between chapters (read 2026-10-21; diagram-only details still to check per chapter)
- [x] Confirm the build order below (confirmed 2026-10-21)
- [x] Settle remaining design points: API style details, how the example app is shaped, how optional
      book variants are handled
- [x] Write the design doc (`docs/superpowers/specs/2026-10-26-archetypes-design.md`) and run the builder check
- [x] User says yes before any code is written (approved 2026-11-10)
- [x] Write the implementation plan for Phases 1–2 (`docs/superpowers/plans/2026-10-28-phase-1-2-build-and-parties.md`)

## Phase 1: Build setup

- [x] Gradle 9.9.0 wrapper with Kotlin DSL (9.1 or later supports Java 25; installed Gradle 8.8 does not)
- [x] Java 25 toolchain, JUnit (6.1.3 BOM), AssertJ 3.27.7, jqwik 1.10.2
- [x] Package layout: one package per archetype under `dev.archetypes`, e.g. `dev.archetypes.party`
- [x] Maven coordinates (`dev.archetypes:archetypes:0.1.0-SNAPSHOT`) and `publishToMavenLocal`
- [x] Build passes with a smoke test

## Phase 2: Shared basics and Parties

- [x] Shared basics: dates (`java.time`), a common identifier base, a country/locale stand-in for addresses
- [x] Party (ch 4)
- [x] PartyRelationship (ch 5), core only
- [x] Terminal story v1: Acme registered, Alice hired (`./gradlew :example-terminal:run`)

## Phase 3: Rule

Plan: `docs/superpowers/plans/2026-11-18-phase-3-rule.md` (approved 2026-11-19; done 2026-11-19; committed `de4a8b9` and merged into `main` 2026-12-02).

- [x] Rule (ch 12): propositions, typed variables, RPN rules type-checked when built, contexts, rule sets, overrides
- [x] Extra: wire Rule into PartyRelationship (role and relationship requirements)
- Extras identified, not scheduled: ActivityRule (§12.18), an infix-to-RPN preprocessor (§12.16)

## Phase 4: Quantity and Money

Plan: `docs/superpowers/plans/2026-12-02-phase-4-quantity-money.md` (approved 2026-12-02; done 2026-12-02; committed `098a6f7` and merged into `main` 2026-12-02).

- [x] Quantity (ch 10): units (SI, man-hour, derived), arithmetic, comparison, the seven rounding strategies, unit conversion
- [x] Money (ch 11): currencies, money, exchange rates and the currency converter; Locale and ISOCountryCode replace the country stand-in
- [x] Terminal story v2: Alice's first day costed in pounds
- Extras identified, not scheduled: ExchangeRateType and its applicability rules (§11.8.1); money ÷ quantity for a cost per unit (revisit with Product pricing); fuller ISO currency/country catalogues

## Phase 5: Customers, products and orders

Too big for one plan (four chapters, ~160 diagrams and tables), so it is three, each runnable on its own:
5a `docs/superpowers/plans/2026-12-02-phase-5a-crm.md`, 5b `docs/superpowers/plans/2026-12-02-phase-5b-product.md`,
5c `docs/superpowers/plans/2026-12-02-phase-5c-order-inventory-payment.md` (needs 5b). All written 2026-12-02;
5a approved, built and committed 2026-12-02, 5b and 5c awaiting approval.

- [x] Customer relationship management (ch 6), plan 5a: CRM roles, communications and routings, threads, customer
      service cases, actions and outcomes, the communication manager; terminal story v3 (Bob's damaged widgets)
- Extras identified, not scheduled: preferences on a customer (a ch 4 extra); customer roles within an order (§9.6, with 5c)
- [ ] Product (ch 7)
- [ ] Order (ch 9) and Inventory (ch 8): build their cores, then link them, since they refer to each other
- [ ] Payment and PaymentMethod (ch 11 §11.9), moved here from Phase 4 to go with Order; lives in `money`, since the book gives Payment no party link

## Phase 6: Examples

Both confirmed by the user (2026-10-26); both live outside the library so it stays framework-free.

- [ ] Terminal story: a plain Java program that walks through a scenario (e.g. Acme hires Alice, Alice orders
      three widgets) using Party, Product, Money and Order together *(proposed: can start earlier with Parties only)*
- [ ] Spring app: a small Spring Boot app whose JPA entities map to and from the library's types, as the
      user's own projects will

Why this order: reading the chapters (2026-10-21) showed Party and PartyRelationship need nothing from later
chapters except a country code, and the book makes PartyRelationship's Rule hooks optional. Rule is nearly
self-contained. Money is a kind of Quantity, so those two go together. Product, Order and Inventory depend on
almost everything else, so they come last.

## Java approach *(proposed)*

- Records for immutable values (Money, Quantity, identifiers); `BigDecimal` for exact amounts
- Sealed interfaces for closed variants (e.g. Party → Person | Organization)
- Interfaces/abstract classes where the book expects domain-specific adaptation
- Unit tests derived from each chapter's model and rules
- No framework annotations in the library; types must be easy to rebuild from stored fields
