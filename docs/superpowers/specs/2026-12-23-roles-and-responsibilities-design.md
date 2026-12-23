# Roles and responsibilities: design (Phase 11)

Approved by the user on 2026-12-23. Plan: `docs/superpowers/plans/2026-12-23-phase-11-roles-and-responsibilities.md`.

## Intent

Close the one confirmed gap against the book, Responsibilities (§5.8) and Capabilities (§5.9), and showcase them
through the Spring app together with the roles and relationships they hang off, which have JPA storage but no
endpoints or page today. This is the first of the "showcase the whole library" phases: from now on every library
feature is shown through the Spring app (storage, API, demo page, Cucumber journey).

The user's earlier, pre-AI attempt (github.com/liccioni/archetypes, `lib/party/.../relationship/`) had
`Responsibility`, `AssignedResponsibility` and `Capabilities`; they are the starting shape. This version validates on
construction instead of defaulting missing values, and reports unmet rules as errors.

## Goals

- Library: `Responsibility`, `AssignedResponsibility`, `Capabilities`; role types with mandatory and optional
  responsibilities; the manager assigns, checks and lists them.
- Spring app: Flyway V7 and JPA storage for all of it; endpoints for role types, relationship types, roles,
  relationships, capabilities and responsibilities; a Roles section on the demo page's party view; seed data;
  a Cucumber journey.
- Coverage floors stay where they are (library 99/99, Spring app 99/98); the e2e floor may rise, never fall.

## Non-goals

- Allocating responsibilities automatically or optimally (the book defers it to a future volume).
- Editing or deleting role types, relationship types or responsibilities once defined; ending a role.
- Authentication on the API; signatures carry no PartyAuthentication from the web.

## Anti-goals

- A party gets a responsibility its role type doesn't define, or whose requirements it doesn't meet.
- A role type saved and read back loses its responsibilities (the reason storage is in scope).
- Silent defaults: a missing name, or a rule that can't be evaluated, must fail loudly.

## Library design (package `dev.archetypes.partyrelationship`)

- `Responsibility(name, description, conditionsOfSatisfaction, requirementsForResponsibility)` (§5.8). Name
  non-blank; description nullable-or-non-blank; both rule sets nullable (null = none). `isSatisfiedBy(RuleContext
  outcome)` returns the conditions' verdict; with no conditions it can't be assessed (the book notes that's common
  and undesirable), so it throws `IllegalStateException`. Record equality compares every field, so redefining a role type with a changed responsibility is refused like any other different definition; names are unique within a role type.
- `PartyRoleType` gains `mandatoryResponsibilities` and `optionalResponsibilities` (sets, copied, default empty;
  a name may not appear in both, nor twice). Existing constructors keep working (empty sets).
  `findResponsibility(name)` looks in both.
- `AssignedResponsibility(responsibility, role, period, assignedBy)` (§5.8): `role` is the `PartyRoleIdentifier`;
  `period` a `ValidityPeriod` (ALWAYS when not given); `assignedBy` a nullable `PartySignature`. Name and
  description come from the responsibility. `mandatory()` says whether it came with the role.
- `Capabilities(party, facts)` (§5.9): the book makes Capabilities a kind of RuleContext; RuleContext is a record,
  so this wraps one, keyed by `PartyIdentifier`.
- Manager (`PartyRelationshipManager`, and `InMemoryPartyRelationshipManager`):
  - `recordCapabilities(Capabilities)` replaces the party's facts; `capabilitiesOf(party)` returns them, or empty
    facts if none recorded. The party must be known.
  - The overloads without facts (`assignRole(party, type)`, `formRelationship(client, supplier, type)`) now check
    requirements against the party's recorded capabilities instead of `NO_FACTS` (for relationships: the client's
    and supplier's capabilities appended). With nothing recorded, behaviour is unchanged.
  - `assignRole` also assigns every mandatory responsibility of the type (§5.8: a party adopting the role must
    assume them), checking each one's requirements against the same facts; if any fails, no role is assigned.
  - `assignResponsibility(role, name, period, assignedBy, facts)` (+ an overload using recorded capabilities):
    the name must be one of the role type's optional responsibilities (§5.8), not already assigned to that role,
    and its requirements must be met; otherwise `RuleViolationException("§5.8", …)`, as roles use §5.7.
  - `responsibilitiesOf(role)`: mandatory first, then optional in assignment order.
  - `defineRoleType(type)` / `findRoleType(name)` and the same for relationship types: registering a type before
    any role uses it, so the API can refer to types by name. An extension (the book has no type registry); the
    "first definition under a name wins, a different one is refused" rule already in `assignRole` applies.

