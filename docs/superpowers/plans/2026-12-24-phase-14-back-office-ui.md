# Phase 14: Back-office UI Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the plain-JS demo page with a React + Mantine back office (Parties, Products & prices, Orders, Rules) that does everything today's page does, built and tested by `./gradlew build` and served from the Spring jar.

**Architecture:** A new Gradle module `example-web/` holds a Vite + React + TypeScript app; the node-gradle plugin runs `npm ci`, lint, test and build, and exposes `dist/` as an outgoing artifact that `example-spring` copies into `static/`. Spring forwards client routes to `index.html`. Three app-level list endpoints feed the tables. The old page lives at `/legacy.html` while the branch is built (for side-by-side checking) and is deleted in the last task.

**Tech Stack:** React, React Router, Mantine (core, form, dates, notifications), TanStack Query, Vite, Vitest + React Testing Library + MSW, ESLint + Prettier; Gradle node plugin `com.github.node-gradle.node`; Spring Boot 4.2.1, MockMvcTester, Cucumber.

**Spec:** `docs/superpowers/specs/2026-12-23-back-office-ui-design.md`

## Global Constraints

- One branch, `back-office-ui`, merged once at parity; every task leaves `./gradlew build` green.
- `./gradlew build` stays the one command: it builds, lints and tests the front end (Node downloaded and pinned by the plugin, no global Node needed in CI).
- Library versions: latest stable at build time, pinned in `package.json` + `package-lock.json`; the node plugin version goes in `gradle/libs.versions.toml`.
- TypeScript `strict: true`. No `dangerouslySetInnerHTML` anywhere (ESLint rule `react/no-danger` set to error).
- Money is never a float: amounts come from the API as decimal strings and are rounded half-up to the currency's minor units with BigInt, as today's `minorUnits`/`formatMinor`/`decimal` do.
- The list endpoints are app-level (no change to `archetypes/`); existing query parameters keep working.
- Mantine default theme with a light/dark toggle; icons from `@tabler/icons-react`.
- JaCoCo floors in the root `build.gradle.kts` must still pass (Spring 0.99/0.98, e2e 0.46/0.29).
- Conventional Commits; never commit without the user asking (the commit steps below run only when the user has said to commit).

## Review Focus

1. A deep link such as `/orders/<id>` or `/parties/<id>` opened directly (refresh, bookmark) must load the app, while `/api/...` 404s stay ProblemDetail JSON and real files (`/assets/x.js`, `/favicon.svg`) are served as files — pinned in Task 2 (`SpaForwardTest`).
2. A ProblemDetail with a `detail` must reach the user next to the form that caused it (400, 404, 409, 422 with `fact`/`column`), and a non-JSON error (proxy 502) must still show a message — pinned in Task 3 (`client.test.ts`).
3. Money with more digits than the currency (e.g. `"10.005"` GBP) or a zero-digit currency (JPY) must round half-up exactly, and balance due is total minus paid each rounded first — pinned in Task 3 (`money.test.ts`).
4. Empty data: no parties, a party with no addresses or roles, an order with no lines (total `null`) must render "—" rather than crash — pinned in Tasks 4, 6 and 7 tests.
5. Rule playground edits that rename or remove a rule keep or drop its overrides correctly (Phase 13 fix) — pinned in Task 8 (`ruleBlocks.test.ts` port of the `retargetOverrides` cases).

---

### Task 1: List endpoints for the tables

**Files:**
- Modify: `example-spring/src/main/java/dev/archetypes/example/spring/party/JpaPartyManager.java` (add `allParties()`)
- Modify: `example-spring/src/main/java/dev/archetypes/example/spring/product/JpaProductCatalog.java` (add `allProductTypes()`)
- Modify: `example-spring/src/main/java/dev/archetypes/example/spring/web/PartyController.java`, `ProductController.java`, `OrderController.java`
- Create: `example-spring/src/main/java/dev/archetypes/example/spring/web/PartyRowView.java`, `OrderSummaryView.java`
- Test: `example-spring/src/test/java/dev/archetypes/example/spring/web/ListApiTest.java`, and the JPA tests next to `JpaPartyManagerTest` / `JpaProductCatalogTest`
- Test: `example-e2e/src/test/resources/features/journey/back-office-lists.feature`

