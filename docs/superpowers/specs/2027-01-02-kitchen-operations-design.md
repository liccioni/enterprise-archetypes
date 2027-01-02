# Phase 19: Kitchen operations: design

Date: 2027-01-02. Issue #36 (Phase 19: kitchen operations example app). Phase 18 closed as v0.12.3.

## Intent

The Spring app shows the library through one domain, a shop (parties, products, orders, inventory, money). Some of the
library's most distinctive parts barely appear there. Responsibilities with conditions of satisfaction, requirements
checked against a party's capabilities (§5.8–5.9) and rules assessed against recorded facts (§12) are only visible on
the roles and rule playground pages. They aren't part of any everyday flow.

A second domain, hospitality operations (cafés, restaurants, central kitchens, in the spirit of oliahq.com), puts them
to work. Staff at a location hold roles, and each role comes with responsibilities: the opening checklist, the
temperature log, signing off the food-safety log. Each check is a rule assessed against what was recorded, and a
failed assessment is an alert that managers see across locations.

## Goals

- **A Kitchen area in the back office** at the same URL and deploy as the shop, with its own section in the navigation.
- **Kept separable:** the kitchen code must be deployable on its own later with no shop code. Kitchen code depends on
  the library and on a shared storage module, never on the shop.
- **Shared storage module first (19a):** move the storage of parties, relationships, roles, responsibilities,
  capabilities and saved rule sets out of `example-spring` into a new module, `example-persistence`. The shop and
  the kitchen both use it. The library's `PartyManager` and `PartyRelationshipManager` stay the seam; the JPA
  implementations just move.
- **Locations and staff (19b):** the business is an organization and its sites are organizations linked to it by a
  "site of" relationship. Staff are people employed at a site. Everything is stored through the shared module
  (parties, relationships), so a location or chef also shows on the Parties page.
- **Roles that come with work:** kitchen role types such as Opening chef, Closing chef and Kitchen manager. Assigning
  a role to a staff member assigns its responsibilities (§5.8).
- **Checks as rules:** a checklist is a named list of checks. Each check is a responsibility whose conditions of
  satisfaction are a rule set over the readings, e.g. `freezerTemp <= -18` or `doorSealOk`. Recording a checklist run
  stores the readings as a `RuleContext`, assesses every check's rule set against them, and stores the result with
  the library's explanation of why it passed or failed.
- **Who may sign off:** a responsibility may carry requirements checked against the staff member's capabilities,
  e.g. "Sign off food-safety log" requires `foodSafetyLevel >= 2`. Someone who doesn't meet them can't be given the
  responsibility, and can't sign off. The refusal names the failing requirement, as the library explains it.
- **Schedules and alerts (app level, not in the library):** a checklist has a daily time window per site ("every
  day 07:00–09:00"). A run with a failed check raises an alert; a window that passes with no run raises a "missed"
  alert. An alert is open until someone resolves it, with a note.
- **Cross-location oversight:** a Kitchen overview listing each site with today's checklists (done, late, missed,
  failed) and open alerts, and a per-site page with the checklist history and readings over time.
- **Shown end to end:** JPA + Flyway, `/api/kitchen/**` endpoints, back-office pages, demo data on start-up and
  Cucumber journeys, per the project rule.

## Non-goals

- Equipment as inventory (freezers, fridges and ovens as product instances at a site, with service dates). The
  library's inventory storage in the app is tied to the shop's products and orders, and pulling it apart is a second
  refactor as big as 19a. It becomes a follow-up issue (19c), once 19a shows how the split goes.
- A separate deploy, image or Render service for the kitchen now. Separability is a code rule, not a second
  deployment.
- Staff logins, permissions or a mobile app. The back office records runs on someone's behalf, as the shop records
  orders.
- Notifications (email, push) for alerts.
- New library code. Anything the library lacks (schedules, windows, alerts) stays in the kitchen module.

## Anti-goals

- **Kitchen code importing shop code**, even one class. A build-time check enforces it (see Testing).
- **Duplicated storage:** a second JPA mapping of a library type the shared module already stores.
- **Breaking the shop:** every shop API, page and journey works unchanged after 19a, proven by the existing suites
  passing without edits to their expectations.
