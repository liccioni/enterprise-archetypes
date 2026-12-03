# Phase 6: Spring App Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A third Gradle module, `example-spring`: a small Spring Boot app whose JPA entities map to and from the
library's types at the edge and back three of the library's manager interfaces (`PartyManager`, `ProductCatalog`,
`OrderManager`), proving the design's "the library owns the types" (spec §5.1, §6). It replays the widget sale from
the terminal story against an H2 database and shows that what comes back out equals what went in.

**Architecture:** The library is untouched: no annotations, no new dependencies, no `open`ing of packages. The app
has, per archetype, an `…Entity` class (mutable, JPA-annotated, persistence shape only), a `…Mapper` (pure functions
library type ⇄ entity, no Spring), a Spring Data repository and a `Jpa…Manager` implementing the library interface.
Where the library's shape is deeply nested or a sealed family (an order's event trail, a price's `RuleSet`), the
entity stores it as a JSON column written by a hand-written mapper in the app, not as a table per subtype.

**Tech Stack:** Java 25, Gradle (existing build), Spring Boot 4.2.0 (latest stable on 2026-12-02; Spring Data JPA,
Hibernate, H2), the Spring dependency-management plugin 1.1.7, Jackson as Boot provides it, JUnit Jupiter, AssertJ.

**Spec:** `docs/superpowers/specs/2026-10-26-archetypes-design.md` (§1, §2 anti-goals, §5.1 managers, §6 Spring app,
§8 three modules, §10 left to the builder).

## Scope

- **In:** Party (Person and Organization with names, addresses, registered identifiers), ProductType with prices
  (including rule preconditions) and the catalog's entries, Order with its lines, charges, taxes, parties and event
  trail. These are the types the spec names for the app (§6) and the ones the widget sale touches.
- **Out, later if wanted:** PartyRelationship, CRM, Inventory (their managers stay in memory in the runner);
  Money's currency converter; web endpoints and the H2 console; schema migrations (Flyway); any production concern
  (security, pooling, profiles).

## Global Constraints

- The library (`archetypes`) gains **no** dependency, annotation or code change. If a mapping needs something the
  library can't give (e.g. a missing accessor), stop and raise it rather than changing the library in this phase.
- `example-spring` depends on `:archetypes` as a project dependency, as `example-terminal` does.
- Entities live in `dev.archetypes.example.spring.<archetype>`; they never escape a `Jpa…Manager`: every public
  method takes and returns library types.
- Mappers are plain static functions with unit tests that need no Spring context.
- Round-trip tests (`@DataJpaTest`) save, flush, **clear the persistence context**, reload, and compare with the
  library's own `equals` *and* field by field (since identity-equal types compare only identifiers).
- Spring Boot configuration stays minimal: `application.properties` with H2 in-memory, `ddl-auto=create-drop`,
  `open-in-view=false`.
- **Git:** branch `phase-6-spring-app` off `main` once Phase 5 is merged. **Never commit** unless the user asks in
  that moment. Each task ends at a checkpoint.

## Decisions this plan makes (Claude's calls; spec §10 leaves them to the builder)

1. **Show behaviour through a startup runner, not endpoints.** A `CommandLineRunner` tells the widget sale through
   the JPA-backed managers and prints numbered lines like the terminal story. No web starter, so no H2 console;
   the round-trip tests are the real proof. Endpoints can come later.
2. **Currencies are stored by alphabetic code** and resolved through a small `CurrencyRegistry` bean in the app
   (GBP, EUR, USD to start). The library's `Currency` carries symbols and locales that don't belong in every row.
   An unknown code on read is an error, not a guess.
3. **Value collections are element collections; nested sealed shapes are JSON.** Names, addresses and registered
   identifiers → `@ElementCollection` tables with a discriminator column for the address kind. A price's `RuleSet`
   and an order's `List<OrderEvent>` → one JSON column each, written and read by hand-written Jackson code in the
   app (a `JsonNode` per type, a `"type"` field for each sealed subtype). No Jackson annotations or mix-ins on
   library types, so a library change shows up as a compile error in the mapper, not a silent field drop.
