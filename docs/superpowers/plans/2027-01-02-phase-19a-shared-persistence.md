# Phase 19a: Shared persistence module Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Move the storage and APIs of parties, relationships, roles, responsibilities, capabilities and saved rule
sets out of `example-spring` into a new module, `example-persistence`, without changing any behaviour of the shop.

**Architecture:** `example-persistence` is a plain Java library module that wires itself through Spring Boot
auto-configuration. It holds JPA entities and repositories, the JPA managers, its own Flyway migrations and the REST
controllers for the types it stores. `example-spring` depends on it and keeps the shop. The migrations are split into
one Flyway history per module, run in a fixed order by a small runner in `example-persistence`. 19b's `example-kitchen`
will plug into the same runner.

**Tech Stack:** Java 25, Spring Boot 4.2 (webmvc, data-jpa, flyway), H2, Gradle Kotlin DSL with
`java-test-fixtures`, JUnit 5 with AssertJ, JaCoCo.

**Issues:** #150–#153 (19a), #154 (19b), #155 (19c, deferred); scoping issue #36.

**Spec:** `docs/superpowers/specs/2027-01-02-kitchen-operations-design.md` (sections Modules, Storage, Testing,
Slices: 19a)

## Global Constraints

- This is a pure move. Every existing test in `example-spring`, `example-e2e` and `example-web` passes. The only
  edits allowed to existing tests are package, import, visibility and file-location changes, plus the history-table
  names in `SchemaMigrationTest`. An expected value changing is a bug in the move.
- URLs, JSON shapes and status codes of every API stay the same.
- New packages live under `dev.archetypes.example.persistence`, never under `dev.archetypes.example.spring`.
- `example-persistence` must not depend on `example-spring` in any configuration, test scope included.
- Coverage floors: add `"example-persistence" to (0.99 to 0.98)`. Don't lower `example-spring`'s `(0.99 to 0.98)` or
  `example-e2e`'s `(0.46 to 0.29)`. If moving code out of `example-spring` pushes its measured coverage below the floor,
  add tests; don't lower the floor.
- Commits use Conventional Commit types. This phase is `refactor:` (no release) except for docs (`docs:`). There is
  one PR for the whole of 19a, merged by rebase.
- Re-laying migrations is safe only because every database is in-memory H2 rebuilt on start
  (`spring.datasource.url=jdbc:h2:mem:…`). Say so in the PR description.

## Review Focus

1. **Start-up order:** the shop's migrations reference `party` by foreign key, so the shared history must run first,
   every time and in every test context. Task 1's `ModuleMigrationsTest` pins the order. Task 2's
   `SchemaMigrationTest` pins that all three named histories exist and none failed.
2. **Boot's own Flyway also running:** if Boot's `FlywayAutoConfiguration` still runs, it applies
   `db/migration` into `flyway_schema_history`, clashing with the shared history. Task 1 pins that Boot's Flyway is off
   by default.
3. **Error mapping drifting:** a shop controller's `IllegalArgumentException` must still be a 400 and a role
   controller's `NoSuchElementException` still a 404, with `ApiErrorsScopeTest`'s faulty controller still a 500. Task 3
   keeps those tests and adds one for a shop controller.
4. **A Spring context that only has the shared module:** a kitchen-only app will be exactly that. Task 4's
   `SharedOnlyApplicationTest` boots it and calls `/api/parties`.
5. **Test fixtures reaching across modules:** `PartyFixtures`, `RelationshipFixtures`, `FieldByField` and `Reloading`
   are used by shop tests too. Task 2 moves them to `example-persistence`'s `testFixtures`. A copy left behind would
   compile but drift.

---

## File map

| From (`example-spring/src/main/java/dev/archetypes/example/spring/…`) | To (`example-persistence/src/main/java/dev/archetypes/example/persistence/…`) |
|---|---|
| `persistence/*` (Json, LibraryJson, Columns, StringListConverter, Amounts) | `support/*` |
| `money/CurrencyRegistry.java` | `money/CurrencyRegistry.java` |
| `party/*` | `party/*` |
| `partyrelationship/*` | `partyrelationship/*` |
| `rule/*` | `rule/*` |
| `web/` party, role and rule APIs (Task 3 lists them) | `web/*` |