**Interfaces:**
- Produces (Java): `public List<Party> JpaPartyManager.allParties()` — every party, sorted by `name` case-insensitively, then by seq. `public List<ProductType> JpaProductCatalog.allProductTypes()` — in seq order (reuse the private `findAllByOrderBySeq` stream at line ~172). Orders use the library's `OrderManager.findOrders(ValidityPeriod.ALWAYS)`, reversed for newest first.
- Produces (HTTP, consumed by Task 3):
  - `GET /api/parties` with no parameters → `PartyRowView[]`; `GET /api/parties?q=<text>` → rows whose name contains `text` ignoring case. `record PartyRowView(String id, String kind, String name, String description, List<AddressView> addresses, List<String> roles)` where `roles` is the party's role type names in assignment order (`PartyRelationshipManager.rolesOf(id)` → `type().name()`). Giving `q` together with `name` or `registeredIdentifier` is a 400 (IAE). The existing `name` / `registeredIdentifier` lookups still return `PartyView[]`.
  - `GET /api/products` with no parameters → `ProductView[]` (all); one of `name`/`category`/`catalogIdentifier` still works; two or more is still a 400.
  - `GET /api/orders` → `OrderSummaryView[]` newest first (`dateCreated` desc, then id); `?partyId=<id>` keeps orders where that party plays any role in `parties`. `record OrderSummaryView(String id, String status, PartyRef purchaser, MoneyView total, Instant dateCreated)` — `purchaser` from `parties.get(PURCHASER)` (null if none), `total` null while unpriced, exactly as `OrderView` does.

- [ ] **Step 1: Write the failing JPA tests**

In the existing JPA test classes: `allPartiesAreSortedByName` (add "bob", "Acme", "carol" → names `Acme, bob, carol`) and `allProductTypesAreInTheOrderAdded`.

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew :example-spring:test --tests '*JpaPartyManagerTest' --tests '*JpaProductCatalogTest'`
Expected: compilation FAIL, `allParties()` / `allProductTypes()` not found.

- [ ] **Step 3: Implement `allParties()` and `allProductTypes()`**

`allParties()` maps `parties.findAll()` through the existing mapper and sorts with `Comparator.comparing(Party::name, String.CASE_INSENSITIVE_ORDER)`; mark both `@Transactional(readOnly = true)` like the other finders.

- [ ] **Step 4: Run them to see them pass**

Same command. Expected: PASS.

- [ ] **Step 5: Write the failing API tests** (`ListApiTest`, MockMvcTester, widget sale recorded as in the other API tests)

```java
@Test void allPartiesWithTheirRoles()        // GET /api/parties → $[*].name sorted; Bob's row has roles ["Employee"] after EmploymentRunner-style setup; $[0].addresses present
@Test void partiesMatchingText()             // GET /api/parties?q=acme → one row, name "Acme Ltd"
@Test void textWithANameIsABadRequest()      // GET /api/parties?q=a&name=Acme Ltd → 400 problem+json
@Test void aPartyWithNoRolesHasAnEmptyList() // new party → roles []
@Test void allProducts()                     // GET /api/products → contains id WIDGET-1
@Test void twoProductFiltersAreStillABadRequest() // ?name=Widget&category=x → 400
@Test void ordersNewestFirstWithPurchaserAndTotal() // two orders placed → $[0].id is the later one; purchaser.name "Acme Ltd"; total.currency "GBP"
@Test void ordersOfOneParty()                // ?partyId=<bob> → only orders where Bob plays a role
@Test void anUnpricedOrderHasNoTotal()       // draft with no lines → total absent/null
```

- [ ] **Step 6: Run them to see them fail**

Run: `./gradlew :example-spring:test --tests '*ListApiTest'`
Expected: FAIL — `GET /api/parties` is 400 "give exactly one of name or registeredIdentifier"; `GET /api/orders` is 405.

- [ ] **Step 7: Implement the endpoints**

`PartyController.find` returns `List<?>`: no params → all rows; `q` → filtered rows; else today's behaviour. Inject `JpaPartyManager` (concrete) for `allParties()` and `PartyRelationshipManager` for roles. `ProductController.find`: zero filters → `allProductTypes()` (inject `JpaProductCatalog`). `OrderController` gets `@GetMapping List<OrderSummaryView> list(@RequestParam(required = false) String partyId)`.

- [ ] **Step 8: Run them to see them pass, then the module**

Run: `./gradlew :example-spring:test`
Expected: PASS (fix any existing test that asserted the old 400 for no parameters — record a ruling if one exists).

- [ ] **Step 9: Cucumber scenarios** in `back-office-lists.feature` with Background "the widget sale has been recorded": all parties listed sorted with roles; `q` search; all products; orders newest first with purchaser and total; orders by `partyId`. Use the existing steps (`When I GET`, `the response JSON has:`, `has N items`).

Run: `./gradlew :example-e2e:test`
Expected: PASS, coverage floors still met.

- [ ] **Step 10: Commit** — `feat: list endpoints for parties, products and orders`

---

### Task 2: The `example-web` module, Gradle wiring and client-route fallback

**Files:**
- Create: `example-web/build.gradle.kts`, `example-web/package.json`, `package-lock.json`, `vite.config.ts`, `tsconfig.json`, `eslint.config.js`, `.prettierrc`, `index.html`, `src/main.tsx`, `src/App.tsx`, `src/layout/Shell.tsx`, `src/test/setup.ts`, `src/App.test.tsx`, `.gitignore` (`node_modules`, `dist`)
- Modify: `settings.gradle.kts` (`include("example-web")`), `gradle/libs.versions.toml` (node plugin), `example-spring/build.gradle.kts`
- Create: `example-spring/src/main/java/dev/archetypes/example/spring/web/SpaForward.java`
- Move: `example-spring/src/main/resources/static/index.html` → `static/legacy.html`
- Modify: `example-spring/src/test/java/.../web/DemoPageTest.java`, `example-spring/src/test/js/rule-blocks.check.mjs` (path), `example-e2e/.../page/demo-page.feature`
- Test: `example-spring/src/test/java/.../web/SpaForwardTest.java`

**Interfaces:**
- Produces: npm scripts `dev` (Vite on 5173, proxy `/api` → `http://localhost:8080`), `build` (`tsc -b && vite build` → `dist/`), `test` (`vitest run`), `lint` (`eslint . && prettier --check .`).
- Produces: Gradle tasks `:example-web:npm_run_build`, `npm_run_lint`, `npm_run_test`; `check` depends on lint and test; a consumable configuration `webDist` whose artifact is `dist/` built by `npm_run_build`.
- Produces: routes `/parties`, `/parties/:id`, `/products`, `/products/:id`, `/orders`, `/orders/:id`, `/rules`; `/` redirects to `/parties`. `Shell` is a Mantine `AppShell` with the sidebar (NavLink per section), header with a light/dark toggle, footer slot for `<About/>` (filled in Task 3). Each section is a placeholder `Title` until its task.

