# Clean-and-light refresh Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Restyle the back office to mockup B (clean and light), add an Overview page at `/`, and fix the two Rules page problems from #59.

**Architecture:** Front end only (`example-web`). A Mantine theme in `src/theme.ts`, a reworked `Shell` (icon sidebar, centred `Container`), a shared `PageHeader` used by every page, a new `src/overview/OverviewPage.tsx` built from existing list endpoints, and a `PlaygroundProvider` context so the Rules playground outlives its route.

**Tech Stack:** React 19, Mantine 9.9.1, TanStack Query, react-router, Vitest + Testing Library + MSW, `@tabler/icons-react`.

**Spec:** `docs/superpowers/specs/2026-12-24-clean-light-refresh-design.md`

## Global Constraints

- No change to the API, the library or the Spring app; the Overview uses only `/api/parties`, `/api/orders`, `/api/cases`, `/api/rule-sets` through the existing `src/api/*.ts` functions (`listParties`, `listOrders`, `listCases`, `listRuleSets`). `DemoPageTest`'s path set stays unchanged.
- No new npm dependency. Mantine stays; icons come from `@tabler/icons-react` (already a dependency).
- Look B: off-white sidebar (about `#fafafa`) with a thin right border; active entry a white pill with a hairline ring and semibold text; content centred in a Mantine `Container` (size `lg`); 1px light borders, ~8px radius, no heavy shadows; primary buttons near-black in light mode with a suitable light variant in dark mode.
- Dark mode keeps working.
- Every task leaves `./gradlew build` green (it runs the web tests, lint and type check through the Gradle build).
- Commits use Conventional Commits (`feat:`, `fix:`, `style:` …).

## Review Focus

- An Overview list request fails (one of four): the other tiles still show their counts and the failed one shows a dash, not a blank page or an endless spinner.
- No cases yet: "Recent cases" says "No cases yet." instead of an empty table.
- Leaving `/rules` mid-edit and coming back must not re-open "weekday member" over the user's work (the start-up loader must run only once per app session).
- Evaluate fails with a missing fact (422): the message appears next to the Evaluate button, not only at the top.
- Dark mode: the near-black primary button must stay readable on the dark background.

---

### Task 1: Theme, shell and page header

**Files:**
- Create: `example-web/src/theme.ts`, `example-web/src/layout/PageHeader.tsx`
- Modify: `example-web/src/App.tsx` (pass `theme`), `example-web/src/layout/Shell.tsx`, and the 9 pages with a `Title order={2}`: `parties/PartiesPage.tsx`, `parties/PartyPage.tsx`, `products/ProductsPage.tsx`, `products/ProductPage.tsx`, `orders/OrdersPage.tsx`, `orders/OrderPage.tsx`, `cases/CasesPage.tsx`, `cases/CasePage.tsx`, `rules/RulesPage.tsx`
- Test: `example-web/src/layout/Shell.test.tsx`, `example-web/src/layout/PageHeader.test.tsx`

**Interfaces:**
- Produces: `export const theme: MantineThemeOverride` in `src/theme.ts`; `export function PageHeader(props: { title: ReactNode; subtitle?: ReactNode; badges?: ReactNode; actions?: ReactNode }): JSX.Element` rendering the title as an `h2` (`Title order={2}`), badges inline after it, subtitle dimmed under it, actions right-aligned; the `Shell` sections list gains `{ to: "/", label: "Overview" }` first, active only when `pathname === "/"`.

- [ ] **Step 1: Write the failing tests**

In `Shell.test.tsx` add:
```tsx
it("lists Overview first and highlights it only at /", () => {
  renderShell("/");
  const links = screen.getAllByRole("link");
  expect(links[0]).toHaveAccessibleName("Overview");
  expect(links[0]).toHaveAttribute("data-active", "true");
});
it("does not highlight Overview under another section", () => {
  renderShell("/orders");
  expect(screen.getByRole("link", { name: "Overview" })).not.toHaveAttribute("data-active");
});
it("centres the page content in a width-limited container", () => {
  renderShell("/parties");
  expect(screen.getByText("content").closest(".mantine-Container-root")).not.toBeNull();
});
```
In `PageHeader.test.tsx`: `it("shows the title as a heading, the subtitle and the actions")` renders `<PageHeader title="Orders" subtitle="Every order" actions={<button>New order</button>} />` inside `MantineProvider` and expects `getByRole("heading", { level: 2, name: "Orders" })`, `getByText("Every order")` and `getByRole("button", { name: "New order" })`.