4. **Identity-equal types are keyed by their identifier.** `PartyEntity`, `ProductTypeEntity` and `OrderEntity` use
   the library identifier string as the primary key. Re-saving a type replaces the row, matching the in-memory
   managers' "a new version replaces the old" behaviour.
5. **Orders keep lines relational, the trail as JSON.** Lines and charges are child tables (so the manager's
   finders can query by party and date in SQL); the event trail is one ordered JSON array. Status and the derived
   counts are recomputed by the library on load, never stored (§9.12's derived status survives persistence).
6. **Managers behave exactly like the in-memory ones.** The same exceptions for the same misuse. Each `Jpa…Manager`
   test class runs the cases of the matching in-memory manager's test that apply, rewritten against the JPA
   implementation (the library's tests aren't published as fixtures, and doing so would change the library).

## As built (2026-12-02)

- Extra classes JPA needed: name, registered-identifier, feature, party-summary and delivery-receiver embeddables; a
  JSON string-list converter (JPA can't nest a collection inside an element collection); taxes stored as JSON.
- A `retired_party_identifier` table keeps the in-memory rule that a deleted party's identifier is never reused; a
  stored lower-case name list lets the party name finder run in SQL; a `seq` column keeps insertion order.
- Column amounts are `DECIMAL(38,16)` and read back with trailing zeros stripped (equal by value); amounts in JSON
  keep their scale. A signature carrying a host-specific `PartyAuthentication` is refused on save.
- `saveDraft` replaces the draft's kind and creation date too (found in review).
- Each application context gets its own H2 database (`${random.uuid}` in the URL); sharing one made a test wait
  12 minutes on another context's locks.
- Known gaps, documented on the managers: SQL name matching can differ from `equalsIgnoreCase` for a few Unicode
  names; the `seq` counter assumes one writer, as the in-memory managers do.

## Review Focus

1. **Lossless round trips:** every field of every type in scope survives save → clear → load, including nullable
   ones, `BigDecimal` scale-insensitive amounts, `Instant` precision (H2 keeps nanoseconds only if the column says
   so: use `TIMESTAMP(9) WITH TIME ZONE`), list order and set contents.
2. **Order trail integrity:** an order reloaded after open, amend, despatch, payment and close reports the same
   status, counts, total and balance; a refused event leaves the stored order unchanged.
3. **No library leakage:** `./gradlew :archetypes:dependencies` is unchanged and nothing under `archetypes/` changed.
4. **Manager parity:** the same misuse raises the same exception type as the in-memory manager.

---

### Task 1: Module and build

**Files:**
- Modify: `settings.gradle.kts` (include `example-spring`)
- Create: `example-spring/build.gradle.kts`, `example-spring/src/main/java/dev/archetypes/example/spring/ArchetypesApplication.java`,
  `example-spring/src/main/resources/application.properties`,
  `example-spring/src/test/java/dev/archetypes/example/spring/ArchetypesApplicationTest.java`

- [x] **Step 1:** Write a context-loads test.
- [x] **Step 2:** `./gradlew :example-spring:test` → FAIL (no module).
- [x] **Step 3:** Add the module: Spring Boot plugin 4.2.0, dependency-management 1.1.7, Java 25 toolchain,
  `spring-boot-starter-data-jpa`, `runtimeOnly h2`, `spring-boot-starter-test`; the application class; properties per
  Global Constraints. Disable the plain `jar` task's conflict as Boot needs.
- [x] **Step 4:** `./gradlew build` → PASS; `./gradlew :archetypes:dependencies` unchanged.
- [x] **Step 5: Checkpoint.**

### Task 2: Parties

**Files:**
- Create: `example-spring/src/main/java/dev/archetypes/example/spring/party/{PartyEntity,AddressEmbeddable,PartyMapper,PartyRepository,JpaPartyManager}.java`
- Test: `…/party/{PartyMapperTest,JpaPartyManagerTest}.java`

- [x] **Step 1: Write the failing tests**
  - `PartyMapperTest`: Person and Organization, each with every address kind, a registered identifier and nullable
    fields both set and unset → entity → back equals the original field by field
  - `JpaPartyManagerTest` (`@DataJpaTest` + `@Import(JpaPartyManager.class)`): add, clear, find by identifier; the
    same identifier twice and unknown lookups behave as `InMemoryPartyManager` does; the finders by name
- [x] **Step 2:** FAIL. **Step 3:** Implement (Decisions 3–4, 6). **Step 4:** PASS. **Step 5: Checkpoint.**

### Task 3: Currencies, prices and the product catalog

**Files:**
- Create: `…/money/CurrencyRegistry.java`, `…/rule/RuleSetJson.java`,
  `…/product/{ProductTypeEntity,PriceEmbeddable,CatalogEntryEntity,ProductMapper,ProductTypeRepository,CatalogEntryRepository,JpaProductCatalog}.java`
- Test: `…/money/CurrencyRegistryTest.java`, `…/rule/RuleSetJsonTest.java`, `…/product/{ProductMapperTest,JpaProductCatalogTest}.java`

- [x] **Step 1: Write the failing tests**
  - `CurrencyRegistryTest`: GBP resolves to the same `Currency` the story builds; an unknown code → `NoSuchElementException`
  - `RuleSetJsonTest`: the volume-discount rule set (variables, operators, a rule override with signatures) → JSON →
    back is `equals`, and still evaluates the same against a context
  - `ProductMapperTest`: the Karlanda sofa type (features, list price, volume price with preconditions and a
    validity) round-trips
  - `JpaProductCatalogTest`: the `ProductCatalogTest` cases from 5b against the JPA catalog (entry per type, shared
    entry, unique catalog identifiers, removal deletes an emptied entry, finders, re-add replaces the version)
- [x] **Step 2:** FAIL. **Step 3:** Implement (Decisions 2–4, 6). **Step 4:** PASS. **Step 5: Checkpoint.**

### Task 4: Orders

**Files:**
- Create: `…/order/{OrderEntity,OrderLineEntity,ChargeLineEmbeddable,OrderEventsJson,OrderMapper,OrderRepository,JpaOrderManager}.java`
- Test: `…/order/{OrderEventsJsonTest,OrderMapperTest,JpaOrderManagerTest}.java`

- [x] **Step 1: Write the failing tests**
  - `OrderEventsJsonTest`: one of every `OrderEvent` subtype, with authorizations, returned and rejected items and
    a card payment, → JSON → back is `equals`
  - `OrderMapperTest`: a sales order taken through open, a line amendment, despatch with a rejection, invoice,
    payment, refund and close round-trips; status, `numberOutstanding`, `total`, `amountPaid`, `balance` unchanged
  - `JpaOrderManagerTest`: the `OrderManagerTest` cases from 5c against the JPA manager — finders by identifier,
    party role (receivers included) and creation date in SQL; `process` stores the new version and a refused event
    leaves the stored one unchanged; only a draft can be removed or saved as a draft
- [x] **Step 2:** FAIL. **Step 3:** Implement (Decisions 3–6). **Step 4:** PASS. **Step 5: Checkpoint.**

### Task 5: The startup runner and roadmap

**Files:**
- Create: `…/WidgetSaleRunner.java`; Test: `…/WidgetSaleRunnerTest.java`
- Modify: `ROADMAP.md`

- [x] **Step 1:** A `@SpringBootTest` with output capture expecting, in order:
  `"1. Saved Acme Ltd and Bob Jones"`, `"2. Catalog lists Widget (WIDGET-1): £2.50 each, or £2.25 each for 10 or more"`,
  `"3. Sales order for Bob Jones opened: 12 x Widget at £2.25 + VAT 17.5% = £31.73"`,
  `"4. Reloaded order: closed, 0 outstanding, balance £0.00"`.
- [x] **Step 2:** FAIL.
- [x] **Step 3:** The runner saves the parties and widget type through the JPA managers, builds and processes the
  order through `JpaOrderManager` (open, despatch, card payment, close), then reads it back with
  `findOrder` and prints the reloaded state. Conditional on a property so tests other than this one don't run it.
- [x] **Step 4:** `./gradlew build` → PASS; `./gradlew :example-spring:bootRun` prints the lines.
- [x] **Step 5:** `ROADMAP.md`: tick the Spring app with this plan's path; list the out-of-scope items as extras;
  set *Last updated*.
- [x] **Step 6: Checkpoint.**