- **Checks that aren't rules:** pass/fail must come from the library's rule assessment, not kitchen `if` statements,
  or the phase shows nothing of the library.

## Approaches

Picked by the user on 2027-01-02 from three:

- **A. The kitchen depends on `example-spring`.** This is the quickest, but the kitchen can't be deployed without the
  shop. Rejected: it fails the separability goal.
- **B. Move the shared storage out first (picked).** `example-persistence` holds the JPA storage both domains use.
  `example-kitchen` depends on it and the library. `example-spring` stays the one deployable and loads both the shop
  and the kitchen. A kitchen-only deploy later is a new main class plus its own image. Its cost is a refactor before
  any kitchen code.
- **C. The kitchen keeps its own copy of the storage it needs.** This is isolated now, but the stored versions of the
  same library types end up duplicated and drift apart. Rejected as an anti-goal.

The user also chose (2027-01-02) that the kitchen is an area of the same app at the same URL rather than a separate
site, with the code kept as separate as possible in case it's deployed alone later.

## Modules

```
archetypes            library (unchanged)
example-persistence   NEW: party, partyrelationship, rule (saved rule sets), persistence helpers; JPA + Flyway
example-kitchen       NEW: kitchen domain, JPA + Flyway, /api/kitchen/** controllers, demo-data runner
example-spring        the shop + the one Spring Boot application; depends on both new modules
example-web           back office; kitchen pages in src/kitchen
example-e2e           Cucumber; kitchen journeys in features/kitchen
example-terminal      unchanged
```

- Packages: `dev.archetypes.example.persistence.*` and `dev.archetypes.example.kitchen.*`. Neither sits under
  `dev.archetypes.example.spring`, so the shop's component scan doesn't pick them up by accident.
- Each new module wires itself through Spring Boot auto-configuration (`@AutoConfiguration` listed in
  `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`), with its own
  `@EntityScan`/`@EnableJpaRepositories` for its packages. Any Boot app that puts it on the classpath gets it, which is
  what makes a kitchen-only app a main class and nothing more.
- `example-persistence` moves these `example-spring` packages as they are: `party`, `partyrelationship`, `rule`
  (saved rule sets) and `persistence` (Json, LibraryJson, Columns, StringListConverter, Amounts). It also moves the
  pieces they need: `CurrencyRegistry` if `Amounts` needs it, and the shared web bits the kitchen would otherwise copy
  (`ApiErrors`, `Requests`, the party and role views and controllers). Whatever can't move without dragging shop
  types stays, and the builder lists it in the plan.
- The party, role and rule-set controllers move with their storage, so a kitchen-only app also has the Parties,
  Roles and Rules APIs its pages link to. Their URLs don't change.

## Storage

The Render database is in-memory H2, rebuilt by Flyway on every start, so migrations can be re-laid with no data to
carry. Three Flyway histories, one per module, each run in a fixed order:

1. `example-persistence`: `classpath:db/shared`, history table `flyway_schema_history` (the default). Its V1 holds
   today's party, relationship, role, responsibility, capability and saved rule set tables, taken out of V1, V2, V5,
   V7 and V8.
2. `example-spring` (shop): `classpath:db/migration`, history `shop_schema_history`, re-laid without those tables. It
   may reference shared tables by foreign key because it always runs after the shared history.
3. `example-kitchen`: `classpath:db/kitchen`, history `kitchen_schema_history`, after the shared one; it never
   references shop tables.

