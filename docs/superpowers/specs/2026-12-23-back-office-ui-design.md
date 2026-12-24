# Back-office UI in React — design

Date: 2026-12-23. Follows Phase 13 (v0.4.0).

## Intent

The demo page (one 1,320-line plain-JS `index.html`, five tabs) works but looks clunky and dated. The user wants
**something people actually use**: a small business's back office over the library's data — customers and
suppliers, products and prices, orders, rules — with a modern look. It stays the place every library feature is
shown through the Spring app (project rule, 2026-12-23).

## Goals

- A React app that replaces `static/index.html`, with **feature parity** with today's page: find and open parties
  (addresses, roles and responsibilities, their orders), add a party with addresses, find products and see prices
  with their rule sets and quotes, place an order and move it through its lifecycle, and the rule playground.
- A back-office shape: a sidebar (Parties, Products & prices, Orders, Rules), each section a
  searchable table that opens a detail view; forms that validate as you type and show the server's ProblemDetail
  next to the field or at the top.
- Real URLs for every screen (bookmarkable, back button works).
- One deployable: Gradle builds the front end into the Spring jar, so CI, the GHCR image and Render stay as they are.

## Non-goals

- New business features beyond parity and the list endpoints below (no dashboard charts, no editing of existing
  products or role types, no authentication).
- Changing the library's archetypes. The list endpoints are app-level.
- Server-side rendering, or a separate front-end deployment.

## Anti-goals

- A page that looks modern but loses something today's page can do.
- Data turned into markup (no `dangerouslySetInnerHTML`): React's text rendering keeps today's Decision 4.
- A front end that the Gradle build can't build and test on its own (`./gradlew build` stays the one command).

## Approaches

1. **React + TypeScript + Vite + Mantine (chosen).** A complete component library: data tables, forms with
   validation, date pickers, AppShell sidebar layout, notifications, dark mode. Modern out of the box, least UI code
   to own.
2. shadcn/ui + Tailwind: the most current look and full ownership of components, but far more UI code to write and
   maintain for tables and forms.
3. react-admin or Refine: fastest for plain CRUD lists and edit screens, but they fight this API wherever it isn't
   CRUD (order events, roles, the rule playground).

The user chose 1 ("yes, go with Mantine"). The audience is "something people actually use"; the shape is "a small
business back office".

## Design

### Build and serving

- New Gradle module **`example-web/`** holding the front end (`package.json`, Vite, TypeScript strict). The
  node-gradle plugin downloads a pinned Node, runs `npm ci`, `npm run lint`, `npm test` and `npm run build`; `check`
  depends on lint and test, so `./gradlew build` covers the front end.
- `example-spring` takes `example-web`'s `dist/` as a resource folder served at `/` (copied into
  `build/resources/main/static`), so the jar, the Jib image and Render are unchanged. The old `static/index.html` is
  deleted once parity is reached.
- Spring forwards any non-`/api`, non-file path (no dot in the last segment) to `index.html`, so client routes such
  as `/orders/123` load the app.
- Local development: `npm run dev` (Vite on 5173) proxies `/api` to `bootRun` on 8080.

### Stack inside the app

- React (current major), React Router for routes, Mantine (core, form, dates, notifications) with its default theme
  and a light/dark toggle, Mantine's table components for lists (no extra data-grid library), TanStack Query for
  fetching and caching API calls.
- A small typed API client (`src/api/`) with one function per endpoint and TypeScript types matching the API's
  views; a ProblemDetail becomes a typed error the forms show.
- Money stays exact: amounts are shown from the API's decimal strings with today's half-up rounding logic, never via
  floating point.

### Screens and routes

- `/` → redirects to `/parties`. The footer shows version and commit from `/api/about`, as today.
- `/parties` — table of parties (name, kind, first address, roles), search box and a kind filter (person /
  organization); one table, not split into customers and suppliers, since the demo's parties play many roles
  (employer, employee, order roles) *(my call)*; "Add party" opens a form (person or
  organization, postal address, phone, email). `/parties/:id` — details, addresses (add one), roles and
  responsibilities (as today's role cards), orders.
- `/products` — table of product types (name, catalogue id, number of prices) — no "lowest price" column, since a
  price depends on quantity and its rules *(my call)*; `/products/:id` — prices with their rule
  sets shown as readable text, and a quote by quantity.
- `/orders` — table of orders (id, purchaser — the party in the PURCHASER role —, status, total, date); "New order" is today's Place an order;
  `/orders/:id` — lines, charges, balance, lifecycle actions (today's buttons).
- `/rules` — the rule playground: same behaviour as Phase 13 (blocks and text in step, facts, overrides, evaluate
  with each block labelled true/false, open/save/delete), rebuilt with Mantine components. The pure functions
  (`treeOf`, `termsOf`, `ruleText`, `factsOf`, `retargetOverrides`) move to a TypeScript module with unit tests.

### API additions (app-level, for the tables)

Today parties are found only by name and orders only per party. A back office needs lists:

- `GET /api/parties` with no parameters → all parties, sorted by name; optional `q` matches name, case-insensitive.
- `GET /api/products` with no parameters → all product types (today a search parameter is required).
- `GET /api/orders` → all orders, newest first; optional `partyId`.
- Each returns a plain list (the demo's data is small); paging is left out until it is needed.
- List rows carry what the table shows, so the client makes one call per table, not one per row *(my call)*:
  `GET /api/parties` rows are `PartyView` plus `roles` (role type names); `GET /api/orders` rows are a summary (id,
  purchaser id and name, status, total as `MoneyView`, created date). Products use `ProductView` as it is.
- Built from the JPA managers' repositories; existing parameters keep working. Each gets MockMvc tests and a
  Cucumber scenario.

### Testing

- Front end: Vitest + React Testing Library for components and screens, with the API mocked at the network edge
  (MSW); unit tests for the rule-block functions and money formatting (porting `rule-blocks.check.mjs`).
- `DemoPageTest` becomes "the root serves the app, client routes fall back to it, and the bundle calls only API
  paths that exist" (paths read from the API client's source, not the bundle). `demo-page.feature` keeps checking
  `/` and adds a client-route fallback scenario.
- A manual browser check of every screen before merge, as with earlier phases.

### Delivery

A new "Phase 14: Back-office UI"; CRM, inventory, order events, quantity and money, and the kitchen example move to
Phases 15–19. **Built on one feature branch and merged once, at parity** *(my call)*: every push to main redeploys
Render, so a half-built app never goes live and the old page and the new app never share `/`. Inside the branch
every task leaves `./gradlew build` green; the old page moves to `/legacy.html` for side-by-side checking while the branch is built, and is deleted in the last task.

## Left to the builder

- Exact library versions (latest stable at build time, pinned in `package.json` and the lockfile), lint rules
  (ESLint + Prettier defaults), folder layout inside `src/`.
- Visual details within Mantine's default theme: spacing, icons (Tabler icons, which Mantine uses), colours.
- How the role cards and order lifecycle are laid out within the detail views, as long as every action today's page
  offers is there.