Tests move the same way, into `example-persistence/src/test/java/dev/archetypes/example/persistence/…`. Test helpers
used by both modules go to `example-persistence/src/testFixtures/java/dev/archetypes/example/persistence/…`.

Migrations (`example-spring/src/main/resources/db/migration` → two locations):

| Shared, `example-persistence/src/main/resources/db/shared` | Shop, `example-spring/src/main/resources/db/shop` |
|---|---|
| `V1__parties.sql`: the party tables from old V1 (`party`, `party_person_name`, `party_organization_name`, `party_known_name`, `party_address`, `party_registered_identifier`, `retired_party_identifier`) plus old V5's `alter table party` | `V1__baseline.sql`: old V1 without the party tables |
| `V2__party_relationship.sql`: old V2 as is | `V2__inventory.sql`: old V3 |
| `V3__responsibilities_and_capabilities.sql`: old V7 | `V3__crm.sql`: old V4 |
| `V4__saved_rule_sets.sql`: old V8 | `V4__service_inventory.sql`: old V6 |
| | `V5__serial_number_high_water.sql`: old V9 |
| | `V6__order_stock_request.sql`: old V10 |
| | `V7__order_stock_request_order.sql`: old V11 |
| | `V8__exchange_rates.sql`: old V12 |
| | `V9__units.sql`: old V13 |
| | `V10__exchange_rate_lock.sql`: old V14 |

`db/migration` is deleted. The shop's location is renamed to `db/shop` so nothing loads it by Boot's default.

---

### Task 1: The `example-persistence` module and the migration runner (#150)

**Files:**
- Modify: `settings.gradle.kts` (add `include("example-persistence")` after `archetypes`)
- Create: `example-persistence/build.gradle.kts`
- Modify: `build.gradle.kts` (coverage floor `"example-persistence" to (0.99 to 0.98)`)
- Create: `example-persistence/src/main/java/dev/archetypes/example/persistence/migration/ModuleMigrations.java`
- Create: `example-persistence/src/main/java/dev/archetypes/example/persistence/migration/ModuleMigrator.java`
- Create: `example-persistence/src/main/java/dev/archetypes/example/persistence/migration/FlywayOffByDefault.java`
- Create: `example-persistence/src/main/java/dev/archetypes/example/persistence/SharedPersistenceAutoConfiguration.java`
- Create: `example-persistence/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`
- Create: `example-persistence/src/main/resources/META-INF/spring.factories`
- Test: `example-persistence/src/test/java/dev/archetypes/example/persistence/migration/ModuleMigrationsTest.java`
- Test: `example-persistence/src/test/resources/db/test-first/V1__first.sql`, `db/test-second/V1__second.sql`

**Interfaces:**
- Produces: `public record ModuleMigrations(String name, String location, String historyTable, int order)`, where a
  lower `order` runs first and `name` is non-blank. Any module contributes one as a `@Bean`.
- Produces: `ModuleMigrator`, a bean that runs every `ModuleMigrations` bean in `order` (ties broken by `name`). For
  each it runs `Flyway.configure().dataSource(ds).locations(location).table(historyTable).load().migrate()`. The JPA
  `EntityManagerFactory` depends on it, through a subclass of Boot's `EntityManagerFactoryDependsOnPostProcessor`
  naming the migrator bean. Use the class's Boot 4 package.