- [ ] **Step 2: Run them to verify they fail**

Run: `cd example-web && npx vitest run src/layout`
Expected: FAIL (no Overview link; no Container; `PageHeader` module not found).

- [ ] **Step 3: Implement**

`theme.ts`: Mantine theme for look B (a near-black primary colour scale with a lighter shade for dark mode via `primaryShade: { light, dark }`, `defaultRadius: "md"`, light default borders). `Shell.tsx`: each section gets a Tabler icon (`IconLayoutDashboard`, `IconUsers`, `IconTag`, `IconReceipt`, `IconHeadset`, `IconListCheck`) as `leftSection`; navbar off-white with a right border, active pill as in Global Constraints (styles via a CSS module `Shell.module.css` or `styles`/`classNames` props, in light and dark); `<AppShell.Main>` wraps `<Outlet />` in `<Container size="lg">`. Replace each page's title row with `PageHeader`, moving that row's buttons into `actions` and its status badges into `badges`, without changing any visible text or button labels.

- [ ] **Step 4: Run the tests**

Run: `cd example-web && npx vitest run`
Expected: all pass (existing page tests still find their headings and buttons).

- [ ] **Step 5: Commit**

```bash
git add example-web/src
git commit -m "style: clean and light theme, icon sidebar and shared page header"
```

### Task 2: Overview page

**Files:**
- Create: `example-web/src/overview/OverviewPage.tsx`, `example-web/src/overview/OverviewPage.test.tsx`
- Modify: `example-web/src/App.tsx` (index route renders `<OverviewPage />` instead of `<Navigate to="/parties" replace />`), `example-web/src/App.test.tsx`

**Interfaces:**
- Consumes: `listParties()`, `listOrders()`, `listCases()`, `listRuleSets()` from `src/api/*`; `PageHeader` from Task 1.
- Produces: `export function OverviewPage(): JSX.Element`.

Content: `PageHeader title="Overview" subtitle="What's happening in the shop"`; four tiles in a `SimpleGrid` (`cols={{ base: 2, sm: 4 }}`) labelled exactly "Parties", "Open orders", "Open cases", "Rule sets"; open orders = status `OPEN` or `INITIALIZING`; open cases = `open === true`. Below, a bordered card "Recent cases": up to 5 cases, newest `start` first, columns Title (link to `/cases/:id`), Raised by (`raisedBy.partyName`), Status (badge Open/Closed). Each tile uses its own query (query keys `["parties"]`, `["orders"]`, `["cases"]`, `["rule-sets"]`, matching the keys other pages already use for these lists) so a failure shows "–" for that tile only.

- [ ] **Step 1: Write the failing tests** (`OverviewPage.test.tsx`, MSW handlers for the four endpoints)

```tsx
it("counts parties, open orders, open cases and rule sets", async () => {
  // 3 parties; orders OPEN, CLOSED, INITIALIZING; cases one open, one closed; 2 rule sets
  render(...);
  expect(await within(tile("Parties")).findByText("3")).toBeInTheDocument();
  expect(within(tile("Open orders")).getByText("2")).toBeInTheDocument();
  expect(within(tile("Open cases")).getByText("1")).toBeInTheDocument();
  expect(within(tile("Rule sets")).getByText("2")).toBeInTheDocument();
});
it("lists the five newest cases, newest first, linking to each case", ...); // 6 cases → 5 rows, first row is the newest title, link href "/cases/<id>"
it("says so when there are no cases yet", ...); // cases [] → "No cases yet."
it("shows a dash for a tile whose list fails and keeps the others", ...); // /api/orders → 500; "Open orders" tile shows "–", "Parties" still "3"
```
(`tile(label)` = the element with `data-tile={label}`; give each tile that attribute.) In `App.test.tsx` change the first test to "opens on the Overview": `renderAt("/")` expects heading "Overview" and the sidebar links including "Overview"; add MSW handlers for `/api/orders`, `/api/cases`, `/api/rule-sets` returning `[]`.