- [ ] **Step 1: Write the failing fallback test** (`SpaForwardTest`, `@SpringBootTest(RANDOM_PORT)`, real HTTP as `DemoPageTest` does)

```java
@Test void aClientRouteServesTheApp()      // GET /orders/123 → 200 text/html containing <div id="root">
@Test void aNestedClientRouteServesTheApp() // GET /parties/abc → same
@Test void anUnknownApiPathIsStillJson404() // GET /api/nope → 404 application/problem+json
@Test void aFileIsServedAsAFile()           // GET /legacy.html → 200 containing "Enterprise Archetypes demo"
@Test void aMissingFileIs404()              // GET /assets/missing.js → 404
```

- [ ] **Step 2: Run it to see it fail**

Run: `./gradlew :example-spring:test --tests '*SpaForwardTest'`
Expected: FAIL — `/orders/123` is 404.

- [ ] **Step 3: Scaffold the app and wire Gradle**

`npm create vite@latest` (react-ts) inside `example-web/`, add Mantine + router + query + test/lint deps, `App.tsx` with the routes and `Shell`. In `example-web/build.gradle.kts`: apply the node plugin with `download = true`, a pinned Node LTS `version`, `npmInstallCommand = "ci"`; register inputs/outputs on the npm tasks (`src/**`, config files → `dist/`) so they are up to date when nothing changed; `tasks.check { dependsOn("npm_run_lint", "npm_run_test") }`; the `webDist` configuration with `artifacts.add("webDist", file("dist")) { builtBy("npm_run_build") }`. In `example-spring/build.gradle.kts`: a resolvable `web` configuration depending on `project(path = ":example-web", configuration = "webDist")`, and `tasks.processResources { from(web) { into("static") } }` (no cross-project task references). Move the old page to `static/legacy.html`.

- [ ] **Step 4: Implement `SpaForward`**

