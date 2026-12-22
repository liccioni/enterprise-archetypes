# Phase 9: end-to-end Cucumber scenarios over the web API and database

**Goal:** Cucumber scenarios that drive the Spring app end to end: real HTTP into the app, real H2 behind it, built by
Flyway. On their own they should cover at least 95% of the code. The user asked for this on 2026-12-22 and wants
the plan built around the 95%.

**Status:** approved by the user on 2026-12-22, then **rescoped the same day** (below). Complete and merged to `main`
(2026-12-22).

## Rescope (2026-12-22): the demo's journeys, not 95%

After 9b, the user agreed to drop the 95% target. Reaching it would grow the API about fivefold mostly to exercise
code the unit tests already cover at 99%, and that is upkeep with no gain for a reference library. Phase 9 now covers
the journeys the demo really uses, end to end:

- **No coverage target.** The end-to-end floor stays a ratchet: it is set just under what the scenarios reach, so
  it never falls back. Unit-test floors (99%) remain the coverage guarantee.
- **What remains:**
  - **9c, the widget sale over the API.** Add a product type with its list and volume prices, create a sales order,
    then open, despatch, pay and close it, and read it back. Four or five endpoints: `POST /api/products`,
    `POST /api/orders`, and `POST /api/orders/{id}/events` for the lifecycle. The `Given the widget sale has been
    recorded` seed step then goes through the API instead of the app's runner.
  - **9d, close-out.** Set the floor at the reached level, note what stays unit-tested only, and merge to `main`.
- **Dropped:** the original 9c–9i (rules, quantity and money endpoints; party relationships; the rest of products;
  the full order surface; inventory; CRM). Those archetypes stay covered by their unit tests and the JPA tests.
  Any of them can come back as its own phase if the demo grows a journey that needs it.

### 9c as built (2026-12-22)

- `POST /api/products` lists a product type (`web/NewProduct`) with its prices; a price may hold under a rule written
  as infix, e.g. `quantityOrdered >= 10`. A type already listed is a 409.
- `POST /api/orders` drafts an order (`web/NewOrder`): parties by role and the receiver named by party identifier,
  summarised from their stored addresses (a summary needs a postal address), and lines priced from the catalog at
  the cheapest price the quantity earns, as a quote is.
- `POST /api/orders/{id}/events` applies OPEN, DESPATCH, ACCEPT_PAYMENT, CLOSE or CANCEL (`web/NewOrderEvent`). An
  event the order refuses is a 409 and the stored order is unchanged; an unknown order is a 404.
- The `the widget sale has been recorded` seed now goes through the API, so the e2e profile no longer turns on the
  app's startup runner. `journey/widget-sale.feature` adds 21 scenarios (75 in all).
- Coverage: **36.6% of lines, 24.5% of branches** (floors 36% and 24%). Lines rise less than branches because the
  API path replaced the runner, which had touched more library code directly.

### 9d close-out (2026-12-22)

Phase 9 is done: 75 scenarios over 12 endpoints, end-to-end floors at 36% of lines and 24% of branches, merged to
`main`. The unit-test floors (99% / 98% for the app, 99% / 99% for the library) remain the coverage guarantee.

The sections below are the original plan, kept for the record.

## The problem with "95% of all the code"

- **The API is small.** It has 8 endpoints: seven reads and one write (adding a bare party). It touches parties,
  products and orders only, and none of relationships, inventory, CRM, rules, quantity or money. My unmeasured
  estimate is that it reaches 15–25% of the code. Reaching 95% means growing it into a full API over every
  archetype.
- **Some code can never run through the app.** The library's seven `InMemory*` managers (about 1,400 lines, 9% of
  the library) are replaced by the app's JPA ones. The terminal story (280 lines) is a separate program. No HTTP
  request can reach any of it.

## Decisions (proposed)

1. **What "all the code" means:** every main class of the library except the `InMemory*` managers, plus every main
   class of the Spring app. The terminal story and the in-memory managers stay covered by their unit tests, as now.
   Any further exclusion is listed in this plan with its reason and reviewed, never added quietly.
2. **The target:** the Cucumber run alone must reach **95% of lines**, measured over (1). Branch coverage starts
   with a **85%** floor and is raised as sub-phases land. Ninety-five percent of branches end to end would mean a
   negative scenario for nearly every argument check, which is busywork over HTTP and already proven by the unit
   tests. The existing unit-test floors (99%) stay as they are.
3. **The harness:** a new Gradle module `example-e2e`, depending on `example-spring`:
   - Cucumber on the JUnit Platform (`cucumber-java`, `cucumber-spring`, `cucumber-junit-platform-engine`,
     `junit-platform-suite`), with Gherkin features under `src/test/resources/features/<archetype>/`.
   - One Spring context per run with `@SpringBootTest(RANDOM_PORT)`, in an `e2e` profile.
   - Before every scenario, Flyway `clean` then `migrate`, so each scenario starts from an empty schema. `clean`
     is enabled only in that profile.
   - Requests go over the JDK `HttpClient` with Jackson. Steps check the JSON response and, where a scenario is
     about storage, the rows through `JdbcTemplate`.