Kitchen tables (names are the builder's to refine):

- `kitchen_site`: a party id (the site's organization) plus its time zone.
- `kitchen_checklist`: name, site, daily window start and end (local times), and the role type responsible.
- `kitchen_check`: checklist, position, label, and the responsibility name whose conditions of satisfaction hold the
  rule set. The rule set itself stays with the responsibility, stored by the shared module. Role types can't be
  redefined (`defineRoleType` refuses a different definition under a name), so `POST /checklists` names the role type
  and picks checks from its existing responsibilities by name; it can't create new ones. Every site's Opening checks
  therefore share one standard, which is the point of cross-location oversight; per-site thresholds would need a role
  type per site and are out of scope.
- `kitchen_run`: checklist, business date, who recorded it (party id), when, the readings (`RuleContext` as JSON via
  `LibraryJson`), and who signed it off, if anyone.
- `kitchen_check_result`: run, check, passed, and the library's explanation as text.
- `kitchen_alert`: site, kind (FAILED_CHECK, MISSED_WINDOW), run or checklist and date, raised at, resolved at,
  resolved by and note.

## Behaviour

- **Recording a run:** `POST /api/kitchen/checklists/{id}/runs` with the recorder and the readings. Every check's
  rule set is assessed against the readings. A reading a check needs but doesn't have is a failed check that says
  what's missing (the library's `MissingFactException` message), not a 400, because a skipped reading is exactly what
  a checklist should catch. One run per checklist and business date; a second one is a 409.
- **Who may record:** the recorder must be employed at the checklist's site (an Employment relationship, site as
  Employer, as `EmploymentRunner` does it) and hold the checklist's role type. Roles belong to the person, not the
  site, so a chef employed at two sites may record at either. If either is missing, it's a 400 naming what's missing.
- **Sign-off:** `POST /api/kitchen/runs/{id}/sign-off` by a party. The responsibility's requirements are checked
  first, against the signer's capabilities, so a trainee is refused with the library's explanation
  (`foodSafetyLevel >= 2` failed). Then the signer must hold a role carrying "Sign off food-safety log" (an optional
  responsibility of Kitchen manager); otherwise it's a 400 saying so. A run can be signed off once.
- **Dates and statuses:** a run's business date is today in the site's time zone, from the clock; the request carries
  no date. A run may be recorded after its window closes, but only for today. A checklist's status for a day is
  *due* (window not yet ended, no run), *done* (a run, all checks passed), *failed* (a run with a failed check),
  *late* (a run recorded after the window ended; passing or failing shows as well) or *missed* (the window ended and
  no run exists).
- **Alerts:** a run with any failed check raises one FAILED_CHECK alert listing the failed checks. MISSED_WINDOW
  alerts come from looking, not a timer (as v0.12.2 did for the waiting list): reading the overview, a site or the
  alerts raises them for any window that has ended today or earlier with no run, back to the checklist's creation
  date. That is idempotent, one alert per checklist and date. A late run recorded before anyone looks means no missed
  alert; one recorded after a missed alert was raised leaves that alert open, since the miss happened. `POST /api/kitchen/alerts/{id}/resolve` with a party
  and a note.
- **Clock:** "now" comes from an injectable `Clock` bean, so tests and Cucumber can set the time of day.

## API (all under `/api/kitchen`)

- `GET|POST /sites`, `GET /sites/{id}`: a site with its staff, checklists and today's status.
- `GET|POST /checklists`, `GET /checklists/{id}`: a checklist with its checks and rule text.
- `POST /checklists/{id}/runs`, `GET /checklists/{id}/runs`, `GET /runs/{id}`: a run and its results.
- `POST /runs/{id}/sign-off`.
- `GET /alerts?site=&open=`, `POST /alerts/{id}/resolve`.
- `GET /overview`: each site's checklists for today with a status (done, due, late, missed, failed) and its open
  alert count.
- `GET /readings?site=&variable=freezerTemp&from=&to=`: one reading over time, for the site page's chart.

Staff, role types and assignments go through the existing parties and roles APIs (now in the shared module). The
kitchen adds no second way to create them.

## Back office

A "Kitchen" entry in the navigation with four pages in `example-web/src/kitchen` and its API client in
`src/kitchen/api.ts`. They import only from `components`, `layout`, `lib` and `api/client`, never from shop folders.

- **Kitchen overview:** one card per site with today's checklists and their statuses, plus open alerts.
- **Site:** staff and their roles (linking to the party pages), checklists and windows, recent runs, open and resolved
  alerts, and a line chart of a reading over time (freezer temperature).
- **Checklist:** its checks with rule text, a "Record a run" form with one input per variable the rules use, the
  results after saving (pass or fail with the explanation), and a sign-off control.
- **Alerts:** open alerts across sites with a Resolve action.

## Demo data

A `KitchenRunner` in `example-kitchen`, on by default like the shop's runners:

