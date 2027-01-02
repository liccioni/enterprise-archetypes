# Roles and relationships page (#173) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Role types and relationship types come from database scripts, not Java. The back office can list and
define them and form relationships between two parties' roles, so the Party Relationship archetype (§5.6–5.8) can be
shown end to end.

**Architecture:** Each module seeds the types it relies on with a versioned Flyway script in its own history: the
shop's in `db/shop`, the kitchen's in `db/kitchen`. Java keeps only the type *names* it looks up, and never a
definition. The shared module (`example-persistence`) gains list endpoints. The page lives in `example-web/src/roles/`.

**Tech Stack:** Java 25, Spring Boot 4.2, Flyway, H2, React 19, Mantine 9, react-query, vitest with msw, Cucumber.

**Decisions (the user's, 2027-01-02):**
- "Nothing should be hardcoded; all the initial data starts from database scripts." For #173 this covers the role and
  relationship type definitions.
- Moving the rest of the demo data (parties, products, orders, kitchen runs) is #184, not this plan.

**Issues:** #185–#188, one per task; umbrella #173.

## Global Constraints

- No `defineRoleType` / `defineRelationshipType` call, and no `new PartyRoleType(` / `new PartyRelationshipType(`, is
  left in any `src/main` of example-spring or example-kitchen. The only place a definition is built is the API request
  mapping, from user input.
  - Task 1 adds `NoTypeDefinitionsInCodeTest` (a source scan) to each of the two modules.
- Rule sets in the scripts are the JSON `RuleSetJson.toJson` produces. A test per module reads every seeded type
  through the manager and compares it with the expected definition, so a hand-edited script can't drift.
- Seed scripts are versioned migrations in the module's own history: they always run, in tests and e2e too. They are
  reference data, not demo data.
- The kitchen stays separable: its types are in `db/kitchen`, and `NoShopDependencyTest` still passes.
- Existing API URLs, JSON and status codes are unchanged. New endpoints are additions.
- Coverage floors are never lowered. Commits use Conventional Commits with the `Co-Authored-By` trailer.

## Review Focus

1. **A type the app seeds and a test or journey also defines:** `defineRoleType` accepts the identical definition and
   refuses a different one. Where an existing test or Cucumber journey defines `Employee` (or another seeded name)
   differently, the test changes to use the seeded type or its own distinct name. Task 1 lists each change in its
   report.
2. **An unknown role type in a relationship type's allowed pairs, or a relationship between roles the type doesn't
   allow:** these are 400s naming the problem, as today. Task 3's page shows the server's detail.
3. **Rule text with a syntax error on the page:** a 400 with the parser's message is shown next to the field, and
   the form is kept.

---

### Task 1: Role and relationship types from database scripts (#185)

**Files:**
- Create: `example-spring/src/main/resources/db/shop/V11__role_and_relationship_types.sql`. It holds every type
  `EmploymentRunner` and `CustomerServiceRunner` define today (`Employer`, `Employee`, `Employment`, and the customer
  service role types), with identical definitions.
- Create: `example-kitchen/src/main/resources/db/kitchen/V2__kitchen_types.sql`. It holds `Kitchen business`,
  `Kitchen site`, `Kitchen staff`, `Site of`, `Works at`, `Kitchen manager`, `Opening chef` and `Closing chef`,
  identical to `KitchenDirectory` and `KitchenRoleTypes` today.
- Modify: the runners, `KitchenDirectory` and `KitchenRoleTypes` no longer define types; they look them up by name.
  `KitchenRoleTypes` keeps only name constants, or is removed. The `defineTypes()` startup listener goes.
- Test: `SeededTypesTest` in each module (every seeded type, read back through the manager, equals the expected
  definition built in the test) and `NoTypeDefinitionsInCodeTest` in each module. Update `SchemaMigrationTest` and
  `KitchenSchemaTest` for the new versions.

- [ ] **Step 1:** Write the tests and see them fail.
- [ ] **Step 2:** Produce the JSON by calling `RuleSetJson.toJson` on the current definitions in a throwaway test,
  and write the scripts.
- [ ] **Step 3:** Remove the definitions from code.
- [ ] **Step 4:** Fix each test or journey that defined a seeded name differently (Review Focus 1).
- [ ] **Step 5:** Run `./gradlew build` and see it pass. Commit as `refactor: seed role and relationship types from
  database scripts`.

### Task 2: List endpoints (#186)

**Files:** `example-persistence/.../web/RoleTypeController.java`, `RelationshipTypeController.java`,
`PartyRolesController.java` (or `RoleController.java`), plus their API tests.

**Interfaces:**
- Produces `GET /api/role-types` → `List<RoleTypeView>`, the same view as `GET /api/role-types/{name}`, sorted by
  name.
- Produces `GET /api/relationship-types` → `List<RelationshipTypeView>`, sorted by name.
- Produces `GET /api/parties/{id}/relationships` → each relationship any of the party's roles is in:
  - `{id, type, client:{role, roleType, party, partyName}, supplier:{...}, validFrom, validTo}`;
  - newest first;
  - an unknown party is 404.
  - Use the library's `relationshipsOf(PartyRoleIdentifier)`. If it needs a store query it lacks, add it in
    example-persistence's JPA layer, not the library.

- [ ] Write the failing API tests, implement, and see them pass. Commit as `feat: list role types, relationship
  types and a party's relationships`.

### Task 3: Back-office page and party relationships card (#187)

**Files:**
- Create in `example-web/src/roles/`:
  - `RolesPage.tsx`;
  - `RoleTypeForm.tsx`;
  - `RelationshipTypeForm.tsx`;
  - `api.ts`;
  - their tests.
- Create `example-web/src/parties/RelationshipsCard.tsx` and its test.
- Modify:
  - `App.tsx`: add the route `roles`;
  - `Shell.tsx`: add the nav entry "Roles", after Parties;
  - `PartyPage.tsx`: add the card.

**Interfaces:**
- `RolesPage` has two tables.
  - Role types show their name, who may play them, requirements (rule text), and mandatory and optional
    responsibilities with their conditions and requirements.
  - Relationship types show their name, allowed client → supplier pairs, and requirements.
  - Each table has a "Define" form.
  - The rule inputs take infix text, as the Rules and Products pages do. Reuse the shared rule-text input if one
    exists in `components/`; otherwise add one there.
- `RelationshipsCard`, on the party page, lists the party's relationships with links to the other party. "Form a
  relationship" picks:
  - one of this party's roles;
  - a relationship type;
  - the other party, then one of their roles.

  The page then posts to the existing `POST /api/relationships`.

- [ ] Write the vitest tests (msw), including Review Focus 2 and 3. Implement. Run `npm test`, `npm run lint` and
  `./gradlew build`. Commit as `feat: back office page for role and relationship types`.

### Task 4: Cucumber journey and docs (#188)

- Create `example-e2e/src/test/resources/features/journey/define-a-relationship.feature`:
  - define a role type with a requirement;
  - define a relationship type between it and `Employer`;
  - give two parties those roles;
  - form the relationship;
  - see it in the party's relationships;
  - a disallowed pair is refused.
- Update `ROADMAP.md` (record #173 and #184) and the README if it lists pages.
- Commit as `test: define a relationship journey` and `docs: record the roles page`.