## Spring app design

- Flyway **V7**: `party_role_type_responsibility` (role type name, name, description, mandatory flag, conditions
  JSON, requirements JSON), `party_capabilities` (party id, facts JSON), `assigned_responsibility` (role id,
  responsibility name, valid from/to, signature party/when/reason, seq). Rule sets and contexts stored as JSON via
  the existing `RuleSetJson` (extend it for contexts if needed).
- `JpaPartyRelationshipManager` implements the new methods; its tests mirror the in-memory ones.
- Endpoints (ProblemDetail errors as today: unknown → 404, rule violation → 409, bad input → 400):
  - `POST /api/role-types`, `GET /api/role-types/{name}`: name, description, which kinds of party may play it,
    requirements as a condition string (parsed with `RuleParser`, as products do), mandatory and optional
    responsibilities each with name, description, conditions and requirements as condition strings.
  - `POST /api/relationship-types`, `GET /api/relationship-types/{name}`: name, description, allowed
    (client role type, supplier role type) pairs, requirements.
  - `PUT /api/parties/{id}/capabilities`, `GET /api/parties/{id}/capabilities`: facts as a JSON object of
    name → number, boolean or ISO date-time.
  - `POST /api/parties/{id}/roles` (role type name), `GET /api/parties/{id}/roles`: each role with its
    responsibilities and relationships.
  - `POST /api/relationships` (client role id, supplier role id, type name).
  - `POST /api/roles/{id}/responsibilities` (name, optional from/to, optional signer party id and reason),
    `GET /api/roles/{id}/responsibilities`.
  - `POST /api/roles/{id}/responsibilities/{name}/assessment` (outcome facts) → `{ "satisfied": true|false }`.
- Demo page: on a party's view, a **Roles** section: capabilities (view and edit as name/value rows), roles with
  their responsibilities (mandatory marked, period, signer) and relationships, "Give a role" (pick a role type),
  "Assign responsibility" (pick an optional one), and "Assess" (enter outcome values, see satisfied or not). Rule
  violations show the server's message.
- Seed (`WidgetSaleRunner`, enabled on Render): role types Employer (organization) and Employee (person, requires
  `age >= 18`) with responsibilities: mandatory "Keep timesheets" (satisfied when `timesheetsLate = 0`), optional
  "Review juniors" (requires `seniority >= 3`, satisfied when `reviewsDone >= 4`); relationship type Employment;
  Alice Smith as a person with capabilities age 34, seniority 5; Acme as Employer, Alice as Employee, Employment
  between them, and "Review juniors" assigned to Alice.
- Cucumber: `journey/roles-and-responsibilities.feature` over the API: define types, record capabilities, give a
  role (mandatory responsibilities appear), refused role when under-age, assign an optional responsibility,
  refused when requirements unmet or not defined by the type, assess satisfied and unsatisfied, form a
  relationship.

## Approaches considered

1. **Library only:** cheapest, but the Spring app already stores role types, so their responsibilities would be
   lost on a round trip, and nothing would be showable. Rejected.
2. **Library + storage, no endpoints:** keeps data safe but still unshowable; against the user's showcase rule.
   Rejected.
3. **Library + storage + API + page + journey (chosen):** the showcase rule; roles and relationships get exposed
   too, since responsibilities can't be shown without them.

## Calls made after the builder check (Claude's, the user delegated them)

- **A rule that needs a fact nobody gave:** `Rule` evaluation throws a new `MissingFactException`, a subclass of
  `NoSuchElementException` (so existing callers and tests keep working), naming the fact. `ApiErrors` maps it to
  **409** ("… can't be checked: no fact 'age'"), ahead of the general 404. Assessing a responsibility with no
  conditions (`IllegalStateException`) is also **409**. The page shows the message either way.
- **Types still register on first use:** `assignRole` and `formRelationship` keep registering a type they haven't
  seen, so existing callers (terminal story, CRM) are unchanged; `defineRoleType`/`defineRelationshipType` are an
  optional earlier step. The library doesn't require a relationship type's role types to be defined; the API does
  (`POST /api/relationship-types` naming an unknown role type → 404), since the API always refers to types by name.
- **Explicit facts win:** an overload given facts uses exactly those and ignores recorded capabilities; only the
  overloads without facts use the recorded ones. No merging, so no clash rule is needed for those.

## Left to the builder

Exact class and table names, JSON shapes beyond what's above, page layout within the existing style, how
requirements of a relationship type combine client and supplier capabilities (append; on a name clash the
supplier's value wins, documented), and test structure.
