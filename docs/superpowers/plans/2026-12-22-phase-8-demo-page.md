# Phase 8: a demo page for the Spring app

**Goal:** a browser page that shows off the Spring app without curl: find parties, follow them to their orders,
look up products and quote prices, and add a party.

**Context:** the user asked (2026-12-22) to plan and build it after asking how to demo the project. The design calls
are Claude's, as the hands-off arrangement allows. Built on branch `phase-8-demo-page`; committed and fast-forwarded onto `main` 2026-12-22 at the user's request.

## Decisions

1. **One static page, no build step.** `example-spring/src/main/resources/static/index.html`, with plain HTML, CSS
   and JavaScript in the one file. Spring Boot serves it at `/`. No framework, no npm, no CDN, so it works offline
   and adds nothing to the Gradle build.
2. **It only uses the existing `/api` endpoints; the API doesn't change.** The API has no "list all" endpoints and
   party search matches whole names, so the page offers the seeded names (Acme Ltd, Bob Jones, Widget) as one-click
   searches beside the search boxes.
3. **It reads more than it writes.** Parties: search by name, then a detail view with registered identifiers and the
   party's orders in a chosen role (purchaser by default). Orders: parties by role (each links to its party), lines
   with how many are outstanding, and the total, amount paid and balance. Products: search by name or category, a
   detail view with every price and its rule, and a quote for a given quantity (cheapest first). Adding a party uses
   the one existing write, `POST /api/parties`.
4. **Data never becomes markup.** Everything from the API is set with `textContent` or DOM building, never
   `innerHTML`, so a party named `<script>` shows as text. API errors (problem details) show in an error line.
5. **Tests:** `DemoPageTest` starts the app on a random port with the widget sale and checks that `/` serves the page and that every `/api` path the page calls exists. The
   page itself is checked by hand in a browser against `bootRun`. JaCoCo measures only Java, so the coverage floors
   are unaffected.

## Tasks

- [x] 1: `DemoPageTest` (RED: no page yet)
- [x] 2: `static/index.html`: the layout, then the parties, orders, products and add-party views
- [x] 3: check it in a browser against `./gradlew :example-spring:bootRun`
- [x] 4: `./gradlew build` green; ROADMAP gets Phase 8 and how to run the demo

## As built

- Checked in Chrome against `bootRun` (2026-12-22): Bob Jones → his closed order → WIDGET-1 → quotes for 12 (£2.25)
  and 3 (£2.50); adding a party with a blank family name shows the API's 400; a name holding `<b>` shows as text; no
  console errors.
- Found and fixed in the browser: nested children rendered as `[object HTMLElement]`; amounts showed unrounded
  (31.725, a balance of −0.005). The page now rounds half up to the currency's minor unit on the decimal string,
  shows the balance as rounded total less rounded paid, and prints the API's exact amounts beneath. Price rules show
  as infix (`quantityOrdered ≥ 10`) instead of the stored RPN JSON.