A `@Controller` with `@GetMapping({"/{path:[^\\.]*}", "/{path:^(?!api$)[^\\.]*}/**"})` returning `"forward:/index.html"` — any path whose first segment isn't `api` and whose last segment has no dot. If the `/**` pattern form is rejected by the PathPattern parser, implement it as a `WebMvcConfigurer` resource handler for `/**` whose `PathResourceResolver` falls back to `index.html` for dot-less non-`/api` paths; ledger which one was used.

- [ ] **Step 5: Write the app smoke test** (`src/App.test.tsx`)

Render `App` in a `MemoryRouter` at `/` → sidebar links "Parties", "Products & prices", "Orders", "Rules" present and the Parties heading shown (redirect); at `/rules` → Rules heading. Run `npm test` from `example-web/` and see it pass after the shell exists (watch it fail first by asserting before `Shell` renders the links).

- [ ] **Step 6: Point the old tests at the legacy page**

`DemoPageTest.page()` and `hasARulesTab` read `/legacy.html`; add `theRootServesTheApp` (`/` → 200 html containing `<div id="root">`). `rule-blocks.check.mjs` reads `static/legacy.html`. `demo-page.feature`: keep "The root serves the demo page" and add "A client route serves the app" (`When I GET "/orders/anything"` → 200, `Content-Type` ends with `UTF-8` or starts with `text/html`).

- [ ] **Step 7: Run everything**

Run: `./gradlew build`
Expected: BUILD SUCCESSFUL; `example-web` lint and tests ran; `example-spring/build/resources/main/static/index.html` is the Vite page.

- [ ] **Step 8: Commit** — `feat: example-web module with the back-office shell`

---

### Task 3: API client, errors, money and the footer

**Files:**
- Create: `example-web/src/api/types.ts`, `client.ts`, `parties.ts`, `products.ts`, `orders.ts`, `roles.ts`, `rules.ts`, `about.ts`
- Create: `example-web/src/lib/money.ts`, `example-web/src/lib/format.ts`
- Create: `example-web/src/components/About.tsx`, `ProblemAlert.tsx`
- Create: `example-web/src/test/server.ts` (MSW `setupServer`, handlers per test)
- Test: `src/api/client.test.ts`, `src/lib/money.test.ts`, `src/components/About.test.tsx`