- Harbour Kitchens Ltd with two sites, Harbour Café and Central Kitchen.
- Four staff: two chefs, a kitchen manager with `foodSafetyLevel = 3`, and a trainee with `foodSafetyLevel = 1`.
- Role types Opening chef, Closing chef and Kitchen manager, with their responsibilities. "Sign off food-safety log"
  requires `foodSafetyLevel >= 2`.
- Checklists: Opening checks (07:00–09:00: `fridgeTemp <= 5`, `freezerTemp <= -18`, `handWashStocked`) and Closing
  checks (21:00–23:00) at each site.
- A week of past runs: mostly passing, one failed freezer reading with an open alert, one resolved alert, and one
  missed window. The pages and the chart have something to show on a fresh start.

## Testing

- **19a is a pure move:** every existing test passes with only package and import edits, including `SchemaMigrationTest`
  (re-pointed at three histories) and the e2e suite.
- **Separability is checked:** a test in `example-kitchen` (ArchUnit, or a plain classpath scan if ArchUnit isn't
  wanted) fails if any kitchen class depends on `dev.archetypes.example.spring`. The module's Gradle dependencies
  already make that a compile error; the test guards against test-scope leaks. A second test boots a minimal
  kitchen-only Spring Boot app in `example-kitchen`'s tests (the library, `example-persistence` and
  `example-kitchen`, nothing else), proving it starts and serves `/api/kitchen/overview`.
- **Kitchen API tests** per endpoint, in the shop's style (`*ApiTest`, each with its own H2 database).
- **Web tests** (vitest) per page.
- **Cucumber journeys** in `features/kitchen`: record a passing opening run; a failed reading raises an alert that a
  manager resolves; a trainee can't sign off but the manager can; a missed window shows as missed.
- **Coverage:** new modules get the Spring app's floors (99% line, 98% branch), and the e2e module measures them too.

## Slices and issues

- **19a:** create `example-persistence`, move the shared storage and its Flyway tables into it, re-lay the shop's
  migrations and wire auto-configuration. Shop behaviour is unchanged. Its own PR and release, with a `refactor:`
  commit type so it doesn't bump the version.
- **19b:** `example-kitchen`: storage, API, runner, separability tests, back-office pages and journeys. It may land
  as a few PRs (API, then pages, then journeys).
- **19c (follow-up issue, not planned now):** equipment as inventory, after separating the inventory core from the
  shop's orders.

## Calls made (hands-off; the user can overrule)

1. Equipment as inventory is deferred to 19c. The app's inventory storage is bound to the shop's orders, and 19a is
   already a large move.
2. Sites are organizations linked to the business by a relationship, not a new kitchen "location" entity, so they show
   on the Parties page.
3. Check rules live on the responsibility's conditions of satisfaction, which is what the book's §5.8 field is for,
   rather than in a kitchen table.
4. Missed windows are raised when someone looks, not by a timer (the v0.12.2 lesson).
5. A missing reading is a failed check, not a 400.
6. Three Flyway histories rather than one shared sequence, so each module's versions are its own and a kitchen-only
   app runs just two.
7. Auto-configuration instead of component scanning, so a kitchen-only app needs no wiring.
8. Demo business "Harbour Kitchens Ltd" and its data as listed. The trainee holds Opening chef and is employed at
   Harbour Café; the manager holds Kitchen manager, with the optional sign-off responsibility, at both sites.
9. Staff belong to a site by Employment; kitchen roles belong to the person (builder check, question 1).
10. Checklists pick checks from their role type's existing responsibilities; one standard across sites (question 2).
11. Sign-off checks the requirement against capabilities before whether the signer holds the responsibility, so the
    refusal shows the library's explanation (question 3).
12. Business date from the clock; late runs allowed for today only; a raised missed alert stays open (question 4).

## Left to the builder

- The exact list of classes that move in 19a, and anything that must stay because it would drag shop types (listed in
  the plan).
- Table and column names, and the JSON shapes of the views.
- Whether the separability check uses ArchUnit or a hand-written scan.
- How the Rules page's saved rule sets relate to check rule sets (reuse by name, or only inline text).
- The chart component for readings over time (match whatever the back office already uses, or a small SVG line).
