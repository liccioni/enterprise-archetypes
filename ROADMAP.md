# Enterprise Archetypes: Roadmap

A Java implementation of the archetype patterns from *Enterprise Patterns and MDA: Building Better
Software with Archetype Patterns and UML* by Jim Arlow and Ila Neustadt (chapters 4–12).

Tick items off as they land, so this file shows where the project stands.

## Status

- **Current phase:** 19 (#36). Design `docs/superpowers/specs/2027-01-02-kitchen-operations-design.md` approved
  2027-01-02; 19a (shared persistence, #150–#153) is done, 19b (#154) is next; 19c deferred (#155). The roles and
  relationships page (#173, #185–#188) is done; moving the rest of the demo data into database scripts is #184. Phases 0–18 and every extra are done:
  Phases 0–6 and extras 7a–7y (2026-12-21/22), the demo page (8), end-to-end Cucumber (9) and the order flow
  (10) on 2026-12-22, roles and responsibilities (11, PR #27), addresses (12, PR #37) and the rule playground (13,
  PR #46) on 2026-12-23, the back-office UI (14, PR #57) and customer service cases (15, PR #67) on 2026-12-24,
  the clean-and-light refresh with the Overview page (PR #69, 2026-12-24) and goods inventory (16, PR #74,
  2026-12-28) with its follow-ups (PR #76), service inventory (16b, PR #78, 2026-12-28), the rest of the order
  events (17, 2026-12-28), the money tools (18a, PR #113, 2026-12-28), the quantity tools (18b, PR #136, 2026-12-28) and the bug-fix batch
  for the Phase 16b/17 follow-ups (#87, #90, #92–#100, 2026-12-28), released as v0.12.1, and serving the waiting list
  on demand instead of on a timer (v0.12.2, 2026-12-28), and the Phase 18 follow-ups (#114–#120, PR #147;
  #132–#135, PR #146; 2027-01-02), which closed the Phase 18 milestone
- **Released:** v0.12.3 (2027-01-02, the Phase 18 follow-ups); v0.12.2 (2026-12-28, the waiting list served on demand); v0.12.1 (2026-12-28, the Phase 16b/17 follow-ups); v0.12.0 (2026-12-28, Phase 18b); v0.11.0 (2026-12-28, Phase 18a); v0.10.1 and v0.10.0 (2026-12-28, Phase 17); v0.9.0 (2026-12-28, Phase 16b); v0.8.1 (2026-12-28, Phase 16 follow-ups); v0.8.0 (2026-12-28, Phase 16); v0.7.0 (2026-12-24, the refresh and Overview); v0.6.0 (2026-12-24, Phase 15); v0.5.0 (2026-12-24, Phase 14); v0.4.0 (2026-12-23, Phase 13); v0.3.0 (2026-12-23, Phase 12); v0.2.0 (2026-12-23, Phase 11); v0.1.1 (2026-12-22) was the first release. Releases are cut by release-please (see "Releases")
- **Running at:** https://archetypes-example-latest.onrender.com/ (Render Free, from the GHCR image; every push to
  `main` redeploys it). The page's footer shows the running version and commit, from `GET /api/about`
- **Dependencies:** versions live in `gradle/libs.versions.toml`; Dependabot opens weekly grouped PRs for them and
  for the GitHub Actions
- **Next:** Phase 19 (GitHub milestone: a second example app for kitchen operations), shown through the Spring app. Open issues outside the phases: #59 (the 404 route and product
  search beyond names), #60 (customer profiles), Phase 18's deferred features (#122–#125), and the service-inventory
  follow-ups #138 (waiting-list isolation and slot locking), #139 (a line amended to another product keeps the old
  line's expected date and comment) and #144 (a configurable slot sale horizon). Open idea: a real database instead of in-memory H2 on Render. `v0.1.0` tags main
  as it stood before release-please (`23005c3`), so `CHANGELOG.md`'s first compare link works
- **Last updated:** 2027-01-02

## Ground rules for agents

- **Design first.** No scaffolding or code until the user approves the written design (Phase 0).
- **Scoped work is a GitHub issue (since 2027-01-02).** Once a design or plan is written, every task in it gets an
  issue in the phase's milestone, linked from the phase's scoping issue, before any code. So does anything deferred
  (a follow-up, a review minor, a later slice such as 19c). Issue numbers go in the plan's tasks and in this file, so
  the work can be picked up later from GitHub alone.
- **Git:** commit only when the user asks. Never push to `main`; use a feature branch and a PR, merged by rebase.
  Every commit message starts with a Conventional Commit type (`feat:`, `fix:`, `docs:`…): it sets the next version.
- **The book is copyrighted.** Read the chapters to get each model and its rules right, and write tests from
  them, but don't copy long passages into code, comments, docs or chat. Where to find it is in the agent memory
  and the session note; ask the user if you can't find it. Reading it in place triggers a macOS privacy prompt
  on every access, so ask once, read the copy at `~/.cache/enterprise-archetypes/book/html/` (re-copy there once if missing; never into the repo).
- **Coverage gate (since 2026-12-21, `1c2401d`):** `./gradlew build` runs JaCoCo and fails if a module's line or
  branch coverage drops below its floor in the root `build.gradle.kts` (library 99%/99%, Spring app 99%/98%,
  terminal story 95%/60%). New code comes with tests that keep it there; don't lower a floor to get a build through.
  Reports are in each module's `build/reports/jacoco/test/`.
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
- Extras identified, not scheduled: ActivityRule (§12.18), an infix-to-RPN preprocessor (§12.16); literal values in
  rules, so a threshold like "10 or more" can live in the rule instead of every context (found building 5b prices;
  scheduled as Phase 7a)

## Phase 4: Quantity and Money

Plan: `docs/superpowers/plans/2026-12-02-phase-4-quantity-money.md` (approved 2026-12-02; done 2026-12-02; committed `098a6f7` and merged into `main` 2026-12-02).

- [x] Quantity (ch 10): units (SI, man-hour, derived), arithmetic, comparison, the seven rounding strategies, unit conversion
- [x] Money (ch 11): currencies, money, exchange rates and the currency converter; Locale and ISOCountryCode replace the country stand-in
- [x] Terminal story v2: Alice's first day costed in pounds
- Extras identified, not scheduled: ExchangeRateType and its applicability rules (§11.8.1); money ÷ quantity for a cost per unit (done in Phase 7b); fuller ISO currency/country catalogues

## Phase 5: Customers, products and orders

Too big for one plan (four chapters, ~160 diagrams and tables), so it is three, each runnable on its own:
5a `docs/superpowers/plans/2026-12-02-phase-5a-crm.md`, 5b `docs/superpowers/plans/2026-12-02-phase-5b-product.md`,
5c `docs/superpowers/plans/2026-12-02-phase-5c-order-inventory-payment.md` (needs 5b). All written 2026-12-02;
5a approved, built and committed 2026-12-02; 5b and 5c approved, built and committed 2026-12-02
(`fb214b8`, `d7048d5`).

- [x] Customer relationship management (ch 6), plan 5a: CRM roles, communications and routings, threads, customer
      service cases, actions and outcomes, the communication manager; terminal story v3 (Bob's damaged widgets)
- Extras identified, not scheduled: preferences on a customer (a ch 4 extra); customer roles within an order (§9.6, with 5c)
- [x] Product (ch 7), plan 5b: product types and instances, identifiers, features, rule-based and arbitrary prices,
      the product catalog; terminal story v4 (Acme lists a widget with a volume price)
- Product extras identified, not scheduled, in this order: Batch (§7.9, done in Phase 7c); ProductRelationship (§7.20, done in Phase 7g); measured
  products (§7.24); services and their delivery lifecycle (§7.25–7.26); packages, product sets, propositions of
  inclusion and PricingStrategy (§7.14–7.19, §7.23); feature- and price-range catalog search. The pleomorph
  variants (§7.27) are alternatives to this model and won't be built
- [x] Order (ch 9) and Inventory (ch 8), plan 5c: purchase and sales orders with lines, charges and taxes; status
      derived from an audit trail of lifecycle, amend, despatch, receipt, invoice and payment events; the order
      manager; stock per product type and reservations with availability and cancellation policies and a waiting
      list. Order and Inventory don't depend on each other: the caller links a reservation to an order
- [x] Payment and PaymentMethod (ch 11 §11.9), plan 5c: in `money`, since the book gives Payment no party link;
      terminal story v5 (Bob orders, is sent and pays for twelve widgets)
- Order and inventory extras identified, not scheduled: discounts (§9.17, next as Phase 7d); SalesTaxPolicy (§9.9); account snapshots
  on OrderPayment; adding returned items to an event after the fact; inventory's outstanding purchase orders and
  restock policy (§8.5); service inventory and the capacity manager (§8.6–8.7, need the services extra)

## Phase 6: Examples

Both confirmed by the user (2026-10-26); both live outside the library so it stays framework-free.

- [x] Terminal story: a plain Java program that walks through a scenario using Party, Product, Money and Order
      together; grown phase by phase (v1–v5), it ends with Bob ordering, receiving and paying for twelve widgets
- [x] Spring app: a small Spring Boot app whose JPA entities map to and from the library's types, as the
      user's own projects will (plan `docs/superpowers/plans/2026-12-02-phase-6-spring-app.md`, approved and built
      2026-12-02): JPA-backed PartyManager, ProductCatalog and OrderManager on H2, and a startup runner that replays
      the widget sale and reads it back (`./gradlew :example-spring:bootRun`)
- Spring app extras identified, not scheduled: PartyRelationship, CRM and Inventory on JPA; web endpoints and the H2
  console; schema migrations (Flyway); storing signatures that carry a host-specific PartyAuthentication

## Phase 7: Extras

The book's core is done; Phase 7 picks extras off the lists above one plan at a time, smallest and most-felt
first. Each is labelled where it goes beyond the book.

- [x] 7a: literal values in rules (an extension: the book has none), plan
      `docs/superpowers/plans/2026-12-21-phase-7a-rule-literals.md` (approved, built, reviewed and committed 2026-12-21).
      Number and date literals as rule terms; the widget volume price drops `volumeThreshold` from its contexts;
      the Spring app's rule JSON learns the new terms
- [x] 7b: money ÷ quantity for a cost per unit (Table 11.5, book core left out of Phase 4), plan
      `docs/superpowers/plans/2026-12-21-phase-7b-cost-per-unit.md` (built, reviewed and committed 2026-12-21).
      `CostPerUnit` with `Money.divide(Quantity)` and `costOf(Quantity)`; the story's hourly rate uses it
- [x] 7c: Batch (§7.9, Figure 7.8, Table 7.4), plan `docs/superpowers/plans/2026-12-21-phase-7c-batch.md`
      (built, reviewed and committed 2026-12-21). `Batch` and `BatchIdentifier`; a product instance may name its batch
- [x] 7d: discounts (§9.17, Figure 9.17), plan `docs/superpowers/plans/2026-12-21-phase-7d-discounts.md` (built,
      reviewed and committed 2026-12-22). Monetary and percentage discounts recorded by a `DiscountEvent`, the most
      recently authorized in force; `discountedTotal()`, and `balance()` now owes the discounted total; rule-based
      `DiscountType`s in a `DiscountTypes` registry; the Spring app stores the event. Picked over more of the Spring
      app on JPA because it adds the book's own model to the library
- [x] 7e: SalesTaxPolicy (§9.9, Figure 9.7, Table 9.8), plan
      `docs/superpowers/plans/2026-12-21-phase-7e-sales-tax-policy.md` (built, reviewed and committed 2026-12-22). One
      prevailing rate per tax category in a `SalesTaxPolicies` registry, giving `TaxOnLine` snapshots
- [x] 7f: customer roles within an order (§9.6, Table 9.7), plan
      `docs/superpowers/plans/2026-12-22-phase-7f-customer-roles-in-order.md` (built, reviewed and committed 2026-12-22).
      Buying and selling sides for each role, `Order.rolesOf(party)`, and no party on both sides of an order (an
      extension: the book only calls that hard to imagine)
- [x] 7g: ProductRelationship (§7.20–7.21, Figure 7.19, Table 7.8), plan
      `docs/superpowers/plans/2026-12-22-phase-7g-product-relationship.md` (built, reviewed and committed 2026-12-22).
      The six kinds of relationship between product types in a `ProductRelationships` registry, with up-sell,
      cross-sell, substitute and replacement queries; compatibility checked both ways and never contradicted
- [x] 7h: measured products (§7.24, Figure 7.23), plan
      `docs/superpowers/plans/2026-12-22-phase-7h-measured-products.md` (built, reviewed and committed 2026-12-22).
      `MeasuredProductType` wraps a ProductType with a preferred metric and the possible ones;
      `MeasuredProductInstance` is a quantity of it, costed per preferred unit after conversion
- [x] 7m: outstanding purchase orders and restock policy (§8.5), plan
      `docs/superpowers/plans/2026-12-22-phase-7m-restock-policy.md` (built, reviewed and committed 2026-12-22).
      Entries link open purchase orders by identifier; quantity on order and expected by a date; `RestockPolicy`
      rules over the supplied facts. Amends 5c: inventory may now depend on order (one way; order never on
      inventory)
- [x] 7i: services and their delivery lifecycle (§7.25–7.26), plan
      `docs/superpowers/plans/2026-12-22-phase-7i-services.md` (built, reviewed and committed 2026-12-22).
      `ServiceType` and `ServiceInstance` wrap the product records; `ServiceDeliveryStatus`; schedule, reschedule,
      execute, complete and cancel return copies, and undrawn transitions are refused
- [x] 7l: catalog search by feature and price range (§7.11), plan
      `docs/superpowers/plans/2026-12-22-phase-7l-catalog-search.md` (built, reviewed and committed 2026-12-22).
      `findProductTypeByProductFeatureType` and `...AndPrice` with a `PriceRange`, on both catalogs; matching rules
      are extensions (the book names the finders only); preconditions aren't evaluated
- [x] 7p: ExchangeRateType (§11.8.1–11.8.2), plan
      `docs/superpowers/plans/2026-12-22-phase-7p-exchange-rate-type.md` (built, reviewed and committed 2026-12-22).
      Typed rates with applicability rules; money may now depend on rule (acyclic)
- [x] 7n: returned items added after the fact (§9.25.4, §9.28.5), plan
      `docs/superpowers/plans/2026-12-22-phase-7n-returned-items.md` (built, reviewed and committed 2026-12-22).
      `Order.returnItems` on a CancelEvent or AmendOrderLineEvent in the trail. Follow-up (predates 7n):
      `OrderManager` can't save back an order changed after the fact (returnItems, rejectItems, markAssessed)
- [x] 7q: customer preferences (§4.22), plan
      `docs/superpowers/plans/2026-12-22-phase-7q-customer-preferences.md` (built, reviewed and committed 2026-12-22).
      Preferences on Party and Customer; party may now depend on quantity; JPA storage deferred to 7u/7v
- [x] 7s: infix-to-RPN preprocessor (§12.16), plan
      `docs/superpowers/plans/2026-12-22-phase-7s-infix-to-rpn.md` (built, reviewed and committed 2026-12-22).
      `RuleParser.parse(name, infix)` → `Rule`; precedence comparisons > NOT > AND > XOR > OR (an extension: the
      book's RPN needs none); errors carry a column; depth capped at 256
- [x] 7r: ActivityRule (§12.18), plan
      `docs/superpowers/plans/2026-12-22-phase-7r-activity-rule.md` (built, reviewed and committed 2026-12-22).
      Wraps a Rule; the activity runs once, after a true evaluation; kept out of RuleSet
- [x] 7t: fuller ISO 4217 and ISO 3166 catalogues, plan
      `docs/superpowers/plans/2026-12-22-phase-7t-iso-catalogues.md` (built, reviewed and committed 2026-12-22).
      Derived from the JDK; numeric country code and official name stay null (the JDK has neither)
- [x] 7o: account snapshots on OrderPayment (§9.20, Figure 9.20), plan
      `docs/superpowers/plans/2026-12-22-phase-7o-account-snapshots.md` (built, reviewed and committed 2026-12-22).
      Optional `toAccount`/`fromAccount` text; stored in the Spring app's event JSON
- [x] 7w: signatures with a host-specific PartyAuthentication (§4.9), plan
      `docs/superpowers/plans/2026-12-22-phase-7w-signature-authentication.md` (built, reviewed and committed
      2026-12-22). The Spring app's `AppAuthentication` round-trips in order authorizations and rule overrides;
      no secrets are stored
- [x] 7j: service inventory and the capacity manager (§8.6–8.7), plan
      `docs/superpowers/plans/2026-12-22-phase-7j-service-inventory.md` (built, reviewed and committed 2026-12-22).
      `ServiceInventoryEntry`, `CapacityManager`, period and available-slot queries on `Inventory`
- [x] 7k: packages, product sets, propositions of inclusion and PricingStrategy (§7.14–7.19, §7.23), plan
      `docs/superpowers/plans/2026-12-22-phase-7k-packages.md` (built, reviewed and committed 2026-12-22).
      Counting semantics plus an admission rule (extensions, recorded as rulings); repeated top-level subsets on
      one set are refused in favour of `IsSelectionOf`; aggregated packages must be sold at an ArbitraryPrice
- [x] 7u: schema migrations with Flyway, plan `docs/superpowers/plans/2026-12-22-phase-7u-flyway.md` (built, reviewed
      and committed 2026-12-22). `V1__baseline.sql`, `ddl-auto=validate`; change the schema by adding a migration
- [x] 7v (part 1): PartyRelationship and goods Inventory on JPA, plan
      `docs/superpowers/plans/2026-12-22-phase-7v-jpa-party-crm-inventory.md` (built, reviewed and committed
      2026-12-22). V2 and V3 migrations; services in the JPA inventory throw UnsupportedOperationException; CRM
      on JPA follows as part 2; party preferences still unstored
- [x] 7v (part 2): CRM on JPA, plan `docs/superpowers/plans/2026-12-22-phase-7v2-jpa-crm.md` (built, reviewed and
      committed 2026-12-22). One row per case with its tree as JSON; single writer assumed; identifiers over 100
      characters fail at the database (as in parts 1 and 7u)
- [x] 7x: web endpoints and the H2 console, plan `docs/superpowers/plans/2026-12-22-phase-7x-web-endpoints.md` (built,
      reviewed and committed 2026-12-22). Eight endpoints under `/api` (one write: adding a party); console only
      under the `dev` profile on 127.0.0.1; no Spring Security (a localhost example)
- [x] 7y: the open follow-ups, plan `docs/superpowers/plans/2026-12-22-phase-7y-follow-ups.md` (built and
      committed 2026-12-22). `OrderManager` stores rejections, assessments and returns made after the fact; the
      Spring app stores party preferences (V5) and services in its inventory (V6), with capacity managers as named
      beans
- Batches for the remaining 17 (planned 2026-12-22), each phase planned, built test-first, reviewed, committed on
  its own branch and fast-forwarded onto `main`:
  - Batch 1, Product (5): 7h measured products; 7i services and their delivery lifecycle; 7j service inventory and
    the capacity manager (after 7i); 7k packages, product sets and PricingStrategy; 7l catalog search
  - Batch 2, order, inventory, money and CRM gaps (5): 7m outstanding purchase orders and restock policy; 7n
    returned items added after the fact; 7o account snapshots on OrderPayment; 7p ExchangeRateType; 7q customer
    preferences
  - Batch 3, Rule, data and the Spring app (7): 7r ActivityRule; 7s infix-to-RPN preprocessor; 7t fuller ISO
    catalogues; 7u Flyway migrations; 7v PartyRelationship, CRM and Inventory on JPA (after 7u); 7w signatures with
    a host-specific PartyAuthentication; 7x web endpoints and the H2 console (last)
- Order of the remaining extras (agreed 2026-12-21; 7d above is #1). Orders first, since they build on what
  just landed; Product in its agreed order; the example-only Spring work last:
  1. Discounts (§9.17), as 7d
  2. SalesTaxPolicy (§9.9), beside discounts on order lines, as 7e
  3. Customer roles within an order (§9.6), as 7f
  4. ProductRelationship (§7.20), as 7g
  5. Measured products (§7.24), using 7b's cost per unit
  6. Services and their delivery lifecycle (§7.25–7.26)
  7. Service inventory and the capacity manager (§8.6–8.7); needs #6
  8. Packages, product sets, propositions of inclusion and PricingStrategy (§7.14–7.19, §7.23)
  9. Feature- and price-range catalog search
  10. Inventory's outstanding purchase orders and restock policy (§8.5)
  11. Adding returned items to an event after the fact
  12. Account snapshots on OrderPayment
  13. ExchangeRateType and its applicability rules (§11.8.1)
  14. Preferences on a customer (a ch 4 extra)
  15. ActivityRule (§12.18)
  16. An infix-to-RPN preprocessor (§12.16)
  17. Fuller ISO currency and country catalogues
  18. Schema migrations (Flyway), before the Spring app gains more tables
  19. PartyRelationship, CRM and Inventory on JPA in the Spring app
  20. Storing signatures that carry a host-specific PartyAuthentication
  21. Web endpoints and the H2 console

Why this order: reading the chapters (2026-10-21) showed Party and PartyRelationship need nothing from later
chapters except a country code, and the book makes PartyRelationship's Rule hooks optional. Rule is nearly
self-contained. Money is a kind of Quantity, so those two go together. Product, Order and Inventory depend on
almost everything else, so they come last.

## Phase 8: Demo page

Plan: `docs/superpowers/plans/2026-12-22-phase-8-demo-page.md` (asked for, built and committed 2026-12-22).

- [x] One static page, `example-spring/src/main/resources/static/index.html`, over the existing `/api`: parties and
      their orders, order detail, product prices and quotes, adding a party. No framework or build step.
- To demo: `./gradlew :example-spring:bootRun --args='--spring.profiles.active=dev'`, then open
  `http://127.0.0.1:8080/` (the page) and `http://127.0.0.1:8080/h2-console` (JDBC URL `jdbc:h2:mem:archetypes`).
  `./gradlew :example-terminal:run` tells the same story in the terminal.

## Phase 9: End-to-end Cucumber scenarios

Plan: `docs/superpowers/plans/2026-12-22-phase-9-e2e-cucumber.md` (approved 2026-12-22; rescoped the same day
from a 95% coverage target to the demo's journeys, since the unit tests already cover 99%). The end-to-end floor is a
ratchet, not a target. Run with `./gradlew :example-e2e:test`; the report is in `example-e2e/build/reports/`.

- [x] 9a: harness, coverage gate and today's endpoints (built and committed 2026-12-22). Baseline 31.7% of lines,
      17.9% of branches
- [x] 9b: parties in full (built and committed 2026-12-22). 35.6% of lines, 20.5% of branches
- [x] 9c: the widget sale over the API: add a product type, create a sales order, open, despatch, pay and close it
      (built and committed 2026-12-22). 36.6% of lines, 24.5% of branches
- [x] 9d: close-out (2026-12-22): floor at the reached level (36% / 24%), merged to `main`
- The API after Phase 9: `GET /api/parties` (by name, or by registered identifier and authority),
  `GET|DELETE /api/parties/{id}`, `POST /api/parties`, `GET /api/parties/{id}/orders?role=`, `GET /api/orders/{id}`,
  `POST /api/orders`, `POST /api/orders/{id}/events`, `GET /api/products` (by name or category),
  `GET /api/products/{id}`, `GET /api/products/{id}/prices?quantity=`, `POST /api/products`
- Unit-tested only (no end-to-end journey): rules, quantity and money beyond what pricing uses, party relationships
  (until Phase 11 added roles, relationships, responsibilities and capabilities), inventory, CRM, and the order events past the demo's lifecycle (amend, returns, rejections, invoices)
- Dropped in the rescope: rules, quantity and money endpoints; party relationships; the rest of products and orders;
  inventory; CRM. Each stays covered by its unit and JPA tests

## Phase 10: The order flow on the demo page

Asked for by the user on 2026-12-22, after Phase 9 added the order-writing API.

- [x] A "Place an order" tab: vendor and customer by whole name, product type, quantity, VAT rate and sales channel.
      The vendor is also the payment receiver; the customer is the initiator, purchaser and order receiver
- [x] Lifecycle buttons on an order: open, despatch everything outstanding, take the rounded balance, close, cancel.
      Close is offered only once nothing is outstanding and the balance is paid: the library requires only that the
      order is open (§9.12) and leaves judging that it is complete to whoever closes it. Cancel is offered only on an
      open order, as the library requires
- [x] Bob, as the startup runner records him, now has the postal address the runner already put in his order
      summary, so orders can be placed for him
- Checked by hand in a browser: place, open, despatch, pay, close. `DemoPageTest` checks the page calls only
  `/api/orders` and the other existing paths; it can't catch a script error, so the page is also run through
  `node --check` by hand

## Phase 11: Roles and responsibilities (2026-12-23)

Asked for by the user on 2026-12-23: the one gap the library had against the book, §5.8 Responsibilities and
§5.9 Capabilities, shown through the Spring app like everything else from now on. Design:
`docs/superpowers/specs/2026-12-23-roles-and-responsibilities-design.md`; plan:
`docs/superpowers/plans/2026-12-23-phase-11-roles-and-responsibilities.md`; GitHub milestone 1, issues #10–#20.

- [x] Library: `Responsibility` (conditions of satisfaction and requirements, as rule sets), mandatory and optional
      responsibilities on `PartyRoleType`, `AssignedResponsibility` (period, who assigned it), `Capabilities` (a
      party's facts), and `MissingFactException` when a rule names a fact the context lacks
- [x] `PartyRelationshipManager` gained a type registry, capabilities, `assignResponsibility`, `responsibilitiesOf`
      and `assess`. A role's requirements and its mandatory responsibilities' requirements are checked against the
      party's capabilities; a relationship's against both parties' (the supplier's win on a clash)
- [x] JPA: migration V7 (`party_role_type_responsibility`, `party_capabilities`, `assigned_responsibility`)
- [x] API: `POST|GET /api/role-types[/{name}]`, `POST|GET /api/relationship-types[/{name}]`,
      `PUT|GET /api/parties/{id}/capabilities`, `POST|GET /api/parties/{id}/roles`, `POST /api/relationships`,
      `POST|GET /api/roles/{id}/responsibilities`, `POST /api/roles/{id}/responsibilities/{name}/assessment`.
      Facts are a JSON object: numbers, true/false or ISO date-times. A rule naming a missing fact is a 409
- [x] Seed: Acme employs Alice Smith, who keeps timesheets and, being senior, reviews juniors
- [x] Demo page: a party's capabilities, roles, responsibilities and relationships, with forms to give a role or an
      optional responsibility and to assess a responsibility against an outcome. Checked by hand in a browser
- [x] Cucumber journey `journey/roles-and-responsibilities.feature`; the e2e coverage floor rose to 0.43/0.27

## Phase 12: Addresses on Add a party (2026-12-23)

Asked for by the user on 2026-12-23, after a party made on the page couldn't be ordered for ("has no postal
address"). Design: `docs/superpowers/specs/2026-12-23-addresses-on-add-a-party-design.md`; plan:
`docs/superpowers/plans/2026-12-23-phase-12-addresses-on-add-a-party.md`; GitHub milestone "Phase 12", issues
#30–#35.

- [x] Library: `Party.withAddress` and `PartyManager.addAddress` (§4.13), in memory and JPA. An unknown or deleted
      party is "no party X"; an address the party already has is refused
- [x] API: `PartyView` shows `addresses` (kind, one readable line, uses, validity), and
      `POST /api/parties/{id}/addresses` adds one. This reverses Phase 7x's rule that responses never show
      addresses or phone numbers: the user chose to show them on 2026-12-23. Card numbers and payments stay hidden
- [x] Demo page: Add a party takes a postal address, a phone number and an email address; a party's page lists its
      addresses and can add one. Checked by hand: a party made on the page, with an address, was ordered for
- [x] Cucumber journey `journey/addresses.feature`; the e2e coverage floor rose to 0.44/0.28

## Phase 13: Rule playground (2026-12-23)

Asked for by the user ("I would also like to see the rules being used, some kind of visual rule engine"), who chose
to have both: building rules without typing, and seeing why a rule came out true or false. Design:
`docs/superpowers/specs/2026-12-23-rule-playground-design.md`; plan:
`docs/superpowers/plans/2026-12-23-phase-13-rule-playground.md`; GitHub milestone "Phase 13", issues #40–#45.

- [x] Library: `Rule.explain` and `RuleSet.explain` (an extension: the book's evaluate gives only the result) record
      the value each term left, in RPN order, and each rule's override or explanation; `evaluate` is built on them
- [x] JPA: Flyway V8 `saved_rule_set` holds rule sets as `RuleSetJson`, with two seeded examples ("volume discount",
      "weekday member"); a taken name is refused
- [x] API: `POST /api/rules/parse` (a syntax error is a 400 with its column), `POST /api/rules/evaluate` (steps per
      rule; a missing fact is a 422), and `/api/rule-sets` to list, open, save, replace and delete
- [x] Demo page: a Rules tab. One rule tree for everything: rules are built from blocks or typed as text, and either
      re-draws the other; evaluating labels and colours each block true or false; overrides belong to the rule set
      and are saved with it; the rules on the widget's prices and the Employee role type open as copies. Checked by
      hand in a browser
- [x] Cucumber journey `journey/rule-playground.feature`; the e2e coverage floor rose to 0.46/0.29

## Phase 14: Back-office UI (2026-12-24)

Asked for by the user, who wanted a modern React-style UI in place of the demo page. Design:
`docs/superpowers/specs/2026-12-23-back-office-ui-design.md`; plan:
`docs/superpowers/plans/2026-12-24-phase-14-back-office-ui.md`; GitHub milestone "Phase 14".

- [x] `example-web/`: a React + TypeScript (strict) + Mantine app with a light/dark toggle and Tabler icons. Screens:
      Parties (search, add with addresses), a party's page (addresses, roles, responsibilities, capabilities,
      relationships, orders), Products (prices and quotes), Orders (table, new order, lifecycle actions) and the
      Rules playground. A typed client in `src/api/*.ts` is the only code that calls the API; money stays decimal
      strings, rounded half-up with BigInt
- [x] API: list endpoints for the tables, `GET /api/parties`, `GET /api/orders` (optionally `?partyId=`) and
      `GET /api/products`; existing query parameters keep working. App-level only: nothing in `archetypes/` changed
- [x] Built by `./gradlew build`: a Gradle node plugin downloads a pinned Node, then lint, type-check, unit tests
      (Vitest) and `vite build`; `example-spring` copies `example-web/dist` into `static/`, and `SpaForward` answers
      client routes such as `/orders/123` with `index.html`
- [x] The old page (`legacy.html`) and its hand-run node check are gone. `DemoPageTest` now checks that `/` serves
      the app and that every path in `example-web/src/api` is one the server answers; the e2e feature
      `page/demo-page.feature` checks the root, a client route and the missing legacy page
- [x] To run: `./gradlew :example-spring:bootRun`, then http://localhost:8080; `npm run dev` in `example-web/` for
      live reload against `bootRun`. The screens are checked by hand in a browser

## Phase 15: Customer service cases (2026-12-24)

The first CRM showcase: customer service cases (§6.6–6.7) through the Spring app and the back office. Design:
`docs/superpowers/specs/2026-12-24-crm-cases-design.md`; plan:
`docs/superpowers/plans/2026-12-24-phase-15-crm-cases.md`; GitHub milestone "Phase 15: CRM showcase".

- [x] API (app-level; nothing in `archetypes/` changed): `GET /api/cases` (optionally `?raisedBy=` a role id),
      `GET /api/cases/{id}`, `POST /api/cases`, `POST /api/cases/{id}/threads`,
      `POST /api/cases/{id}/threads/{topic}/communications` (replies, and routings between representatives, with an
      escalation flag), `POST /api/cases/{id}/communications/{communicationId}/actions`,
      `POST .../actions/{index}/outcomes`, `POST /api/cases/{id}/threads/{topic}/end` and
      `POST /api/cases/{id}/close`; plus `GET /api/roles?type=` for the roles of a type. A message to a closed case
      or a bad routing is a 409
- [x] Back office: Customer service, a cases table with a new-case form, a case page (threads, replies, routing,
      actions and outcomes, end thread, close case) and a Cases card on a party's page
- [x] Demo data (`CustomerServiceRunner`): the CRM role types, Carol White (a second representative, with an email
      and a phone), Alice's work phone, roles for Bob, Alice and Carol, and the case "Widgets arrived late" with a
      reply from Alice and a pending action to check the despatch date
- [x] Checked by `CaseApiTest`, the runner test, the web tests and the e2e journey
      `journey/customer-service.feature`: Alice replies, routes the case to Carol as an escalation, Carol adds an
      action and records its outcome, the thread ends, the case closes and a further message is a 409
- Known gap: an action can't be closed from the app. The communication manager has no operation to change an
      action's status, and the library stays as it is, so actions stay pending and only gain outcomes
- Split out: customer profiles are GitHub issue #60

## Clean-and-light refresh (2026-12-24)

A restyle of the back office to the "clean and light" look chosen from three mockups, an Overview home page and
two Rules page fixes from #59. Front end only. Design: `docs/superpowers/specs/2026-12-24-clean-light-refresh-design.md`;
plan: `docs/superpowers/plans/2026-12-24-clean-light-refresh.md`; PR #69, released as v0.7.0.

- [x] Theme (`example-web/src/theme.ts`): near-black primary actions, hairline borders, 8px radii; links, plain
      badges and switches stay blue; filled buttons and checkboxes take Mantine's scheme-aware contrast colour so
      dark mode stays readable
- [x] Shell: an off-white sidebar with an icon for each section and a white active pill, and content centred in a
      width-limited `Container`; a shared `PageHeader` (title, badges, subtitle, actions) on every page
- [x] Overview at `/` (it replaces the redirect to Parties): Parties, Open orders, Open cases and Rule sets tiles
      from the existing list endpoints (a failed list shows "–") and the five newest cases
- [x] Rules: Evaluate's result or error shows beside the Evaluate button, and the rule set being built survives
      leaving `/rules` (`PlaygroundProvider` above the routes)
- Still open in #59: a catch-all 404 route, and product search by more than the name

## Phase 16: Goods inventory (2026-12-28)

Stock tied to orders (§8.2–8.9) through the Spring app and the back office. Design:
`docs/superpowers/specs/2026-12-28-goods-inventory-design.md`; plan:
`docs/superpowers/plans/2026-12-28-phase-16-goods-inventory.md`; GitHub milestone "Phase 16: Goods inventory". The
service half is Phase 16b (#72).

- [x] API (app-level; nothing in `archetypes/` changed): `PUT /api/products/{id}/inventory` starts tracking a
      product with rules as text (availability, cancellation, restock and its facts); `GET /api/products/{id}/stock`
      and `POST /api/products/{id}/stock` (`{count}`, 1–1000, serials `<product>-0001` onwards, continuing the
      sequence). An order's view gains `stock`, and a new `RECEIPT` event receives a purchase order in full
- [x] Orders and stock: opening a sales order reserves each tracked product (summed over its lines) or puts it on the
      waiting list; despatching delivers the reservation whole (a partial despatch of a tracked line, or one still
      waiting, is a 409); cancelling releases it if the cancellation rule allows (fact `paid`); closing while stock
      is held is a 409; receiving a purchase order adds its items and serves the waiting list. The order event and
      the stock change share one transaction. Orders opened before their product was tracked leave the stock alone
- [x] Restock: the caller fact `cover` (available + on order) against the rule `cover < reorderLevel`
- [x] Two wirings, chosen at startup with `archetypes.inventory.wiring`: `direct` (the default; the order
      controller calls the stock) or `events` (it publishes an application event a synchronous listener applies).
      An unknown value stops the app starting. `/api/about` and the page footer show it
- [x] Back office: a Stock card on a product (counts, restock warning, Add stock, waiting list, serials), a Stock
      panel on an order, Receive on an open purchase order, Despatch held with "Waiting for stock", and an Overview
      "Needs restock" tile when any product needs it
- [x] Demo data (`InventoryRunner`): Widgets tracked with 20 in stock (`WIDGET-1-0001..0020`), cancellation
      `NOT paid`, reorder level 25, and an open purchase order from Northern Widget Works for 10
- [x] Checked by `StockApiTest`, `OrderStockApiTest` (run in both wirings), `SerialNumbersTest`, the runner and
      about tests, the web tests and the e2e journey `journey/stock.feature`

## Phase 16b: Service inventory (2026-12-28)

Service inventory and capacity management (§8.6–8.7) through the Spring app. Spec
`docs/superpowers/specs/2026-12-28-service-inventory-design.md`, plan
`docs/superpowers/plans/2026-12-28-phase-16b-service-inventory.md`; GitHub milestone "Phase 16b: Service inventory".

- [x] API (app-level; nothing in `archetypes/` changed): `PUT /api/products/{id}/service-inventory` tracks a product
      as a service (period of operation, cancellation rule, capacity manager by bean name); `GET
      /api/capacity-managers`; `POST /api/products/{id}/slots` schedules slots (count 1–200, minutes 1–1440, every N
      minutes), `GET .../slots?from&to` lists them (default 28 days) with booking and on-sale, and `POST
      .../slots/{serial}/events` reschedules, starts, completes or cancels one (§7.26). The stock view gains `kind`,
      `heldBack` and `releasedBy`; the goods endpoints refuse a service and the slot endpoints refuse goods (409)
- [x] Capacity: the `twoWeeksAhead` bean puts a slot on sale only within 14 days of its start
- [x] Orders book slots through Phase 16's `OrderStock`, in both wirings: opening reserves slots on sale in the order
      they were scheduled (the library's rule; no slot picking), waits when none is, and a new slot serves the
      waiting list; despatch, cancel and close behave as for goods. An order's stock lists its booked slots
- [x] Back office: a Slots card on a service (on sale · held back · booked, what releases them, Add slots, each
      slot's time, status, booking and sale, with Reschedule, Start, Complete and Cancel where allowed), a Track as a
      service card on an untracked product, and booked slot times on the order's Stock panel
- [x] Demo data (`ServiceRunner`): Widget installation (`INSTALL-1`, 45.00) with two 2-hour slots each weekday for
      four weeks from tomorrow, released by `twoWeeksAhead`, cancellable while unpaid, and one booked by Bob
- [x] Checked by `ServiceStockApiTest` (both wirings), `TwoWeeksAheadTest`, `CapacityManagersTest`,
      `ServiceRunnerTest`, the web tests and the e2e journey `journey/services.feature`

## Phase 17: The rest of the order events (2026-12-28)

Every order event and correction the library has, through the Spring app (ch 9). Spec
`docs/superpowers/specs/2026-12-28-order-events-design.md`, plan
`docs/superpowers/plans/2026-12-28-phase-17-order-events.md`; GitHub milestone "Phase 17: The rest of the order
events" (#25, tasks #80–#86).

- [x] API (app-level; nothing in `archetypes/` changed): `POST /api/orders/{id}/events` takes `DISCOUNT` (percentage
      or amount, or `add: false` to withdraw), `INVOICE` (numbered `INV-<n>` unless named, optional due date),
      `MAKE_PAYMENT`, `MAKE_REFUND`, `ACCEPT_REFUND`, `AMEND_LINE` (change, add with the next line number, or
      remove), `AMEND_PARTY` (a role's party, a line's receiver, or none) and `AMEND_TERMS`. The order view gains
      `discounts`, `discountedTotal`, `amountInvoiced`, `termsAndConditions`, `orderReceiver`, each line's `taxes`
      and a plain-English `history`; `total` is now before discounts
- [x] Corrections: `POST .../rejections` (items rejected on a despatch or delivery), `.../assessments` (a delivery
      line checked) and `.../returns` (items returned after a cancellation or line amendment, by history index)
- [x] Stock rule: amending a stock-tracked line while the order holds its stock is a 409 "release its stock first"
- [x] Back office: History card with Reject items, Mark assessed and Return items; Money card (discount, withdraw,
      invoice, refund; Pay and Accept refund on a purchase order); line, party and terms editors while open; totals
      show Discounted and Invoiced, and the balance comes from the discounted total. A purchase order's payment
      action now makes the payment (it used to send a sales-side event the library refused)
- [x] Demo data (`OrderEventsRunner`): Bob's showcase order for three widgets and a carry case (`CASE-1`, untracked),
      opened, with terms, the case line amended 1→2, a 10% loyal-customer discount and an invoice for what's due
- [x] Checked by `OrderEventsApiTest`, `OrderCorrectionsApiTest`, `OrderStockApiTest` (both wirings),
      `OrderEventsRunnerTest`, the web tests and the e2e journey `journey/order-events.feature`

## Phase 19a: Shared persistence (2027-01-02)

The parties, roles, rules and money registry move out of the shop into a module of their own, `example-persistence`, so
a second app (the kitchen, Phase 19b) can use them. A pure move: no behaviour changes. Spec
`docs/superpowers/specs/2027-01-02-kitchen-operations-design.md`, plan
`docs/superpowers/plans/2027-01-02-phase-19a-shared-persistence.md`; issues #150–#153.

- [x] #150 Migrations per module: `ModuleMigrations` and `ModuleMigrator` (one Flyway history per module, Boot's own
      Flyway off by default through `FlywayOffByDefault`); the shop registers `ModuleMigrations("shop",
      "classpath:db/shop", "shop_schema_history", 100)`; checked by `ModuleMigrationsTest`
- [x] #151 Storage: `JpaPartyManager`, `partyrelationship.*`, `rule.*`, `support.*` and `CurrencyRegistry` live in
      `example-persistence`, wired by `SharedPersistenceAutoConfiguration`; checked by `JpaPartyManagerTest`,
      `JpaPartyRelationshipManagerTest`, `SavedRuleSetsTest`, `CurrencyRegistryTest`
- [x] #152 APIs: `PartyController`, the role and rule controllers and `ApiErrors` (`basePackages =
      "dev.archetypes.example"`) moved too; the shop keeps `PartyOrdersController`; checked by `PartyControllerTest`,
      `RolesApiTest`, `RuleApiTest`, `ApiErrorsScopeTest`, `ShopApiErrorsTest`
- [x] #153 Stands alone: `SharedOnlyApplicationTest` starts the module with no shop (parties served, only the shared
      Flyway history ran) and `NoShopDependencyTest` fails if any compiled main or test class mentions the shop's
      packages

## Phase 19: Roles and relationships page (2027-01-02)

Issue #173 in the Phase 19 milestone: a back-office page to define role types and relationship types, and a card to
form relationships between parties, with the types as reference data in database scripts rather than Java. Plan
`docs/superpowers/plans/2027-01-02-roles-and-relationships-page.md`; issues #185–#188.

- [x] #185 Types from database scripts: the shop's Employer, Employee, Employment and customer-service role types are
      seeded by `db/shop/V11`, the kitchen's by `db/kitchen/V2`; the runners look them up by name. Defining a seeded
      type again over the API is a 409
- [x] #186 API: `GET /api/role-types` and `GET /api/relationship-types` (sorted by name) and
      `GET /api/parties/{id}/relationships` (newest first, each side's role, role type and party; 404 for an unknown
      party). An unknown relationship type, or an unknown role type in a type's allowed pairs, is a 404
- [x] #187 Back office: the Roles page lists both kinds of type with their rules and responsibilities, with forms to
      define each (rules typed as `name: condition`, several joined by `; `, checked by the rule parser before
      posting); the party page gains a Relationships card with a form to form one. A relationship naming a role that
      no longer exists is a 500, not a 409
- [x] #188 Cucumber journey `journey/define-a-relationship.feature`: define a role type with a requirement and a
      relationship type between it and Employer, give two parties those roles, form the relationship and see it in
      each party's list; a pair the type doesn't allow, and a party short of the requirement, are refused
- [ ] #184 Seed the rest of the demo data (parties, products, orders, kitchen runs) from database scripts

## Phase 18b: Quantity tools (2026-12-28)

The library's quantity chapter through the Spring app (ch 10, §7.24). Spec
`docs/superpowers/specs/2026-12-28-quantity-tools-design.md`, plan
`docs/superpowers/plans/2026-12-28-phase-18b-quantity-tools.md`; GitHub milestone "Phase 18: Quantity and money
tools" (#26, tasks #126–#131). Left for later: ordering by measure (#122), chained or inverse conversions (#123),
editing preference weights and customer value (#124), a rounding policy per currency (#125).

- [x] Storage: Flyway `V13__units.sql` (`unit`, `unit_conversion`, `product_type_measure`, `product_type_measure_unit`),
      `UnitRegistry` (built-in units from the library plus added ones, by reference; derived units written as terms
      such as `kg*m/s^2`) and `JpaUnitConverter` (the library's `UnitConverter` over stored conversions)
- [x] API: `GET|POST /api/units` (a clash is 409), `GET /api/units/describe`, `GET|POST /api/unit-conversions` (a
      second for a pair is 409), `GET /api/quantities/convert` (no conversion is 404), `GET /api/rounding` (the seven
      strategies), `GET /api/cost-per-unit` (money ÷ quantity)
- [x] Products sold by measure: `POST /api/products` takes `measure {preferred, possible}`; a measured product's prices
      show a cost per unit, and `GET /api/products/{id}/measured-quote` prices a quantity in any unit it is sold in
- [x] Back office: a Units page (units, conversions, convert, every rounding strategy side by side, cost per unit,
      derived units); a measured product's page shows its units, prices per unit and a Quote by measure card
- [x] Demo data (`UnitsRunner`): centimetre and foot, cm↔m and ft→m, and `CABLE-1` speaker cable at £3.00 a metre
- [x] Checked by `UnitRegistryTest`, `JpaUnitConverterTest`, `UnitApiTest`, `RoundingApiTest`, `CostPerUnitApiTest`,
      `MeasuredProductApiTest`, `UnitsRunnerTest`, the web tests and the e2e journey `journey/units.feature`

## Phase 18a: Money tools (2026-12-28)

The library's money chapter through the Spring app (ch 11). Spec `docs/superpowers/specs/2026-12-28-money-tools-design.md`,
plan `docs/superpowers/plans/2026-12-28-phase-18a-money-tools.md`; GitHub milestone "Phase 18: Quantity and money
tools" (#26, tasks #106–#112). Quantity tools follow in 18b.

- [x] Storage: Flyway `V12__exchange_rates.sql` (`exchange_rate_type`, `exchange_rate`) and `JpaCurrencyConverter`,
      the library's `CurrencyConverter` with the in-memory one's rules: one rate per pair and type at a time, rates
      only of kept types, untyped queries see untyped rates. Types are stored without applicability rules
- [x] API: `GET /api/currencies`; `GET|POST /api/exchange-rate-types` (a duplicate is 409); `GET|POST
      /api/exchange-rates` (an overlap is 409, an unknown type, bad rate or one currency 400); `GET /api/conversions`
      (no rate valid then is 404); `GET /api/orders/{id}?currency=` adds `converted`, the totals at the untyped rate
      valid when the order was created, or null amounts with no such rate
- [x] Payment methods: the payment and refund events take `method` (cash, cheque, or card by its last four digits
      only, stored as `•••• 1234`), and the history names it ("by card (Visa •••• 4242)"). The widget sale's card is
      stored masked too
- [x] Back office: an Exchange rates page (currencies, rates, a converter, rate types); "Show in" on an order's
      totals; a "Paid by" control on Take payment, Pay, Refund and Accept refund
- [x] Demo data (`ExchangeRatesRunner`): a `card` rate type, untyped GBP→EUR 1.17 and GBP→USD 1.27 for 30 days
      either side of start-up, 1.16 and 1.25 back to 2026-01-01, and a card GBP→USD 1.24 now
- [x] Checked by `JpaCurrencyConverterTest`, `ExchangeRateApiTest`, `OrderConversionApiTest`, `PaymentMethodApiTest`,
      `ExchangeRatesRunnerTest`, the web tests and the e2e journey `journey/exchange-rates.feature`

## The container image (2026-12-22)

Jib 3.5.6 builds the Spring app's image without a Dockerfile, on `eclipse-temurin:25-jre` for linux/amd64 and
linux/arm64, running as uid 1000 and recording the widget sale on start (its H2 database is in memory).

- `./gradlew :example-spring:jibDockerBuild`, then `docker run --rm -p 8080:8080 archetypes-example`, and open
  http://localhost:8080/. `jibBuildTar` writes a tarball; `jib -Djib.to.image=<registry>/<name>` pushes both
  architectures to a registry. If Gradle can't find `docker`, its daemon was started without it on the PATH:
  `./gradlew --stop` and run again from a shell
- Checked: starts in about 6 s and uses about 310 MB under a 512 MB limit, so it fits a free-tier machine
- Published by GitHub Actions (`.github/workflows/build.yml`): every push and pull request is built and tested; a
  push to `main` also pushes `ghcr.io/<owner>/archetypes-example` (tags `latest`, the commit and, on a release, the
  version) with the workflow's own token, then calls the `RENDER_DEPLOY_HOOK` secret if it is set. The app listens on
  `PORT` when a host such as Render sets it, otherwise 8080. The package `ghcr.io/liccioni/archetypes-example` is
  public, so Render pulls it without credentials
- Known: Jib's task calls `Task.project` at execution time, which Gradle 9.9 warns will fail in Gradle 10; it's
  inside the plugin, so it waits on a Jib release

## Releases (2026-12-22)

Commits on main follow [Conventional Commits](https://www.conventionalcommits.org/): `fix:` is a patch, `feat:` a
minor, and `feat!:` or a `BREAKING CHANGE:` footer a breaking change (a minor bump while below 1.0); `docs:`,
`chore:`, `test:`, `build:` and `ci:` don't release. PRs merge by rebase, so each commit's own message counts.
release-please keeps a release PR open on main that sets the next version in `version.txt` and updates
`CHANGELOG.md`; merging it tags `vX.Y.Z`, creates a GitHub release and tags that build's image `X.Y.Z` too. Gradle
reads the version from `version.txt`, and the demo page's footer shows it.

## Java approach *(proposed)*

- Records for immutable values (Money, Quantity, identifiers); `BigDecimal` for exact amounts
- Sealed interfaces for closed variants (e.g. Party → Person | Organization)
- Interfaces/abstract classes where the book expects domain-specific adaptation
- Unit tests derived from each chapter's model and rules
- No framework annotations in the library; types must be easy to rebuild from stored fields