**Interfaces:**
- Produces `types.ts` mirroring the Java views exactly: `MoneyView {amount: string; currency: string}`, `AddressView`, `PartyView`, `PartyRow` (PartyView fields + `roles: string[]`), `RoleView`, `AssignedResponsibilityView`, `RoleTypeView`, `ProductView`/`PriceView` (`preconditions: RuleSetJson | null`), `OrderView`/`LineView`/`PartyRef`, `OrderSummary`, `RuleTerm`, `RuleSetJson`, `RuleEvaluation`, `SavedRuleSet`, `About`; request types `NewParty`, `NewAddress`, `NewOrder`, `NewOrderEvent`, `NewRuleText`.
- Produces `client.ts`: `class ApiError extends Error { status: number; title?: string; detail?: string; fact?: string; column?: number }`; `getJson<T>(path, params?)`, `send<T>(method, path, body?)` — 204 → `undefined`; non-2xx → `ApiError` from the ProblemDetail, or `"<status> <statusText>"` when the body isn't JSON.
- Produces one function per endpoint (every path the legacy page calls plus the Task 1 lists): `listParties(q?)`, `findPartiesByName(name)`, `getParty(id)`, `addParty(req)`, `addAddress(id, req)`, `partyOrders(id)` (uses `GET /api/orders?partyId=`), `getCapabilities(id)`, `putCapabilities(id, facts)`, `partyRoles(id)`, `giveRole(id, type)`, `getRoleType(name)`, `giveResponsibility(roleId, name)`, `assess(roleId, name, outcome)`; `listProducts()`, `getProduct(id)`, `quote(id, quantity)`; `listOrders()`, `getOrder(id)`, `placeOrder(req)`, `sendOrderEvent(id, event)`; `parseRule(req)`, `evaluateRules(ruleSet, context)`, `listRuleSets()`, `getRuleSet(id)`, `saveRuleSet(name, ruleSet)`, `replaceRuleSet(id, name, ruleSet)`, `deleteRuleSet(id)`; `getAbout()`. Every path literal lives in `src/api/*.ts` (Task 9's `DemoPageTest` reads them from there).
- Produces `money.ts`: `minorUnits(view: MoneyView): Minor`, `formatMinor(m: Minor): string`, `formatMoney(view: MoneyView | null | undefined): string` ("—" for none), `balanceDue(order: {total, amountPaid}): Minor | null`, `decimal(m: Minor): string`, where `type Minor = {units: bigint; digits: number; currency: string}` — same algorithm as the legacy page's functions of those names. `format.ts`: `when(instant?: string | null): string`, `words(constant: string): string`.
- Produces `<ProblemAlert error={unknown} />` (Mantine `Alert`, red, shows `detail ?? title ?? message`, nothing when `error` is null) and `<About/>` (footer text `v<version> · <commit> · started <when>`).

- [ ] **Step 1: Write the failing tests**

`money.test.ts` (port the cases implied by the legacy functions): `"12.5" GBP → 1250n`; `"10.005" GBP → 1001n` (half-up); `"10.004" → 1000n`; `"-3.335" → -334n`; `"7" JPY → digits 0, 7n`; `"7.5" JPY → 8n`; `decimal({units: 3173n, digits: 2}) === "31.73"`; `decimal({units: -5n, digits: 2}) === "-0.05"`; `balanceDue({total:{amount:"10.005",currency:"GBP"}, amountPaid:{amount:"0.004",currency:"GBP"}}).units === 1001n`; `formatMoney(null) === "—"`.
`client.test.ts` (MSW): a 409 ProblemDetail → `ApiError` with status 409 and `detail`; a 422 with `fact: "isMember"` → `error.fact === "isMember"`; a 400 with `column: 7` → `error.column === 7`; a 502 with an HTML body → message `"502 Bad Gateway"`; 204 → `undefined`; `listParties("ac")` requests `/api/parties?q=ac`.
`About.test.tsx`: renders `v0.4.0` and the commit from a mocked `/api/about`.

- [ ] **Step 2: Run them to see them fail**

Run (in `example-web/`): `npm test`
Expected: FAIL — modules not found.

- [ ] **Step 3: Implement** `types.ts`, `client.ts`, the endpoint modules, `money.ts`, `format.ts`, `ProblemAlert`, `About` (TanStack Query `useQuery`), and put `<About/>` in the shell footer. Wrap the app in `QueryClientProvider` and Mantine `Notifications` in `main.tsx`.

- [ ] **Step 4: Run them to see them pass**

Run: `npm test && npm run lint`
Expected: PASS.

- [ ] **Step 5: Run the build** — `./gradlew build` → BUILD SUCCESSFUL.

- [ ] **Step 6: Commit** — `feat: typed API client, exact money and errors for the back office`

---

### Task 4: Parties list and Add party

**Files:**
- Create: `example-web/src/parties/PartiesPage.tsx`, `AddPartyForm.tsx`, `addresses.ts`
- Test: `src/parties/PartiesPage.test.tsx`, `AddPartyForm.test.tsx`, `addresses.test.ts`

**Interfaces:**
- Consumes: `listParties`, `addParty` (Task 3).
- Produces: `/parties` page; `addressesFrom(values: AddressFields): NewAddress[]` in `addresses.ts` — the legacy page's `addressesFrom` rules (postal only when line, city or post code is filled; phone; email), reused by Task 5's add-address form.

- [ ] **Step 1: Write the failing tests**

`PartiesPage.test.tsx` (MSW serving three rows): table shows name, kind ("person"/"organization" via `words`), first address text or "—", roles joined; typing "ac" in the search box filters to Acme (client-side filter on the fetched list; `q` stays for API users); the kind filter "Organization" hides people; clicking a row navigates to `/parties/<id>`; an empty list shows "No parties yet".
`AddPartyForm.test.tsx`: person needs first and last name, organization needs a name (Mantine `useForm` validation messages before any request); a 400 ProblemDetail shows in a `ProblemAlert`; success closes the modal, shows a notification "Added <name>", invalidates the parties query and navigates to the new party.
`addresses.test.ts`: port the Phase 12 cases — empty postal fields give no postal address; phone and email each become one address.

- [ ] **Step 2: Run them to see them fail** — `npm test` → FAIL, modules missing.

- [ ] **Step 3: Implement** the page (Mantine `Table`, `TextInput` with search icon, `SegmentedControl` All/Person/Organization, "Add party" button opening a `Modal` with `AddPartyForm`); the form mirrors today's fields (kind, names, description, postal lines/city/region/post code/country, phone, email).

- [ ] **Step 4: Run them to see them pass** — `npm test && npm run lint` → PASS.

- [ ] **Step 5: Commit** — `feat: parties table and add-party form`

---

### Task 5: Party details — addresses, roles and responsibilities, orders

**Files:**
- Create: `example-web/src/parties/PartyPage.tsx`, `AddressesCard.tsx`, `RolesCard.tsx`, `RoleCard.tsx`, `facts.ts`
- Test: `src/parties/PartyPage.test.tsx`, `RoleCard.test.tsx`, `facts.test.ts`

**Interfaces:**
- Consumes: `getParty`, `addAddress`, `addressesFrom` (Task 4), `getCapabilities`, `putCapabilities`, `partyRoles`, `giveRole`, `getRoleType`, `giveResponsibility`, `assess`, `partyOrders`.
- Produces: `/parties/:id`; `parseFacts(text: string): Record<string, string | number | boolean>` and `factsText(facts): string` in `facts.ts` (legacy `parseFacts`/`factsText`, `"age=34, member=true"` format).

- [ ] **Step 1: Write the failing tests**

`facts.test.ts`: `parseFacts("age=34, member=true, city=Leeds")` → `{age: 34, member: true, city: "Leeds"}`; `factsText` round-trips it; a malformed pair (`"age"`) throws `Error` with a message naming it.
`PartyPage.test.tsx`: shows name, kind, description, registered identifiers, every address with uses and validity; "Add address" posts and refreshes; capabilities show as text and Save PUTs the parsed facts; "Give role" with type "Employee" posts and a 409 MissingFact shows its detail; orders table lists `partyOrders` rows linking to `/orders/:id`; a party with no addresses, roles or orders shows an empty state for each; unknown id (404) shows "No party <id>".
`RoleCard.test.tsx`: shows role type, relationships, each assigned responsibility with period and outcome; "Give" a responsibility posts its name; "Assess" posts the outcome and shows the result.

- [ ] **Step 2: Run them to see them fail** — `npm test` → FAIL.

- [ ] **Step 3: Implement** with Mantine `Card`s / `Tabs` inside the detail page; every action the legacy `showRoles`/`roleCard`/`addressesSection`/`listOrders` offer is present.

- [ ] **Step 4: Run them to see them pass** — `npm test && npm run lint` → PASS.

- [ ] **Step 5: Commit** — `feat: party details with addresses, roles and orders`

---

### Task 6: Products and prices

**Files:**
- Create: `example-web/src/products/ProductsPage.tsx`, `ProductPage.tsx`, `ruleSetText.ts`
- Test: `src/products/ProductsPage.test.tsx`, `ProductPage.test.tsx`, `ruleSetText.test.ts`

**Interfaces:**
- Consumes: `listProducts`, `getProduct`, `quote`, `formatMoney`, `when`.
- Produces: `/products`, `/products/:id`; `ruleSetText(set: RuleSetJson): string` — each rule as `name: <infix>` (legacy `infix` + `ruleSet`; Task 8's `ruleText` may replace `infix` once it exists — keep one implementation, ledger it).

- [ ] **Step 1: Write the failing tests**

`ruleSetText.test.ts`: the seeded "volume discount" set → `"tenOrMore: quantityOrdered >= 10"`; the "weekday member" set → `"member: isMember AND NOT isWeekend; early: orderDate < @2027-01-01T00:00:00Z"`.
`ProductsPage.test.tsx`: table of name, id, number of prices; search filters by name; row click → `/products/WIDGET-1`; empty list state.
`ProductPage.test.tsx`: prices table with amount (`formatMoney`), valid from/to ("—" when open) and rule text ("for everyone" when `preconditions` is null); quote form with quantity 12 lists the applying prices cheapest first; quantity 0 is a validation error before any request; a 400 (rule needs a fact a quote doesn't give) shows its detail.

- [ ] **Step 2: Run them to see them fail** — `npm test` → FAIL.

- [ ] **Step 3: Implement** the two pages.

- [ ] **Step 4: Run them to see them pass** — `npm test && npm run lint` → PASS.

- [ ] **Step 5: Commit** — `feat: products table, prices and quotes`

---

### Task 7: Orders — list, New order, lifecycle

**Files:**
- Create: `example-web/src/orders/OrdersPage.tsx`, `NewOrderForm.tsx`, `OrderPage.tsx`, `lifecycle.ts`
- Test: `src/orders/OrdersPage.test.tsx`, `NewOrderForm.test.tsx`, `OrderPage.test.tsx`, `lifecycle.test.ts`

**Interfaces:**
- Consumes: `listOrders`, `getOrder`, `placeOrder`, `sendOrderEvent`, `listParties`, `listProducts`, `balanceDue`, `decimal`, `formatMinor`.
- Produces: `/orders`, `/orders/:id`; `actionsFor(order: OrderView): OrderAction[]` in `lifecycle.ts` where `type OrderAction = {label: string; event: NewOrderEvent; primary?: boolean}` — the legacy `lifecycle` rules: an order still opening offers only "Open the order" (`{type:"OPEN"}`); otherwise "Despatch N outstanding" (`DESPATCH`, `despatchIdentifier: "D-" + Date.now()`, a line per outstanding line) when any are outstanding, "Take payment of <due>" (`ACCEPT_PAYMENT`, `amount: decimal(due)`, `currency`) when due > 0, "Close the order" (`CLOSE`), "Cancel the order" (`CANCEL`, reason `"cancelled from the back office"`), each enabled exactly when the legacy page enables it.

- [ ] **Step 1: Write the failing tests**

`lifecycle.test.ts`: an opening order → one action "Open the order"; an open order with 12 outstanding and £31.73 due → labels include "Despatch 12 outstanding" and "Take payment of £31.73" with `amount: "31.73"`; nothing outstanding → no despatch; nothing due → no payment action.
`OrdersPage.test.tsx`: rows show short id, purchaser name ("—" if none), status in words, total via `formatMoney` ("—" for null), date; newest first as served; row click → `/orders/:id`.
`NewOrderForm.test.tsx`: vendor and customer are `Select`s fed by `listParties`, product a `Select` fed by `listProducts`, quantity ≥ 1, VAT rate, channel; submit posts the legacy request shape (`kind: "SALES"`, parties `VENDOR`/`PAYMENT_RECEIVER` = vendor, `ORDER_INITIATOR`/`PURCHASER` = customer, `orderReceiver` = customer, one line with `taxes: [{type:"VAT", rate}]`) and navigates to the new order; a 400 (e.g. missing address) shows its detail.
`OrderPage.test.tsx`: lines (product, description, ordered, outstanding, unit price), parties by role, total / paid / balance; clicking an action posts its event and re-renders from the response; a 409 refusal shows its detail and leaves the order as it was.

- [ ] **Step 2: Run them to see them fail** — `npm test` → FAIL.

- [ ] **Step 3: Implement** the pages; "New order" opens a `Modal` from `/orders` (and from a party page, prefilled customer).

- [ ] **Step 4: Run them to see them pass** — `npm test && npm run lint` → PASS.

- [ ] **Step 5: Commit** — `feat: orders table, new order and lifecycle actions`

---

### Task 8: Rule playground

**Files:**
- Create: `example-web/src/rules/ruleBlocks.ts` (pure), `RulesPage.tsx`, `RuleCard.tsx`, `Block.tsx`, `FactsForm.tsx`, `OverridesForm.tsx`, `usePlayground.ts`
- Test: `src/rules/ruleBlocks.test.ts`, `RulesPage.test.tsx`

**Interfaces:**
- Consumes: `parseRule`, `evaluateRules`, `listRuleSets`, `getRuleSet`, `saveRuleSet`, `replaceRuleSet`, `deleteRuleSet`, `getProduct`, `getRoleType`, `ApiError.column`/`.fact`.
- Produces `ruleBlocks.ts`, typed ports of the legacy pure block (between the `// ---- rule blocks (pure) ----` markers): `type Node` (operator with operands, proposition, variable, number, date, empty slot; each with `position?: number`), `treeOf(terms: RuleTerm[]): Node`, `termsOf(tree: Node): RuleTerm[]` (sets `position`), `ruleText(terms: RuleTerm[]): string`, `closingOf(text: string, open: number): number`, `factsOf(trees: Node[]): Fact[]`, `retargetOverrides(overrides: Override[], from: string, to: string | null): Override[]`, plus the `QUANTIFIERS`, `CONNECTIVES`, `PARSER_SYMBOLS` constants.

- [ ] **Step 1: Write the failing pure tests**

`ruleBlocks.test.ts`: port every case in `example-spring/src/test/js/rule-blocks.check.mjs` as a Vitest `it` (same inputs, same expected texts and trees, including the `retargetOverrides` rename and removal cases), plus the CSV of texts that `RuleApiTest.parsesWhatThePageWrites` parses (so page and server still agree).

- [ ] **Step 2: Run them to see them fail** — `npm test -- ruleBlocks` → FAIL, module missing.

- [ ] **Step 3: Implement `ruleBlocks.ts`** as a faithful typed port; run → PASS.

- [ ] **Step 4: Write the failing screen tests** (`RulesPage.test.tsx`, MSW)

Opening "weekday member" shows two rule cards with block trees and text in step; editing a leaf updates the text; typing text with a syntax error shows the server's message at its `column` and keeps the blocks; Evaluate with facts filled labels each block true/false and the verdict line names the current set; a 422 shows "needs the fact <fact>"; an override on a rule shows "overridden: <why>" and survives renaming the rule; Save as new name posts, Save on an opened set PUTs, a 409 name-taken shows its detail, Delete removes it from the open list; "open the price rules of WIDGET-1" and "open the Employee role's rules" load from `getProduct` / `getRoleType` as today.

- [ ] **Step 5: Run them to see them fail** — `npm test -- RulesPage` → FAIL.

- [ ] **Step 6: Implement** the page with Mantine (`Select` to open, `Card` per rule, `Menu` for each block's choices, `Badge` true/false per block, `TextInput` for the rule text, facts and overrides forms).

- [ ] **Step 7: Run them to see them pass** — `npm test && npm run lint` → PASS.

- [ ] **Step 8: Commit** — `feat: rule playground in the back office`

---

### Task 9: Parity — remove the old page, final checks, docs

**Files:**
- Delete: `example-spring/src/main/resources/static/legacy.html`, `example-spring/src/test/js/rule-blocks.check.mjs`
- Modify: `example-spring/src/test/java/.../web/DemoPageTest.java`, `example-e2e/.../page/demo-page.feature`
- Modify: `ROADMAP.md`, `README.md` (how to run the UI: `./gradlew :example-spring:bootRun`, or `npm run dev` in `example-web/` for live reload)

**Interfaces:**
- Consumes: every `src/api/*.ts` path literal (Task 3).

- [ ] **Step 1: Rewrite `DemoPageTest` for the app**

`theRootServesTheApp` (as Task 2); `clientRoutesFallBackToTheApp` (`/rules`, `/orders/x`); `theAppCallsOnlyTheApiThatExists` — collect `API_PATH` matches from every file under `../example-web/src/api/` (resolve from the project dir; `Files.walk`), assert the set equals the list of paths the client uses (`/api/about`, `/api/parties`, `/api/parties/`, `/api/orders`, `/api/orders/`, `/api/products`, `/api/products/`, `/api/role-types/`, `/api/roles/`, `/api/rules/parse`, `/api/rules/evaluate`, `/api/rule-sets`, `/api/rule-sets/` — adjust to the real client and ledger differences), and keep the live checks (Acme by name, WIDGET-1, a 404 is problem+json, `GET /api/parties`, `/api/products`, `/api/orders` are 200); `theLegacyPageIsGone` (`/legacy.html` → 404).

- [ ] **Step 2: Run it to see `theLegacyPageIsGone` fail** — `./gradlew :example-spring:test --tests '*DemoPageTest'` → FAIL (200).

- [ ] **Step 3: Delete `legacy.html` and the node check; update `demo-page.feature`** (root serves the app; a client route serves the app; drop anything legacy).

- [ ] **Step 4: Run everything** — `./gradlew build` → BUILD SUCCESSFUL, coverage floors met.

- [ ] **Step 5: Docs.** ROADMAP: a "Phase 14: Back-office UI" section (what was built, the list endpoints, how the front end is built); renumber "Next" to Phases 15–19; fix the stale Status line (Phase 13 merged in PR #46, v0.4.0 released; Phase 14 built on `back-office-ui`). README: running the UI.

- [ ] **Step 6: Manual browser check** with `./gradlew :example-spring:bootRun` at `http://localhost:8080`: every screen in light and dark; add a party with addresses; give the Employee role and a responsibility, assess it; place an order from Acme to Bob and take it through open → despatch → payment → close; quote WIDGET-1 at 12; open, edit, evaluate, save and delete a rule set; refresh on `/orders/<id>`; back button; no console errors.

- [ ] **Step 7: Commit** — `feat: back-office UI replaces the demo page` (not `feat!`: no API is removed).

---

## GitHub tracking (done at plan time, not a task)

Milestone "Phase 14: Back-office UI" with one issue per task above; existing milestones renamed Phase 14→15 (CRM), 15→16 (Inventory), 16→17 (order events), 17→18 (quantity and money), 18→19 (kitchen).
