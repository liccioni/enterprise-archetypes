# Phase 11: Roles and responsibilities Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add Responsibilities (§5.8) and Capabilities (§5.9) to the library and showcase them, with roles and relationships, through the Spring app's storage, API, demo page and a Cucumber journey.

**Architecture:** Library records and `PartyRelationshipManager` methods first (in-memory implementation and tests), then the JPA implementation behind Flyway V7, then REST controllers over the manager, then seed data, the page's Roles section and the journey.

**Tech Stack:** Java 25, Gradle 9.9 (Kotlin DSL), JUnit 6 + AssertJ + jqwik, Spring Boot 4.2 (Jackson 3 `tools.jackson`), Flyway, H2, Cucumber 8.

**Spec:** `docs/superpowers/specs/2026-12-23-roles-and-responsibilities-design.md`

**GitHub:** milestone "Phase 11: Roles and responsibilities"; one issue per task below (titles match).

## Global Constraints

- Coverage floors stay: library 0.99/0.99, Spring app 0.99/0.98; e2e floor may rise, never fall. Never lower one.
- Library stays framework-free; constructors validate (`Preconditions`, `Objects.requireNonNull`), no silent defaults.
- Rule violations: `RuleViolationException("§5.7", …)` for roles/relationships, `"§5.8"` for responsibilities.
- Missing fact while evaluating a rule → `MissingFactException` (subclass of `NoSuchElementException`) → HTTP 409.
- Unknown party, role, type or responsibility → 404; bad input → 400; rule violation or unassessable → 409.
- Commit messages use Conventional Commits (`feat:`, `test:`, `docs:`). **Commit only when the user asks**; the
  commit steps below mark where a commit belongs, not permission to make it.
- Every task ends with `./gradlew build` green, except Task 4 (interface changes) which is green from Task 5 on;
  Task 4 runs `./gradlew :archetypes:build`.
- Don't copy the book's text into code or docs; cite sections (§5.8, §5.9).

## Review Focus

1. A role type redefined with the same name but a changed responsibility → refused (IllegalArgumentException / 400), in memory and after a JPA round trip (Task 4, Task 5).
2. Assigning a role whose mandatory responsibility's requirements fail → no role and no responsibilities stored (Task 4, Task 5).
3. Assigning the same optional responsibility twice to one role → refused 400, not a duplicate row (Task 4, Task 7).
4. Capabilities JSON with an unsupported value (string, array, null) → 400 naming the fact (Task 7).
5. Relationship facts when client and supplier both record the same fact → supplier's value wins, no exception (Task 4).

---

### Task 1: MissingFactException

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/rule/MissingFactException.java`
- Modify: `archetypes/src/main/java/dev/archetypes/rule/Rule.java:81-91` (`fact(...)`)
- Test: `archetypes/src/test/java/dev/archetypes/rule/MissingFactExceptionTest.java`

**Interfaces:**
- Produces: `public final class MissingFactException extends NoSuchElementException` with `public MissingFactException(String contextName, String factName)` and `public String factName()`. Message stays `"context <ctx> has no fact named <fact>"`.

- [x] **Step 1: Write the failing test** `aRuleNamingAnAbsentFactThrowsMissingFact`: `RuleParser.parse("adult", "age >= 18").evaluate(RuleContext.named("alice"))` throws `MissingFactException` with `factName()` `"age"`, is an instance of `NoSuchElementException`, message `"context alice has no fact named age"`. Same through `RuleSet.of("r", rule).evaluate(...)`.
- [x] **Step 2: Run** `./gradlew :archetypes:test --tests '*MissingFactExceptionTest'`. Expected: FAIL (class missing).
- [x] **Step 3: Implement** the class; `Rule.fact` throws it instead of `NoSuchElementException`. Update the `@throws` Javadoc in `Rule`, `RuleSet`, `ActivityRule` to name it.
- [x] **Step 4: Run** `./gradlew :archetypes:build`. Expected: PASS, coverage floors met.
- [x] **Step 5: Commit** `feat: name the missing fact when a rule can't be evaluated`