- Produces: `SharedPersistenceAutoConfiguration` (`@AutoConfiguration`, listed in the imports file). It declares
  `ModuleMigrator` and the shared module's `ModuleMigrations("shared", "classpath:db/shared", "flyway_schema_history",
  0)`. Task 2 adds its `@EntityScan`/`@EnableJpaRepositories`/`@ComponentScan` for
  `dev.archetypes.example.persistence`.
- Produces: `FlywayOffByDefault`, an `EnvironmentPostProcessor` registered in `spring.factories`. It adds a
  lowest-precedence property source with `spring.flyway.enabled=false`, so Boot's single Flyway never runs and an app
  can still turn it on explicitly.

- [ ] **Step 1: Create the module build.** Plugins `java`, `java-library`, `java-test-fixtures` and
  `spring.dependency.management`; Boot's BOM via `libs.spring.boot.bom`; Java toolchain 25. Dependencies:
  `api(project(":archetypes"))`; `api` for `spring-boot-starter-data-jpa`, `spring-boot-starter-flyway`,
  `spring-boot-starter-webmvc` and `spring-boot-starter-jackson`; `runtimeOnly("com.h2database:h2")`; the same test
  starters `example-spring` uses (`spring-boot-starter-test`, `spring-boot-starter-data-jpa-test`,
  `spring-boot-starter-webmvc-test`). No Boot plugin: this module makes no executable jar.
- [ ] **Step 2: Write `ModuleMigrationsTest`.** It uses a test `@SpringBootApplication` nested config with two extra
  `ModuleMigrations` beans: `("second", "classpath:db/test-second", "second_history", 20)` and
  `("first", "classpath:db/test-first", "first_history", 10)`. `V1__first.sql` creates `first_table`;
  `V1__second.sql` creates `second_table (id int references first_table(id))`, which fails unless first ran first.
  Assertions:
  - `migrationsRunInOrder`: both history tables have one successful row, and `first_history`'s `installed_on` is not
    after `second_history`'s.
  - `bootsOwnFlywayIsOff`: the context has no bean of type `org.flywaydb.core.Flyway` and
    `spring.flyway.enabled` is `"false"`.
  - `sharedHistoryRunsFirst`: `flyway_schema_history` exists (with zero migrations until Task 2).
  - `aBlankNameIsRefused`: `new ModuleMigrations(" ", "classpath:x", "t", 0)` throws `IllegalArgumentException`.
- [ ] **Step 3: Run it to see it fail.** Run `./gradlew :example-persistence:test --tests '*ModuleMigrationsTest'`.
  Expected: compile failure (no `ModuleMigrations`).
- [ ] **Step 4: Implement** `ModuleMigrations`, `ModuleMigrator`, `FlywayOffByDefault` and
  `SharedPersistenceAutoConfiguration`, plus the imports file and `spring.factories`. Give `db/shared` an empty
  placeholder so Flyway accepts the location (Flyway warns on an empty location but doesn't fail; if it fails,
  set `failOnMissingLocations(false)`).
- [ ] **Step 5: Run it to see it pass.** Same command. Expected: PASS.
- [ ] **Step 6: Commit.** `refactor: add example-persistence with one Flyway history per module`

### Task 2: Move the storage, its migrations and its tests (#151)

**Files:**
- Move (git mv, then fix packages): the `persistence`, `money/CurrencyRegistry`, `party`, `partyrelationship` and
  `rule` main and test files per the File map.
- Move to `example-persistence/src/testFixtures/java/dev/archetypes/example/persistence/`: `PartyFixtures`,
  `RelationshipFixtures`, `FieldByField` and `Reloading` (the last two go to package `…persistence.testing`).
- Create: `example-persistence/src/main/resources/db/shared/V1__parties.sql` … `V4__saved_rule_sets.sql`, per the
  migrations table.
- Move and renumber: the shop migrations into `example-spring/src/main/resources/db/shop/`, per the migrations table.
- Create: `example-spring/src/main/java/dev/archetypes/example/spring/ShopPersistence.java` (a `@Configuration`
  declaring `ModuleMigrations("shop", "classpath:db/shop", "shop_schema_history", 100)`)
- Modify: `example-spring/build.gradle.kts` (`implementation(project(":example-persistence"))`,
  `testImplementation(testFixtures(project(":example-persistence")))`)
- Modify: every shop class and test importing a moved class (the compiler lists them: crm, inventory, order, product
  and web)
- Modify: `example-spring/src/test/java/dev/archetypes/example/spring/schema/SchemaMigrationTest.java`
- Modify: `example-e2e/build.gradle.kts` (`testImplementation(project(":example-persistence"))` and add it to
  the `measured` project list)

**Interfaces:**
- Consumes: `ModuleMigrations`, `SharedPersistenceAutoConfiguration` (Task 1).
- Produces: `dev.archetypes.example.persistence.party.JpaPartyManager`,
  `…partyrelationship.JpaPartyRelationshipManager`, `…rule.SavedRuleSets`, `…rule.RuleSetJson`,
  `…rule.RuleContextJson`, `…support.Json`, `…support.LibraryJson`, `…money.CurrencyRegistry`, all `public` with the
  same methods as today. Classes that were package-private and are now used across modules become `public`; nothing
  else changes visibility.
- Produces: `SharedPersistenceAutoConfiguration` now carries `@AutoConfigurationPackage(basePackages =
  "dev.archetypes.example.persistence")` (so `@EntityScan` and repositories are found alongside the app's own) and
  `@ComponentScan("dev.archetypes.example.persistence")`, excluding the `migration` package it already declares.

- [ ] **Step 1: Update `SchemaMigrationTest` first.**
  - `flywayAppliedTheBaseline` reads `shop_schema_history` and still expects `"1 baseline"`. A new
    `sharedHistoryStartsWithParties` expects `"1 parties"` first in `flyway_schema_history`.
  - `flywayAppliedEveryMigrationAndNoneFailed` runs per pair (`db/shared` ↔ `flyway_schema_history`, `db/shop` ↔
    `shop_schema_history`).
  - `theMigrationsCreateEveryTableTheEntitiesUse` keeps its expected table list unchanged, plus the two new history
    tables.
- [ ] **Step 2: Run it to see it fail.** Run `./gradlew :example-spring:test --tests '*SchemaMigrationTest'`.
  Expected: FAIL (no `shop_schema_history`).
- [ ] **Step 3: Split the migrations** per the table. Copy statements verbatim; only the file they're in changes.
- [ ] **Step 4: Move the classes, tests and fixtures** with `git mv` so history follows, then fix packages and
  imports until `./gradlew compileJava compileTestJava` is clean.
- [ ] **Step 5: Run the module suites.** Run `./gradlew :example-persistence:test :example-spring:test`.
  Expected: PASS, including the moved `JpaPartyManagerTest`, `JpaPartyRelationshipManagerTest`, `SavedRuleSetsTest`
  and `SchemaMigrationTest`.
- [ ] **Step 6: Commit.** `refactor: move party, role and rule storage into example-persistence`

### Task 3: Move the party, role and rule APIs (#152)

**Files:**
- Move to `example-persistence/src/main/java/dev/archetypes/example/persistence/web/`: `PartyController`,
  `PartyRolesController`, `RoleController`, `RoleTypeController`, `RelationshipTypeController`, `RuleController`,
  `RuleSetController`, `RoleApiErrors`, `RuleApiErrors`, `ApiErrors`, `AddressView`, `AssignedResponsibilityView`,
  `PartyRowView`, `PartyView`, `RelationshipTypeView`, `RoleSummaryView`, `RoleTypeView`, `RoleView`, `NewParty`,
  `NewRelationshipType`, `NewResponsibilityAssignment`, `NewRoleType`, `NewRuleText`, `Facts`, `RuleEvaluation`,
  `MoneyView`, `Requests`, and their tests (`PartyControllerTest`, `NewPartyTest`, `RolesApiTest`, `RoleTypeApiTest`,
  `RuleApiTest`, `RuleSetApiTest`, `FactsTest`, `MoneyViewTest`, `ApiErrorsScopeTest`, `ListApiTest` if it only lists
  parties, otherwise leave it)
- Create: `example-spring/src/main/java/dev/archetypes/example/spring/web/PartyOrdersController.java`
- Modify: `example-spring/src/main/java/dev/archetypes/example/spring/web/NewProduct.java` (takes over
  `Requests.ruleSet(NewProduct.NewRule, String)`)
- Test: `example-spring/src/test/java/dev/archetypes/example/spring/web/ShopApiErrorsTest.java`

**Interfaces:**
- Consumes: the moved storage (Task 2).
- Produces: `GET /api/parties/{id}/orders?role=` is served by `PartyOrdersController` in the shop, with the same
  response as today (`List<OrderView>`). `PartyController` loses that method and its `OrderManager` field.
- Produces: `static RuleSet NewProduct.ruleSet(NewProduct.NewRule rule, String field)` in the shop, same body as today's
  `Requests.ruleSet(NewProduct.NewRule, String)`. `Requests` keeps every other method, now `public`.
- Produces: `ApiErrors` is `public` with `@RestControllerAdvice(basePackages = "dev.archetypes.example")`. The same
  mapping as today then covers the shop's and, later, the kitchen's controllers. `RoleApiErrors` and `RuleApiErrors`
  keep their `assignableTypes` scopes.
- Produces: `MoneyView`, `AddressView`, `Facts`, `NewRuleText` and `Requests` are `public`, since shop web classes use
  them.

> **As built:** the `NewProduct.ruleSet(NewProduct.NewRule, …)` seam above was a plan defect. Only `NewRoleType` and
> `NewRelationshipType` called `Requests.ruleSet`, so they now take `NewRuleText` (the same `{name, condition}` JSON)
> and `Requests.ruleSet` takes `NewRuleText`; no `NewProduct.ruleSet` was added. The module compiles with
> `-parameters`, and a kitchen-only app needs `spring.mvc.problemdetails.enabled=true` for problem+json bodies.

- [ ] **Step 1: Write `ShopApiErrorsTest`.** `POST /api/orders` with an unknown party id is a 400 with
  `application/problem+json` (the status it gives today). `GET /api/parties/{id}/orders?role=BUYER` for the demo buyer
  lists its orders, the same as the existing assertion in `PartyControllerTest`; move that assertion here.
- [ ] **Step 2: Run it.** Run `./gradlew :example-spring:test --tests '*ShopApiErrorsTest'`. Expected: PASS before
  the move (it pins today's behaviour).
- [ ] **Step 3: Move the classes and tests,** add `PartyOrdersController` and move `ruleSet` into `NewProduct`.
- [ ] **Step 4: Run everything.** Run `./gradlew build`. Expected: PASS, including `ShopApiErrorsTest`,
  `ApiErrorsScopeTest`, `DemoPageTest`, example-web's tests and lint, the e2e suite and every coverage floor.
- [ ] **Step 5: Commit.** `refactor: move the party, role and rule APIs into example-persistence`

### Task 4: Prove the shared module stands alone; docs (#153)

**Files:**
- Test: `example-persistence/src/test/java/dev/archetypes/example/persistence/SharedOnlyApplicationTest.java`
- Test: `example-persistence/src/test/java/dev/archetypes/example/persistence/NoShopDependencyTest.java`
- Modify: `ROADMAP.md` (a "Phase 19a" section with checkboxes and the Status lines), `README.md` (module list, if it
  has one)

**Interfaces:**
- Consumes: everything above.

- [ ] **Step 1: Write `SharedOnlyApplicationTest`.** It's a `@SpringBootTest(webEnvironment = RANDOM_PORT)` over a
  nested `@SpringBootApplication` class in package `dev.archetypes.example.persistence.testapp`, with no other beans.
  - `startsWithOnlyTheSharedModule`: the context has `JpaPartyManager` and no bean whose class is in
    `dev.archetypes.example.spring`.
  - `servesParties`: `POST /api/parties` with a person, using the same request body `PartyControllerTest` uses to add
    one, is 201, and `GET /api/parties` lists it.
  - `ranOnlyTheSharedHistory`: `flyway_schema_history` exists and `shop_schema_history` doesn't.
- [ ] **Step 2: Write `NoShopDependencyTest`.** It scans the module's main and test classes, as compiled class files,
  and fails listing any class whose constant pool mentions `dev/archetypes/example/spring/`. Use ASM through
  Spring's repackaged `org.springframework.asm.ClassReader`, or a byte search for that string in each `.class` file.
- [ ] **Step 3: Run them.** Run `./gradlew :example-persistence:test`. Expected: PASS. If `startsWithOnlyTheSharedModule`
  fails because the module needs a bean only the shop declared, move that bean in (and say so in the PR).
- [ ] **Step 4: Update docs.**
  - ROADMAP: a "Phase 19a: Shared persistence" section with checkboxes for the four tasks and the spec and plan
    paths. Status says 19a is done and 19b is next.
  - README: list `example-persistence` among the modules.
- [ ] **Step 5: Full verification.** Run `./gradlew build`. Expected: BUILD SUCCESSFUL with all floors met. Then
  `./gradlew :example-spring:bootRun --args='--spring.profiles.active=dev'`; `GET /api/about` and `GET /api/parties`
  answer, and the back office at http://127.0.0.1:8080/ shows parties, roles and rules.
- [ ] **Step 6: Commit.** `docs: record Phase 19a in the roadmap`