4. **The coverage gate:** the module's JaCoCo report adds the library's and the app's class directories as
   sources (with the exclusions in 1), and `example-e2e:check` fails under the floors in 2. `./gradlew build` runs
   it, so it holds from then on.
5. **The API grows into a full write API, one archetype at a time.** Each sub-phase adds the endpoints its
   scenarios need: requests and responses are records in `web`, the managers are called as they are, and errors
   come back as problem details through `ApiErrors`. Where the app has nothing to store a thing in (exchange
   rates, at least), that sub-phase adds a Flyway migration and a JPA store, so the scenarios cross the database
   too. The demo page is left as it is.
6. **Scenarios are written first and seen failing (RED)** before each sub-phase's endpoints are written, as in the
   earlier phases.

## Sub-phases (each planned in detail, built test-first and committed on its own branch, as in Phase 7)

| # | Area | Scenarios (roughly) | New endpoints (roughly) |
|---|---|---|---|
| 9a | Harness, gate wiring, today's 8 endpoints; measure the real baseline | 8 | 0 |
| 9b | Parties in full: names, addresses, registered identifiers, preferences, deletion | 8 | 4 |
| 9c | Rules, quantity and money: rule sets and infix rules evaluated with overrides; unit conversion and rounding; exchange rates (with a new store) and conversion | 10 | 5 |
| 9d | Party relationships: role types, roles, relationship types with rule requirements, queries | 8 | 6 |
| 9e | Products: types, features, rule-based and arbitrary prices, batches, relationships, measured products, services, packages, catalog search | 12 | 8 |
| 9f | Orders: drafts, lines, charges, taxes, discounts, the event lifecycle, deliveries, rejections, returns, payments, finders | 14 | 6 |
| 9g | Inventory: stock, reservations and waiting list, policies, purchase orders and restock, services and capacity | 10 | 7 |
| 9h | CRM: cases, threads, communications, routing, actions and outcomes | 8 | 5 |
| 9i | Close-out: find what is still uncovered, add scenarios or justified exclusions, raise the branch floor | — | — |

About 80 scenarios and 40 endpoints in total. The order puts the areas later ones depend on first: rules before
relationships and prices, products before orders and inventory. The 95% gate goes on in 9a at whatever the baseline
is and is raised in each sub-phase, reaching 95% in 9i at the latest.

## Risks

- **The API grows mostly for coverage.** About 40 endpoints exist because tests need them. They do make the
  example app a complete one, and the demo page could use them later, but they are code to maintain, each covered
  by scenarios only.
- **Cucumber, JUnit 6 and Boot 4:** whether the current Cucumber engine runs on JUnit Platform 6 is the first thing
  9a proves. If it doesn't, the fallback is Cucumber's `cucumber-junit-platform-engine` on the nearest compatible
  platform pinned for that module only.
- **Run time:** cleaning and migrating before each of about 80 scenarios, in one context, should take well under a
  minute; 9a measures it.
- **Some library code may stay unreachable**, such as `toString` helpers and defensive branches no request can
  trigger. 9i lists it in this plan rather than bending the API to reach it.

## 9a as built (2026-12-22)

- `example-e2e`: Cucumber 8.1.0, which is built against JUnit 6.1.3, the project's own version, so that risk is
  gone. One Spring context; Flyway `clean` and `migrate` before each scenario. Generic steps cover HTTP, JSON
  Pointer checks, remembered `<values>` and table rows. `Given the widget sale has been recorded` seeds through
  the app's own runner until the API can create orders, and is replaced by API calls in 9e/9f.
- `example-spring` builds its plain jar again (classifier `plain`), so `example-e2e` can depend on it.
- 35 scenarios over 7 feature files: parties found and added (with rows checked), orders read and listed by role,
  products searched and quoted, the demo page, and each endpoint's 400 and 404 errors. About 11 seconds in all.
- **Baseline: 31.7% of lines (1,477 of 4,661), 17.9% of branches (345 of 1,923)**, over the library without its
  in-memory managers, plus the app. The seeding runner accounts for some of this. Floors set at 31% and 17%.
  Lowest areas: inventory 0%, CRM 0–2%, party relationships 5–10%, product 10%, quantity 13%, money 30%.

## 9b as built (2026-12-22)

- `POST /api/parties` takes a party's full details (`web/NewParty`): every person-name part, other names with
  validity, gender, date of birth, registered identifiers, the four kinds of address with their uses, preferences
  (a thing named by a `Things` kind, a weight in one of the book's units), and an optional `id`. `Things` is
  shared with `PreferenceJson`. Responses still never show addresses or preferences, so scenarios check the rows.
- `DELETE /api/parties/{id}` (204, or 404); `GET /api/parties?registeredIdentifier=&registrationAuthority=`.
  The authority is required, as the manager requires it (§4.7).
- `ApiErrors` now maps a missing value (the library's null checks) to 400, a broken archetype rule such as §4.6 to
  409, and a value the database won't hold to 400. Nothing a client sends gives a 500.
- 19 more scenarios (54 in all). Coverage is now **35.6% of lines and 20.5% of branches**, with floors at 35% and
  20%. Party code is at 76% (library) and 83% (app).
