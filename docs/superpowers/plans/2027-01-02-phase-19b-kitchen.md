# Phase 19b: Kitchen operations Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a Kitchen area to the app: sites, staff and roles, checklists whose checks are rules on
responsibilities, runs, sign-off and alerts. It is built as the `example-kitchen` module, served at `/api/kitchen/**`,
shown in the back office, seeded with demo data and live on Render.

**Architecture:** `example-kitchen` depends only on the library and `example-persistence` (Phase 19a). It wires
itself with Spring Boot auto-configuration and registers its own Flyway history. `example-spring` puts it on the
classpath and so serves it, with no shop code involved. The back-office pages live in `example-web/src/kitchen` and
import only shared folders.

**Tech Stack:** Java 25, Spring Boot 4.2 (webmvc, data-jpa), H2, Gradle Kotlin DSL, JUnit 5 with AssertJ, React 19 with
Mantine 9, react-query, react-router, vitest with msw, Cucumber.

**Spec:** `docs/superpowers/specs/2027-01-02-kitchen-operations-design.md`

**Issues:** #162–#169, one per task; umbrella #154; scoping issue #36.

## Global Constraints

- `example-kitchen` never depends on `example-spring`, in any configuration. A `NoShopDependencyTest`, like
  example-persistence's, scans its compiled main and test classes.
- Packages are `dev.archetypes.example.kitchen.*`. API paths are all under `/api/kitchen`.
- No new library code. Pass/fail comes from the library's rule assessment (`RuleSet.explain`), never kitchen `if`s
  (spec anti-goal).
- The kitchen stores no second JPA mapping of a library type the shared module already stores: parties, roles,
  relationships, responsibilities and capabilities go through `PartyManager` / `PartyRelationshipManager`.
- Flyway: `ModuleMigrations("kitchen", "classpath:db/kitchen", "kitchen_schema_history", 100)`. It may reference shared
  tables (`party`, `party_role`) but never shop tables.
- "Now" comes from a `Clock` bean (`KitchenClock`) that tests can replace. Business dates are in the site's time zone.
- The coverage floor is `"example-kitchen" to (0.99 to 0.98)`. The e2e module measures it too. Never lower a floor.
- Commits use Conventional Commits: `feat:` for behaviour, `test:`/`docs:` otherwise. Three PRs, merged by rebase:
  PR A = Tasks 1–5 (API and demo data), PR B = Tasks 6–7 (pages), PR C = Task 8 (journeys and docs).
- A kitchen-only app needs `spring.mvc.problemdetails.enabled=true` (19a as-built note). Kitchen's
  auto-configuration sets it as a default property, with lowest precedence, exactly as `FlywayOffByDefault` does
  for Flyway.

## Calls made while planning (recorded in the spec's "Calls made" by Task 8)

1. **No `Employment` relationship.** The spec's recorder rule says staff belong to a site "by Employment, as
   `EmploymentRunner` does it". The shop's `Employee` role type carries the shop's own requirements and
   responsibilities, and `defineRoleType` refuses a second definition under the same name. A kitchen that reused it
   would then depend on the shop's demo data and break when deployed alone. The kitchen defines its own instead:
   - role types `Kitchen business` (organization), `Kitchen site` (organization) and `Kitchen staff` (person);
   - relationship types `Site of` (`Kitchen business` → `Kitchen site`) and `Works at` (`Kitchen site` →
     `Kitchen staff`).

   "Employed at a site" means a `Works at` relationship from the site's `Kitchen site` role to the person's
   `Kitchen staff` role.
2. **Kitchen role types with checks:** `Opening chef`, `Closing chef` and `Kitchen manager` (all person). Each check
   is a mandatory responsibility of its role type, whose conditions of satisfaction are one rule. `Kitchen manager`
   has the optional responsibility `Sign off food-safety log`, with requirement `foodSafetyLevel >= 2`.
3. **Explanation storage:** a check result stores the library's explanation as the JSON the Rules page already
   shows, produced by `RuleEvaluation.of(RuleSetExplanation)`. 19b makes that method `public` in example-persistence
   (in Task 3). A missing reading stores `{"missing": "<fact>"}` and the message instead.

## Review Focus

1. **Business date at midnight and across time zones:** a run recorded at 23:30 in `Europe/London` counts for that
   local date, not the UTC date. Task 3 adds `aRunLateInTheEveningCountsForTheSitesLocalDate`.