- [ ] **Step 2: Run them to verify they fail**

Run: `cd example-web && npx vitest run src/overview src/App.test.tsx`
Expected: FAIL (module not found / heading "Parties" instead of "Overview").

- [ ] **Step 3: Implement `OverviewPage` and the index route**

- [ ] **Step 4: Run all web tests**

Run: `cd example-web && npx vitest run`
Expected: all pass.

- [ ] **Step 5: Commit**

```bash
git add example-web/src
git commit -m "feat: overview page with counts and recent cases"
```

### Task 3: Rules feedback next to the button that caused it

**Files:**
- Modify: `example-web/src/rules/RulesPage.tsx`
- Test: `example-web/src/rules/RulesPage.test.tsx`

**Interfaces:** none new. `attempt(what, work)` already records `what`; keep the last action's name (e.g. `const [feedbackFor, setFeedbackFor] = useState<string | null>(null)`) and render the error/notice block (the `error.fact` alert, `ProblemAlert`, the green notice) directly under the Evaluate row when `feedbackFor === "evaluate"`, otherwise where it is today (under Open).

- [ ] **Step 1: Write the failing test**

```tsx
it("shows an evaluation problem next to the Evaluate button", async () => {
  // reuse the 422 missing-fact setup of "names the missing fact of a 422"
  ...click Evaluate...
  const alert = await screen.findByRole("alert");
  const evaluate = screen.getByRole("button", { name: "Evaluate" });
  expect(evaluate.compareDocumentPosition(alert) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
});
```
Also assert in the existing save test that the "Saved …" status still appears before the Evaluate button (`DOCUMENT_POSITION_PRECEDING`).

- [ ] **Step 2: Run to verify it fails**

Run: `cd example-web && npx vitest run src/rules/RulesPage.test.tsx`
Expected: FAIL (alert precedes the button).

- [ ] **Step 3: Implement** as in Interfaces.

- [ ] **Step 4: Run** `cd example-web && npx vitest run` — Expected: all pass.

- [ ] **Step 5: Commit**

```bash
git add example-web/src/rules
git commit -m "fix: show the rules evaluation result next to the Evaluate button"
```

### Task 4: Rules playground survives navigation

**Files:**
- Create: `example-web/src/rules/PlaygroundContext.tsx`
- Modify: `example-web/src/App.tsx` (wrap `<Routes>` in `<PlaygroundProvider>`), `example-web/src/rules/RulesPage.tsx`, `example-web/src/rules/RulesPage.test.tsx` (render helper wraps in `PlaygroundProvider`)
- Test: `example-web/src/App.test.tsx`

**Interfaces:**
- Consumes: `usePlayground()` / `PlaygroundApi` from `usePlayground.ts`.
- Produces: `export function PlaygroundProvider({ children }: { children: ReactNode }): JSX.Element` (calls `usePlayground()` once and also holds a `started` flag); `export function usePlaygroundContext(): PlaygroundApi & { started: boolean; markStarted: () => void }` throwing if used outside the provider. `RulesPage` uses it instead of `usePlayground()` and replaces its `useRef` start guard with `started`/`markStarted`, so "weekday member" loads only on the first visit.

- [ ] **Step 1: Write the failing test** (`App.test.tsx`)

```tsx
it("keeps the rule set being built when leaving Rules and coming back", async () => {
  // MSW: /api/rule-sets → [] so Rules starts a new set; /api/products/WIDGET-1 and /api/role-types/Employee → 404
  renderAt("/rules");
  const name = await screen.findByLabelText("Rule set name");
  await userEvent.clear(name);
  await userEvent.type(name, "kept");
  await userEvent.click(screen.getByRole("link", { name: "Parties" }));
  await userEvent.click(screen.getByRole("link", { name: "Rules" }));
  expect(await screen.findByLabelText("Rule set name")).toHaveValue("kept");
});
```

- [ ] **Step 2: Run to verify it fails**

Run: `cd example-web && npx vitest run src/App.test.tsx`
Expected: FAIL (value back to the default name).

- [ ] **Step 3: Implement** as in Interfaces.

- [ ] **Step 4: Run the full build**

Run: `./gradlew build`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add example-web/src
git commit -m "fix: keep the rules playground when leaving the Rules page"
```