### Task 2: Responsibility and role types that carry them

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/partyrelationship/Responsibility.java`
- Modify: `archetypes/src/main/java/dev/archetypes/partyrelationship/PartyRoleType.java`
- Test: `archetypes/src/test/java/dev/archetypes/partyrelationship/ResponsibilityTest.java`, `PartyRoleTypeTest.java`

**Interfaces:**
- Produces:
  - `public record Responsibility(String name, String description, RuleSet conditionsOfSatisfaction, RuleSet requirementsForResponsibility)`; `public Responsibility(String name, String description)` (both rule sets null); `public boolean isSatisfiedBy(RuleContext outcome)`.
  - `PartyRoleType(String name, String description, Set<PartyRoleConstraint> constraints, RuleSet requirementsForRole, Set<Responsibility> mandatoryResponsibilities, Set<Responsibility> optionalResponsibilities)` (canonical); existing 3- and 4-arg constructors pass empty sets. `public Optional<Responsibility> findResponsibility(String name)`; `public boolean isMandatory(String name)`.

- [x] **Step 1: Write failing tests**
  - `Responsibility`: blank name → `IllegalArgumentException`; blank description → `IllegalArgumentException`; null description allowed; `isSatisfiedBy` with conditions `timesheetsLate = 0` → true for `withVariable("timesheetsLate", ZERO)`, false for `ONE`; no conditions → `IllegalStateException` whose message contains `"can't be assessed"`; null outcome → `NullPointerException`; two responsibilities with the same name but different conditions are not equal.
  - `PartyRoleType`: mandatory/optional sets copied (mutating the source doesn't change the type); a name in both sets → `IllegalArgumentException` naming it; two responsibilities with the same name in one set → `IllegalArgumentException`; `findResponsibility("Review juniors")` finds an optional one; `isMandatory("Keep timesheets")` true, `isMandatory("Review juniors")` false; the 4-arg constructor yields empty sets; two types differing only in one responsibility's conditions are not equal.
- [x] **Step 2: Run** `./gradlew :archetypes:test --tests '*ResponsibilityTest' --tests '*PartyRoleTypeTest'`. Expected: FAIL.
- [x] **Step 3: Implement** both. Record equality is the default (all fields).
- [x] **Step 4: Run** `./gradlew build`. Expected: PASS (Spring's mapper still uses the 4-arg constructor).
- [x] **Step 5: Commit** `feat: role types define mandatory and optional responsibilities (§5.8)`

### Task 3: AssignedResponsibility and Capabilities

**Files:**
- Create: `archetypes/src/main/java/dev/archetypes/partyrelationship/AssignedResponsibility.java`, `Capabilities.java`
- Test: `AssignedResponsibilityTest.java`, `CapabilitiesTest.java` (same test package)

**Interfaces:**
- Produces:
  - `public record AssignedResponsibility(Responsibility responsibility, PartyRoleIdentifier role, boolean mandatory, ValidityPeriod period, PartySignature assignedBy)`; `period` required (callers pass `ValidityPeriod.ALWAYS` for none); `assignedBy` nullable; `public String name()`, `public String description()` delegate to the responsibility.
  - `public record Capabilities(PartyIdentifier party, RuleContext facts)`; `public static Capabilities none(PartyIdentifier party)` → facts `RuleContext.named("capabilities of " + party.value())` with no elements (use the identifier's existing accessor).

- [x] **Step 1: Write failing tests**: nulls rejected (responsibility, role, period; party, facts); `name()`/`description()` come from the responsibility; `Capabilities.none(p).facts().elements()` is empty.
- [x] **Step 2: Run** the two tests. Expected: FAIL.
- [x] **Step 3: Implement** both records.
- [x] **Step 4: Run** `./gradlew :archetypes:build`. Expected: PASS.
- [x] **Step 5: Commit** `feat: assigned responsibilities and party capabilities (§5.8, §5.9)`

### Task 4: The manager assigns, checks and lists responsibilities (in memory)

**Files:**
- Modify: `archetypes/src/main/java/dev/archetypes/partyrelationship/PartyRelationshipManager.java`, `InMemoryPartyRelationshipManager.java`
- Test: `archetypes/src/test/java/dev/archetypes/partyrelationship/InMemoryPartyRelationshipManagerTest.java`, `RequirementsTest.java`, new `ResponsibilitiesTest.java`; extend `Fixtures.java` with `employee()` (PERSON, requires `age >= 18`, mandatory "Keep timesheets" satisfied when `timesheetsLate = 0`, optional "Review juniors" requiring `seniority >= 3`, satisfied when `reviewsDone >= 4`) and `employer()` (ORGANIZATION), relationship type `employment()` (Employer client, Employee supplier).

**Interfaces:**
- Consumes: Tasks 1–3.
- Produces (on `PartyRelationshipManager`):
  - `PartyRoleType defineRoleType(PartyRoleType type)`; `Optional<PartyRoleType> findRoleType(String name)`; `PartyRelationshipType defineRelationshipType(PartyRelationshipType type)`; `Optional<PartyRelationshipType> findRelationshipType(String name)`. Defining an equal type again returns it; a different one under the same name → `IllegalArgumentException` (same rule as `assignRole` today, sharing its check).
  - `void recordCapabilities(Capabilities capabilities)` (party must be known: `NoSuchElementException`); `Capabilities capabilitiesOf(PartyIdentifier party)` (`Capabilities.none` when nothing recorded; unknown party → `NoSuchElementException`).
  - Default `assignRole(party, type)` now uses `capabilitiesOf(party).facts()`; default `formRelationship(client, supplier, type)` uses the client's party's facts merged with the supplier's (supplier wins on a name clash; merge helper private to the manager). Explicit-facts overloads unchanged.
  - `assignRole(party, type, facts)` additionally assigns every mandatory responsibility (`mandatory = true`, `ValidityPeriod.ALWAYS`, no signature), checking each one's requirements against `facts` first; any failure → `RuleViolationException("§5.8", "<type> responsibility <name> requirements not met: <ruleset>")` and nothing stored.
  - `AssignedResponsibility assignResponsibility(PartyRoleIdentifier role, String name, ValidityPeriod period, PartySignature assignedBy, RuleContext facts)`; default overload without `facts` uses the role's party's capabilities. Unknown role → `NoSuchElementException`; name not among the type's optional responsibilities → `RuleViolationException("§5.8", …)` (mandatory names included: they come with the role); already assigned to that role → `IllegalArgumentException`; requirements unmet → `RuleViolationException("§5.8", …)`.
  - `List<AssignedResponsibility> responsibilitiesOf(PartyRoleIdentifier role)`: mandatory first (type order is a set, so sort mandatory by name), then optional in assignment order. Unknown role → `NoSuchElementException`.
  - `boolean assess(PartyRoleIdentifier role, String responsibilityName, RuleContext outcome)`: the assigned responsibility's `isSatisfiedBy(outcome)`; not assigned → `NoSuchElementException`.

- [x] **Step 1: Write failing tests** in `ResponsibilitiesTest` (with recorded capabilities age 34, seniority 5 for Alice unless stated):
  - `aRoleComesWithItsMandatoryResponsibilities`: `assignRole(alice, employee())` → `responsibilitiesOf(role)` has one item, name `"Keep timesheets"`, `mandatory()` true.
  - `anUnderAgePartyGetsNoRole`: capabilities age 16 → `RuleViolationException` with message starting `"§5.7"`; `rolesOf(alice)` empty.
  - `noRecordedAgeMeansTheRequirementCantBeChecked`: no capabilities → `MissingFactException` factName `"age"`.
  - `aFailingMandatoryRequirementLeavesNoRole`: a type whose mandatory responsibility requires `seniority >= 10` → `RuleViolationException` starting `"§5.8"`; `rolesOf(alice)` empty.
  - `anOptionalResponsibilityIsAssignedWhenItsRequirementsAreMet`: assign "Review juniors" with period `ValidityPeriod.from(t)` and a signature by Acme → listed second, `mandatory()` false, period and signer kept.
  - `refusedWhenRequirementsUnmet` (seniority 2 → §5.8), `refusedWhenTheTypeDoesNotDefineIt` ("Fly planes" → §5.8), `refusedForAMandatoryName` (§5.8), `refusedTwice` (`IllegalArgumentException`), `unknownRole` (`NoSuchElementException`).
  - `explicitFactsIgnoreRecordedCapabilities`: recorded age 16, explicit facts age 40 → role assigned.
  - `assessSatisfiedAndNot`: `reviewsDone` 4 → true, 3 → false; unassigned name → `NoSuchElementException`.
  - In `InMemoryPartyRelationshipManagerTest`: define/find role and relationship types; redefining with a changed responsibility → `IllegalArgumentException`; `recordCapabilities` for an unknown party → `NoSuchElementException`; `capabilitiesOf` default empty; recording twice replaces.
  - In `RequirementsTest`: relationship requirement `trust >= 3` met with client trust 1, supplier trust 5 (supplier wins); existing tests unchanged.
- [x] **Step 2: Run** `./gradlew :archetypes:test`. Expected: new tests FAIL, old pass.
- [x] **Step 3: Implement** the interface additions and the in-memory manager (maps keyed by party id for capabilities, by role id for assigned responsibilities, by name for types). Javadoc every new method with its section and throws.
- [x] **Step 4: Run** `./gradlew :archetypes:build`. Expected: PASS at 99/99. (`example-spring` won't compile until Task 5.)
- [x] **Step 5: Commit** `feat: the party relationship manager assigns and assesses responsibilities (§5.8, §5.9)`

### Task 5: JPA storage (Flyway V7)

**Files:**
- Create: `example-spring/src/main/resources/db/migration/V7__responsibilities_and_capabilities.sql`; in `example-spring/.../partyrelationship/`: `ResponsibilityEmbeddable.java`, `PartyCapabilitiesEntity.java` + `PartyCapabilitiesRepository.java`, `AssignedResponsibilityEntity.java` + `AssignedResponsibilityRepository.java`
- Modify: `PartyRoleTypeEntity.java` (element collection of responsibilities), `PartyRelationshipMapper.java`, `JpaPartyRelationshipManager.java`
- Test: `JpaPartyRelationshipManagerTest.java`, `PartyRelationshipMapperTest.java`, `RelationshipFixtures.java`

**Interfaces:**
- Consumes: Task 4's manager methods (implement all of them).
- Tables (constraint naming as V2: `pk_`, `fk_<table>_<parent>`, `uq_`):
  - `party_role_type_responsibility(role_type_name, name, description, mandatory boolean, conditions clob, requirements clob)`, `uq` on (role_type_name, name), fk to `party_role_type`.
  - `party_capabilities(party_id varchar(100) pk, facts clob not null)` — facts via `RuleContextJson`.
  - `assigned_responsibility(seq bigint pk, role_id fk party_role, name, mandatory, valid_from, valid_to, signer_party_id, signed_at, signer_reason)`, `uq` on (role_id, name). The responsibility itself is read back from the role's type by name.
  - Type registry: `defineRoleType` / `defineRelationshipType` save into the existing `party_role_type` / `party_relationship_type` tables.

- [x] **Step 1: Write failing tests** mirroring Task 4's `ResponsibilitiesTest` cases against `JpaPartyRelationshipManager` (same names, `@SpringBootTest` style of the existing test), plus: a role type with responsibilities survives save → `findRoleType` equal to the original (conditions and requirements included); redefining it with a changed conditions rule → `IllegalArgumentException` after a fresh read; failing mandatory requirement leaves 0 rows in `party_role` and `assigned_responsibility`.
- [x] **Step 2: Run** `./gradlew :example-spring:test --tests '*JpaPartyRelationshipManagerTest'`. Expected: FAIL / compile error until implemented.
- [x] **Step 3: Implement** V7, entities, mapper and manager methods (transactional like the existing ones).
- [x] **Step 4: Run** `./gradlew build`. Expected: PASS, Spring app 0.99/0.98.
- [x] **Step 5: Commit** `feat: store responsibilities and capabilities with JPA (Flyway V7)`

### Task 6: API for role and relationship types, and error mapping

**Files:**
- Create: `example-spring/.../web/RoleTypeController.java`, `NewRoleType.java`, `RoleTypeView.java`, `RelationshipTypeController.java`, `NewRelationshipType.java`, `RelationshipTypeView.java`
- Modify: `example-spring/.../web/ApiErrors.java`
- Test: `example-spring/.../web/RoleTypeApiTest.java`, `ApiErrorsTest` cases if one exists (else in `RoleTypeApiTest`)

**Interfaces:**
- Produces:
  - `POST /api/role-types` body `{"name","description","playedBy":["PERSON"|"ORGANIZATION"],"requirements":{"name","condition"}|null,"mandatory":[R],"optional":[R]}` where `R = {"name","description","conditions":{"name","condition"}|null,"requirements":{"name","condition"}|null}`; conditions parsed with `RuleParser.parse` into a one-rule `RuleSet` (as `NewProduct` does). 201 + `Location: /api/role-types/{name}`. The API is create-only: a name already defined (equal or not) → 409 `"role type X is already defined"`. `GET /api/role-types/{name}` → the view (rules rendered as `RuleSetJson` nodes, as products do); unknown → 404 `"no role type X"`.
  - `POST /api/relationship-types` `{"name","description","allowed":[{"client":"Employer","supplier":"Employee"}],"requirements":…}`; unknown role type name → 404 `"no role type X"`; duplicate → 409. `GET /api/relationship-types/{name}`.
  - `ApiErrors`: `MissingFactException` → 409 with detail `"rule can't be checked: no fact '<factName>'"`; `IllegalStateException` → 409; `NoSuchElementException` → 404 (more specific `MissingFactException` handler wins).
- [x] **Step 1: Write failing MockMvc tests**: create Employee with the fixture's responsibilities → 201, GET shows `/mandatory/0/name` `Keep timesheets`, `/optional/0/requirements/rules/0/name`; missing name → 400 `"name is required"`; bad condition `age >>` → 400 with the parser's `§12.16` message; duplicate → 409; relationship type naming unknown `"Pilot"` → 404 `"no role type Pilot"`.
- [x] **Step 2: Run** `./gradlew :example-spring:test --tests '*RoleTypeApiTest'`. Expected: FAIL.
- [x] **Step 3: Implement** controllers over `PartyRelationshipManager` (`defineRoleType`, `findRoleType`, …) and the handlers.
- [x] **Step 4: Run** `./gradlew build`. Expected: PASS.
- [x] **Step 5: Commit** `feat: define role and relationship types over the API`

### Task 7: API for capabilities, roles, relationships and responsibilities

**Files:**
- Create: `example-spring/.../web/RoleController.java` (`/api/roles/**` and `/api/relationships`), `PartyRolesController.java` (`/api/parties/{id}/roles`, `/api/parties/{id}/capabilities`), `Facts.java` (JSON object ⇄ `RuleContext`), `RoleView.java`, `AssignedResponsibilityView.java`, `NewResponsibilityAssignment.java`
- Test: `example-spring/.../web/RolesApiTest.java`, `FactsTest.java`

**Interfaces:**
- Consumes: Task 4 manager methods; Task 6 handlers.
- Produces:
  - `Facts.fromJson(JsonNode object, String contextName) -> RuleContext`: number → `withVariable`, boolean → `withProposition`, string parseable as ISO instant → `withDateVariable`; anything else → `IllegalArgumentException("fact <name> must be a number, true/false or an ISO date-time")`. `Facts.toJson(RuleContext) -> ObjectNode`.
  - `PUT /api/parties/{id}/capabilities` (object) → 200 with the stored facts; `GET` same shape; unknown party → 404.
  - `POST /api/parties/{id}/roles` `{"type":"Employee"}` → 201 `RoleView {id, party, type, responsibilities:[AssignedResponsibilityView], relationships:[{id, type, client, supplier}]}`; unknown type → 404; under age → 409 starting `"§5.7"`; no age → 409 `"rule can't be checked: no fact 'age'"`. `GET /api/parties/{id}/roles` → list.
  - `POST /api/relationships` `{"client":roleId,"supplier":roleId,"type":"Employment"}` → 201.
  - `POST /api/roles/{id}/responsibilities` `{"name","validFrom"?,"validTo"?,"signedBy"?: partyId,"reason"?}` → 201 `AssignedResponsibilityView {name, description, mandatory, validFrom, validTo, signedBy, signedAt, reason}` (`signedAt` = server now). `GET /api/roles/{id}/responsibilities`.
  - `POST /api/roles/{id}/responsibilities/{name}/assessment` (outcome object) → 200 `{"satisfied": bool}`.
- [x] **Step 1: Write failing tests**: the happy path (capabilities → role with "Keep timesheets" → relationship → assign "Review juniors" signed by Acme → assess `{"reviewsDone": 4}` true, `3` false); `FactsTest` for each JSON kind and a string `"x"`, array and null each → `IllegalArgumentException` naming the fact; duplicate assignment → 400; not defined by type → 409 `"§5.8"`; unknown role → 404.
- [x] **Step 2: Run** `./gradlew :example-spring:test --tests '*RolesApiTest' --tests '*FactsTest'`. Expected: FAIL.
- [x] **Step 3: Implement.**
- [x] **Step 4: Run** `./gradlew build`. Expected: PASS.
- [x] **Step 5: Commit** `feat: assign roles, capabilities and responsibilities over the API`

### Task 8: Seed data

**Files:**
- Create: `example-spring/.../EmploymentRunner.java` (same condition as `WidgetSaleRunner`: `archetypes.widget-sale.enabled=true`; ordered after it)
- Test: `example-spring/.../EmploymentRunnerTest.java`

**Interfaces:**
- Produces: role types Employer (ORGANIZATION) and Employee (as `Fixtures.employee()`), relationship type Employment; person "Alice Smith" (identifier `alice`, with a GeographicAddress so she can order) with capabilities age 34, seniority 5; Acme (from the widget sale) as Employer, Alice as Employee, Employment between them; "Review juniors" assigned to Alice's role, signed by Acme, reason "annual review".
- [x] **Step 1: Write failing test**: with the property on, Alice exists, has one Employee role with 2 responsibilities, and one Employment relationship.
- [x] **Step 2: Run** it. Expected: FAIL.
- [x] **Step 3: Implement** through `PartyManager` and `PartyRelationshipManager` (not the API).
- [x] **Step 4: Run** `./gradlew build`. Expected: PASS.
- [x] **Step 5: Commit** `feat: seed Alice as Acme's employee with responsibilities`

### Task 9: Roles section on the demo page

**Files:**
- Modify: `example-spring/src/main/resources/static/index.html` (inside `openParty(id)`), `example-spring/src/test/java/.../web/DemoPageTest.java` (expected paths `/api/role-types/`, `/roles`, `/capabilities`, `/responsibilities`, `/assessment`, `/api/relationships`)

**Interfaces:**
- Consumes: Task 7 endpoints.
- [x] **Step 1:** Extend `DemoPageTest`'s expected paths. Run it. Expected: FAIL.
- [x] **Step 2: Implement** a Roles section under the party: capabilities table with editable name/value rows and Save (PUT); each role with its responsibilities (mandatory marked "comes with the role", period, signer and reason) and relationships; "Give a role" (role type name input, default "Employee"); "Assign responsibility" per role (optional names from `GET /api/role-types/{type}`); "Assess" per responsibility (name/value rows → shows "Satisfied" or "Not satisfied"). Errors through the existing `attempt`/`say`.
- [x] **Step 3: Run** `node --check` on the extracted script and `./gradlew :example-spring:test --tests '*DemoPageTest'`. Expected: PASS.
- [x] **Step 4: Browser check** with `bootRun --args='--archetypes.widget-sale.enabled=true'`: open Alice, see two responsibilities, assess "Review juniors" with reviewsDone 4 → Satisfied; give Bob an Employee role without age → the 409 message shows. Restart `bootRun` after page edits.
- [x] **Step 5: Run** `./gradlew build`; **Commit** `feat: show roles, capabilities and responsibilities on the demo page`

### Task 10: Cucumber journey

**Files:**
- Create: `example-e2e/src/test/resources/features/journey/roles-and-responsibilities.feature`
- Modify: `example-e2e/src/test/java/dev/archetypes/e2e/ApiSteps.java` (add `@When("I PUT to {string} with:")`), root `build.gradle.kts` (raise the e2e floor to the new measured values, rounded down to 0.01)

- [x] **Step 1: Write the feature** over the API only, scenarios: define Employer/Employee/Employment; record Alice's capabilities; give Alice the Employee role (mandatory responsibility listed; `the database has 1 row in assigned_responsibility`); refused under age (409 `§5.7`); refused with no age recorded (409 naming `age`); assign "Review juniors" (201) and refused twice (400); refused "Fly planes" (409 `§5.8`); assess 4 → satisfied true, 3 → false; Employment between Acme and Alice (201).
- [x] **Step 2: Run** `./gradlew :example-e2e:test`. Expected: PASS (endpoints exist); if a step is missing, add it to `ApiSteps` only.
- [x] **Step 3:** Read the e2e JaCoCo report; raise the floor; `./gradlew build`. Expected: PASS.
- [x] **Step 4: Commit** `test: the roles and responsibilities journey over the API`

### Task 11: Close-out

**Files:**
- Modify: `ROADMAP.md` (Status line; new "Phase 11: Roles and responsibilities" section with ticked items and the new endpoints; remove responsibilities/capabilities from "unit-tested only"), this plan (tick steps).
- [x] **Step 1:** Update the docs; `./gradlew build`. Expected: PASS.
- [x] **Step 2: Commit** `docs: close out Phase 11`; PR titled `feat: roles and responsibilities (Phase 11)` when the user asks.