2. **Reading the overview twice:** missed-window alerts are raised when someone looks, so reading twice must not make
   two alerts. Task 4 adds `lookingTwiceRaisesOneMissedAlert`.
3. **A reading typed as text:** `"freezerTemp": "cold"` is a 400 naming the reading, not a 500. Task 3 adds
   `aNonNumericReadingIsABadRequest`. Booleans (`handWashStocked: true`) are propositions and numbers are variables.
4. **Signing off a run with failed checks:** allowed, as the manager reviewed it. Signing off twice is a 409. Task 3
   adds `aFailedRunCanBeSignedOffOnce`.
5. **The kitchen with no demo data:** every page and the overview render an empty state, not an error (kitchen-only
   app, runner off). Task 6 adds `KitchenOverviewPage` test `showsAnEmptyStateWithNoSites`.

---

### Task 1: The `example-kitchen` module, its schema and its separability tests (#162)

**Files:**
- Modify: `settings.gradle.kts` (add `include("example-kitchen")`), root `build.gradle.kts` (floor), `example-spring/build.gradle.kts` (`implementation(project(":example-kitchen"))`), `example-e2e/build.gradle.kts` (add to `measured`, `testImplementation`)
- Create: `example-kitchen/build.gradle.kts`, modelled on `example-persistence/build.gradle.kts` (java-library, `-parameters`, Boot BOM, `api(project(":example-persistence"))`, the same test starters, `testImplementation(testFixtures(project(":example-persistence")))`)
- Create: `example-kitchen/src/main/java/dev/archetypes/example/kitchen/KitchenAutoConfiguration.java` plus the `AutoConfiguration.imports` file
- Create: `example-kitchen/src/main/java/dev/archetypes/example/kitchen/KitchenDefaults.java` (an `EnvironmentPostProcessor` setting `spring.mvc.problemdetails.enabled=true` at lowest precedence, registered in `META-INF/spring.factories`)
- Create: `example-kitchen/src/main/java/dev/archetypes/example/kitchen/KitchenClock.java`
- Create: `example-kitchen/src/main/resources/db/kitchen/V1__kitchen.sql`
- Create: the entities and repositories in `dev.archetypes.example.kitchen.store`: `SiteEntity`, `ChecklistEntity`, `CheckEntity`, `RunEntity`, `CheckResultEntity`, `AlertEntity`
- Create (tests): `KitchenSchemaTest`, `NoShopDependencyTest`, `KitchenOnlyApplicationTest` (package `dev.archetypes.example.kitchenonly`, as 19a's `sharedonly`), and the slice-imports registration in test resources if `@DataJpaTest` needs it (as 19a did)

**Interfaces:**
- Consumes: `ModuleMigrations`, `ModuleMigrator` (19a), `SharedPersistenceAutoConfiguration`.
- Produces: `KitchenAutoConfiguration` (`@AutoConfiguration(after = SharedPersistenceAutoConfiguration.class)`,
  `@AutoConfigurationPackage(basePackages = "dev.archetypes.example.kitchen")`,
  `@ComponentScan("dev.archetypes.example.kitchen")` with the same exclude filters 19a used). It declares
  `ModuleMigrations("kitchen", "classpath:db/kitchen", "kitchen_schema_history", 100)`.
- Produces: `KitchenClock` bean, `public Instant now()` and `public LocalDate today(ZoneId zone)`, backed by an
  injectable `java.time.Clock` (`Clock.systemUTC()` unless a `Clock` bean exists).
- Produces: tables (the builder names columns; keys are UUID strings, like the shared tables):
  - `kitchen_site (id, party_id → party, business_party_id → party, time_zone)`
  - `kitchen_checklist (id, site_id → kitchen_site, name, window_start time, window_end time, role_type varchar, created_on date)`, unique `(site_id, name)`
  - `kitchen_check (id, checklist_id, position, label, responsibility varchar)`, unique `(checklist_id, position)`
  - `kitchen_run (id, checklist_id, business_date, recorded_by → party, recorded_at, readings clob, signed_off_by → party null, signed_off_at null)`, unique `(checklist_id, business_date)`
  - `kitchen_check_result (id, run_id, check_id, passed boolean, explanation clob)`
  - `kitchen_alert (id, site_id, kind varchar(20), checklist_id, business_date, run_id null, raised_at, resolved_at null, resolved_by → party null, note varchar null)`, unique `(checklist_id, business_date, kind)`

- [ ] **Step 1: Write the tests.**
  - `KitchenSchemaTest`: `kitchen_schema_history` has exactly `1 kitchen`, successful, with its BASELINE row at 0. The
    six tables exist.
  - `NoShopDependencyTest`: the same as example-persistence's, scanning for `dev/archetypes/example/spring/`.
  - `KitchenOnlyApplicationTest`: it boots with only the library, example-persistence and example-kitchen.
    - The histories are `flyway_schema_history` and `kitchen_schema_history`, with no `shop_schema_history`.
    - No bean class is in `dev.archetypes.example.spring`.
    - `spring.mvc.problemdetails.enabled` is `"true"`.
- [ ] **Step 2: Run them to see them fail.** Run `./gradlew :example-kitchen:test`. Expected: compile failure.
- [ ] **Step 3: Implement** the module, auto-config, defaults, clock, migration and entities.
- [ ] **Step 4: Run them to see them pass,** then `./gradlew build`. Expected: PASS; the shop's
  `SchemaMigrationTest` still passes (add `kitchen_schema_history` and the kitchen tables to its table list if it
  asserts the full set).
- [ ] **Step 5: Commit.** `feat: add example-kitchen with its schema`

### Task 2: Sites, staff and checklists (#163)

**Files:**
- Create: `dev/archetypes/example/kitchen/KitchenDirectory.java` (role and relationship types, sites, staff)
- Create: `dev/archetypes/example/kitchen/Checklists.java`
- Create: `dev/archetypes/example/kitchen/web/SiteController.java`, `ChecklistController.java`, and views `SiteView`, `SiteSummaryView`, `StaffView`, `ChecklistView`, `CheckView`; requests `NewSite`, `NewStaffMember`, `NewChecklist`
- Test: `KitchenDirectoryTest`, `ChecklistsTest`, `SiteApiTest`, `ChecklistApiTest`

**Interfaces:**
- Consumes: `PartyManager`, `PartyRelationshipManager`, the store (Task 1).
- Produces: `KitchenDirectory`:
  - `void defineTypes()`: idempotent; defines the five role types and two relationship types of Call 1.
  - `SiteEntity addSite(PartyIdentifier business, PartyIdentifier siteOrganization, ZoneId zone)`: assigns roles, forms
    `Site of`, and stores the site.
  - `void employ(String siteId, PartyIdentifier person)`: forms `Works at`.
  - `boolean worksAt(String siteId, PartyIdentifier person)`.
  - `boolean holdsRoleType(PartyIdentifier person, String roleType)`.
  - `List<StaffView> staff(String siteId)`: each person with their kitchen role type names.
- Produces: `Checklists.create(String siteId, String name, LocalTime windowStart, LocalTime windowEnd, String roleType,
  List<NewChecklist.NewCheck> checks)`, where `NewCheck(String label, String responsibility)`.
  - Every `responsibility` must be a responsibility of `roleType` that has conditions of satisfaction.
  - `windowStart` must be before `windowEnd`.
  - `created_on` is today at the site.
- Produces: the API.
  - `POST /api/kitchen/sites {business, organization, timeZone}` → 201 `SiteView`. `GET /api/kitchen/sites` →
    `List<SiteSummaryView>`. `GET /api/kitchen/sites/{id}` → `SiteView` with staff and checklists.
  - `POST /api/kitchen/sites/{id}/staff {party}` → 201. A person must already hold `Kitchen staff`; assign it if not.
  - `POST /api/kitchen/checklists {site, name, windowStart, windowEnd, roleType, checks[]}` → 201 `ChecklistView`.
    `GET /api/kitchen/checklists/{id}` → the checklist, each check with its rule text (from the responsibility's
    conditions, via `RuleSetJson.node`).
  - Errors: an unknown site or checklist is 404, a bad request 400, a duplicate checklist name at a site 409.
    `ApiErrors` already maps `IllegalArgumentException` to 400 and `NoSuchElementException` to 404 for
    `dev.archetypes.example`; add a kitchen advice only for 409.

- [ ] **Step 1: Write the tests.**
  - `KitchenDirectoryTest.defineTypesTwiceIsFine`.
  - `KitchenDirectoryTest.staffMustWorkAtTheSite`.
  - `ChecklistsTest.aCheckMustNameAResponsibilityOfTheRoleType`: an unknown name is an `IllegalArgumentException`
    naming it.
  - `ChecklistsTest.aWindowMustEndAfterItStarts`.
  - `SiteApiTest`: create, list and get a site, with staff and roles, and 404 for an unknown site.
  - `ChecklistApiTest`: create (201), get with rule text, a duplicate name (409), and a check for a responsibility the
    role type lacks (400).
- [ ] **Step 2: Run them to see them fail.** Run `./gradlew :example-kitchen:test`.
- [ ] **Step 3: Implement** to the interfaces above.
- [ ] **Step 4: Run them to see them pass.**
- [ ] **Step 5: Commit.** `feat: kitchen sites, staff and checklists`

### Task 3: Runs and sign-off (#164)

**Files:**
- Create: `dev/archetypes/example/kitchen/Runs.java`, `dev/archetypes/example/kitchen/Readings.java`
- Create: `dev/archetypes/example/kitchen/web/RunController.java`, `RunView`, `CheckResultView`, `NewRun`, `SignOff`
- Modify: `example-persistence/.../web/RuleEvaluation.java` (make `of(RuleSetExplanation)` `public`; its own tests
  unchanged)
- Test: `RunsTest`, `ReadingsTest`, `RunApiTest`

**Interfaces:**
- Consumes: `KitchenDirectory`, `Checklists`, `KitchenClock`, `Alerts.raiseFailed` (Task 4 produces it; in this task
  call a package-private hook that Task 4 fills, or do Task 4's `raiseFailed` here: builder's choice, as long as a
  failed run leaves exactly one FAILED_CHECK alert by the end of Task 4).
- Produces: `Readings.context(String name, Map<String, JsonNode> readings) → RuleContext`. A number gives a variable and
  a boolean a proposition; anything else is an `IllegalArgumentException` naming the reading.
- Produces: `Runs.record(String checklistId, PartyIdentifier recorder, Map<String, JsonNode> readings) → RunEntity`.
  - The recorder must work at the site and hold the role type. If not, a 400 names what's missing.
  - Each check's responsibility's conditions are assessed with `explain(context)`, and the result is stored as pass or
    fail plus `RuleEvaluation.of(...)` JSON.
  - A `MissingFactException` is a failed check storing the missing fact's name and message.
  - The business date is today at the site (from the clock). A second run for that date is a 409.
- Produces: `Runs.signOff(String runId, PartyIdentifier signer) → RunEntity`, with checks in this order:
  1. The `Sign off food-safety log` requirement, assessed against `capabilitiesOf(signer).facts()`. If it fails, a 400
     carrying the library's explanation.
  2. The signer must hold a role carrying that responsibility, optional responsibilities included
     (`responsibilitiesOf`). If not, a 400 that says so.
  3. Signed off already is a 409.
- Produces: the API.
  - `POST /api/kitchen/checklists/{id}/runs {recordedBy, readings:{...}}` → 201 `RunView` (checks with passed,
    explanation and whether late).
  - `GET /api/kitchen/checklists/{id}/runs` → newest first. `GET /api/kitchen/runs/{id}`.
  - `POST /api/kitchen/runs/{id}/sign-off {party}` → 200 `RunView`.

- [ ] **Step 1: Write the tests.** They use a fixed `Clock` bean at `2027-01-05T07:30:00Z` and a `Europe/London`
  site.
  - `RunsTest.aPassingRunStoresEveryCheckAsPassed` (`fridgeTemp 3`, `freezerTemp -20`, `handWashStocked true`).
  - `RunsTest.aWarmFreezerFailsItsCheckWithTheLibrarysExplanation` (`freezerTemp -12`; the explanation JSON's result is
    false).
  - `RunsTest.aMissingReadingFailsItsCheckNamingTheFact` (no `handWashStocked`; `missing` is `handWashStocked`).
  - `RunsTest.aRecorderWhoDoesntWorkThereIsRefused`.
  - `RunsTest.aRecorderWithoutTheRoleIsRefused`.
  - `RunsTest.aSecondRunTheSameDayConflicts`.
  - `RunsTest.aRunLateInTheEveningCountsForTheSitesLocalDate` (clock at `2027-06-30T23:30:00Z`, London BST; the
    business date is `2027-07-01`).
  - `RunsTest.aRunAfterTheWindowIsLate`.
  - `ReadingsTest.aNonNumericReadingIsABadRequest` and `ReadingsTest.numbersAreVariablesAndBooleansPropositions`.
  - `RunsTest.aTraineeCantSignOffAndIsToldTheRequirement` (capabilities `foodSafetyLevel 1`; the message contains
    `foodSafetyLevel`).
  - `RunsTest.someoneQualifiedWithoutTheResponsibilityIsRefused` (`foodSafetyLevel 3` but no Kitchen manager role).
  - `RunsTest.aFailedRunCanBeSignedOffOnce` (manager; the second time is a 409).
  - `RunApiTest` covers each status above over HTTP.
- [ ] **Step 2: Run them to see them fail.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run them to see them pass.** Run `./gradlew :example-kitchen:test :example-persistence:test`.
- [ ] **Step 5: Commit.** `feat: record kitchen checklist runs and sign them off`

### Task 4: Alerts, the overview and readings over time (#165)

**Files:**
- Create: `dev/archetypes/example/kitchen/Alerts.java`, `dev/archetypes/example/kitchen/Overview.java`
- Create: `dev/archetypes/example/kitchen/web/AlertController.java`, `OverviewController.java`, `ReadingsController.java`, views `AlertView`, `OverviewView` (sites → checklists with `status` ∈ `due|done|failed|late|missed` and `lateAndFailed` boolean, plus `openAlerts`), `ReadingPoint(LocalDate date, BigDecimal value)`; request `Resolution`
- Test: `AlertsTest`, `OverviewTest`, `AlertApiTest`, `OverviewApiTest`, `ReadingsApiTest`

**Interfaces:**
- Produces: `Alerts.raiseFailed(RunEntity run)`: one FAILED_CHECK alert whose note lists the failed check labels.
- Produces: `Alerts.raiseMissed(String siteId)`: for each checklist of the site, each date from `created_on` to today
  whose window has ended with no run gets one MISSED_WINDOW alert. It's idempotent (the unique key backs it). It is
  called by `GET /overview`, `GET /sites/{id}` and `GET /alerts`.
- Produces: `Alerts.resolve(String alertId, PartyIdentifier by, String note)`. A blank note is a 400 and resolving
  twice is a 409.
- Produces: status for a checklist today:
  - no run and the window not ended → `due`;
  - no run and the window ended → `missed`;
  - a run recorded after `window_end` → `late`, whether it passed or not, with `lateAndFailed` set;
  - otherwise a run with any failed check → `failed`, and with none → `done`.
- Produces: the API.
  - `GET /api/kitchen/overview`.
  - `GET /api/kitchen/alerts?site=&open=true|false`, open first, newest first.
  - `POST /api/kitchen/alerts/{id}/resolve {party, note}`.
  - `GET /api/kitchen/readings?site=&variable=&from=&to=` gives one point per run that has that variable, oldest first.
    `from` and `to` are optional dates; with neither, the last 30 days.

- [ ] **Step 1: Write the tests.**
  - `AlertsTest.aFailedRunRaisesOneAlertListingItsFailedChecks`.
  - `AlertsTest.aWindowThatEndsWithNoRunRaisesAMissedAlert`.
  - `AlertsTest.lookingTwiceRaisesOneMissedAlert`.
  - `AlertsTest.aLateRunBeforeAnyoneLooksMeansNoMissedAlert`.
  - `AlertsTest.aLateRunAfterAMissedAlertLeavesItOpen`.
  - `AlertsTest.resolvingNeedsANoteAndHappensOnce`.
  - `OverviewTest` covers each of the five statuses with the fixed clock.
  - `ReadingsApiTest.freezerTemperaturesOldestFirst`.
  - `AlertApiTest` and `OverviewApiTest` cover the HTTP status codes.
- [ ] **Step 2: Run them to see them fail.** **Step 3: Implement.** **Step 4: Run them to see them pass.**
- [ ] **Step 5: Commit.** `feat: kitchen alerts, overview and readings over time`

### Task 5: Demo data, switched on where the shop's is (#166)

**Files:**
- Create: `dev/archetypes/example/kitchen/KitchenRunner.java`
- Modify: `example-spring/build.gradle.kts`: add `-Darchetypes.kitchen-demo.enabled=true` to jib's `jvmFlags` and
  `systemProperty("archetypes.kitchen-demo.enabled", "true")` to `bootRun`
- Test: `KitchenRunnerTest`

**Interfaces:**
- Produces: `KitchenRunner` (`@ConditionalOnProperty(name = "archetypes.kitchen-demo.enabled", havingValue = "true")`).
  It seeds the spec's "Demo data":
  - Harbour Kitchens Ltd with Harbour Café and Central Kitchen (`Europe/London`).
  - Staff: Sam Okafor (Opening chef, both sites), Priya Shah (Closing chef, Central Kitchen), Morgan Lee (Kitchen
    manager at both sites, with `Sign off food-safety log`, `foodSafetyLevel 3`), and Jo Reed (trainee, Opening chef
    at Harbour Café, `foodSafetyLevel 1`).
  - Opening checks (07:00–09:00: `fridgeTemp <= 5`, `freezerTemp <= -18`, `handWashStocked`) and Closing checks
    (21:00–23:00: `fridgeTemp <= 5`, `surfacesSanitised`, `binsEmptied`) at each site.
  - Seven days of past runs up to yesterday:
    - Mostly passing, with freezer readings between −22 and −19.
    - One Harbour Café opening run four days ago at `freezerTemp -12`, whose alert stays open.
    - One failed closing run at Central Kitchen three days ago, whose alert Morgan resolved ("door seal replaced").
    - One missed opening window at Central Kitchen two days ago.
    - Most runs signed off by Morgan.

  Past runs are written through `Runs` and `Alerts` with the clock set back. Pass a `Clock` to the
  services, or give `Runs.record` an `Instant at` overload used only by the runner. The runner doesn't insert rows
  directly, so every demo result is a real rule assessment.

- [ ] **Step 1: Write `KitchenRunnerTest`** (property on, fixed clock):
  - two sites, four staff, four checklists;
  - the open alert exists, with the note listing `freezerTemp` check's label;
  - the resolved alert's note is "door seal replaced";
  - the overview lists two sites.
- [ ] **Step 2: Run it to see it fail.** **Step 3: Implement.** **Step 4: Run it to see it pass,** then `./gradlew build`.
- [ ] **Step 5: Commit.** `feat: seed the kitchen demo`
- [ ] **Step 6: PR A.** Push the branch and open a PR closing Tasks 1–5's issues. Merge it once CI passes. After
  Render redeploys, `GET /api/kitchen/overview` lists the two sites.

### Task 6: Back office: Kitchen navigation, overview and site pages (#167)

**Files:**
- Create: `example-web/src/kitchen/api.ts` (types and calls for every endpoint of Tasks 2–4), `KitchenOverviewPage.tsx`, `SitePage.tsx`, `ReadingsChart.tsx`, and their `*.test.tsx`
- Modify: `example-web/src/App.tsx` (routes `kitchen`, `kitchen/sites/:id`), `example-web/src/layout/Shell.tsx` (nav entry `{ to: "/kitchen", label: "Kitchen", icon: IconToolsKitchen2 }` after Units)
- Modify: `example-spring/.../web/SpaForward.java` if it lists client routes, plus its test
- Test: `example-spring`'s `DemoPageTest` reads the client's API paths; add `/api/kitchen/` to its allowed list

**Interfaces:**
- Consumes: the API (Tasks 2–4). Imports only from `components`, `layout`, `lib` and `api/client`.
- Produces: `KitchenOverviewPage`, with one card per site (name linking to its page), each checklist's name, window and
  status badge, and the open alert count. With no sites it shows "No kitchen sites yet".
- Produces: `SitePage`:
  - staff with roles, linking to `/parties/:id`;
  - checklists (linking to `/kitchen/checklists/:id`, added in Task 7), each with today's status;
  - the last 7 days of runs;
  - open and resolved alerts;
  - `ReadingsChart` for `freezerTemp`.
- Produces: `ReadingsChart({ points, limit }: { points: ReadingPoint[]; limit?: number })`. It's a small inline SVG line
  chart with no new dependency: dates on x and values on y, with a dashed line at `limit` (−18) and points above it in
  the danger colour. It has an accessible name and a visually hidden table of the values.

- [ ] **Step 1: Write the vitest tests** with msw handlers:
  - `KitchenOverviewPage`: `showsEachSiteWithItsChecklistStatuses`, `showsAnEmptyStateWithNoSites`, and
    `linksToTheSitePage`.
  - `SitePage`: `listsStaffWithRolesAndLinks`, `showsOpenAlertsFirst`, and `drawsTheFreezerReadings`.
  - `ReadingsChart`: `marksPointsAboveTheLimit` and `hasATableOfValues`.
  - `Shell`: the Kitchen entry is present.
- [ ] **Step 2: Run them to see them fail.** Run `npm test` in `example-web`.
- [ ] **Step 3: Implement.** Follow `units/UnitsPage.tsx` for react-query use, and `PageHeader` and `ProblemAlert` for
  layout and errors.
- [ ] **Step 4: Run them to see them pass,** then `npm run lint`, then `./gradlew build`.
- [ ] **Step 5: Commit.** `feat: kitchen overview and site pages`

### Task 7: Back office: checklist page (record a run, sign off) and alerts page (#168)

**Files:**
- Create: `example-web/src/kitchen/ChecklistPage.tsx`, `AlertsPage.tsx`, `RunResult.tsx`, and their tests
- Modify: `App.tsx` (routes `kitchen/checklists/:id`, `kitchen/alerts`); `KitchenOverviewPage` links to Alerts

**Interfaces:**
- Produces: `ChecklistPage`:
  - checks with rule text;
  - "Record today's run": a staff picker (the site's staff), then one input per variable the rules use, derived from
    the rule JSON. Numbers get a number input; propositions get a checkbox.
  - On save, `RunResult` shows each check passed or failed, with the explanation steps and "late" if so.
  - "Sign off", with a signer picker. A refusal shows the server's detail in `ProblemAlert`.
  - Past runs.
- Produces: `AlertsPage` lists alerts across sites with site and open-only filters. A "Resolve" action asks for a party
  and a note, and the page refreshes.

- [ ] **Step 1: Write the vitest tests.**
  - `ChecklistPage`: `buildsAnInputPerReading`, `showsWhichChecksFailedAfterSaving`,
    `showsTheRequirementWhenSignOffIsRefused`, and `showsAConflictWhenTodaysRunExists`.
  - `AlertsPage`: `filtersToOpenAlerts` and `resolvesAnAlertWithANote`.
- [ ] **Step 2: Run them to see them fail.** **Step 3: Implement.** **Step 4: Run them to see them pass,** then lint
  and `./gradlew build`.
- [ ] **Step 5: Commit.** `feat: kitchen checklist and alerts pages`
- [ ] **Step 6: PR B.** Push the branch, open the PR and merge it once CI passes. Merge the release PR. After Render
  redeploys, open the live back office: the Kitchen entry shows the two sites, the Harbour Café freezer chart shows
  the −12 point above the line, and recording a run on a checklist works. Take screenshots for the PR.

### Task 8: Cucumber journeys and docs (#169)

**Files:**
- Create: `example-e2e/src/test/resources/features/kitchen/*.feature`, `example-e2e/src/test/java/dev/archetypes/e2e/KitchenSteps.java`
- Modify: `ROADMAP.md` (a Phase 19b section, with Status), the spec's "Calls made" (add Calls 1–3 of this plan), and `README.md` (module list)

- [ ] **Step 1: Write the journeys.**
  - `record-a-run.feature`: a passing opening run.
  - `failed-check.feature`: a warm freezer raises an alert that the manager resolves.
  - `sign-off.feature`: the trainee is refused with the requirement, and the manager signs off.
  - `missed-window.feature`: a missed window shows as missed.

  Each sets the clock with a step ("Given it is 2027-01-05 at 10:00 in London"). If the e2e app can't swap the `Clock`
  bean, add a test-only `Clock` bean in `CucumberSpringConfiguration` that steps can set.
- [ ] **Step 2: Run them to see them fail, then pass.** Run `./gradlew :example-e2e:test`.
- [ ] **Step 3: Docs.**
- [ ] **Step 4: Commit.** `test: kitchen journeys`, then `docs: record Phase 19b`. This is PR C.
