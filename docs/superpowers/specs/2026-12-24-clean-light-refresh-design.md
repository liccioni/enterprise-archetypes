# Clean-and-light refresh, Overview page and Rules fixes (#59)

## Why

After Phase 14 the back office works, but it still looks unfinished: pages stretch the full width of the
window, and spacing differs from screen to screen. The user wants something "modern and up to date",
like the admin templates they used before (Gentelella) but current. They looked at three mockups and
chose **B · Clean and light**: a pale sidebar, thin borders, content centred at a fixed width and black
buttons, in the style of Linear's and Vercel's dashboards.

## Goals

- Every screen sits in the same frame: a pale sidebar with an icon for each section, and a centred content
  area with a width limit.
- One shared page header (title, optional subtitle, actions on the right) replaces the ad hoc title rows on
  the 9 pages that have them.
- A new **Overview** page at `/` shows tiles counting parties, open orders, open cases and rule sets,
  followed by a "Recent cases" table. It replaces today's redirect to `/parties`, and the sidebar gains an
  Overview entry at the top.
- Rules fix 1: the result or status message from Evaluate appears next to the Evaluate button, where the
  user is looking, not at the top of the page.
- Rules fix 2: the rule set being built on the Rules page survives leaving `/rules` and coming back.
- Dark mode keeps working.

## Non-goals

- No change to the API, the library or the Spring app. The Overview uses only existing list endpoints:
  `/api/parties`, `/api/orders`, `/api/cases` and `/api/rule-sets`. This keeps the `DemoPageTest` path set
  unchanged.
- No new UI library. Mantine stays, and no admin template is adopted (the free ones are Next.js).
- The other #59 leftovers stay open: the catch-all 404 route, and product search matching names only.

## Anti-goals

- A restyle that breaks or hides an existing flow (every existing test and Cucumber journey still passes).
- Decoration that makes the tables harder to read than they are today.

## Approaches

- **Restyle in place (chosen).** A Mantine theme, a reworked `Shell`, a shared `PageHeader` and a
  `Container` width limit, with free MIT blocks from ui.mantine.dev adapted where useful (the navbar with
  icons, the stats grid).
- **Adopt a free Mantine admin template.** Ruled out: the ones found (design-sparx, jotyy and others) are
  Next.js apps, while ours is a Vite SPA served by Spring, so we'd rewrite the app around the template.
- **Recreate a Dribbble shot.** Ruled out: Dribbble shots are pictures, not code, and the site blocked
  automated browsing.

## The look (from mockup B)

- Sidebar: off-white background (about `#fafafa`) with a thin right border. Each entry has a Tabler icon
  (the app already depends on `@tabler/icons-react`). The active entry is a white pill with a hairline
  ring and semibold text. The app name sits at the top.
- Content: a white page whose content is centred with a maximum width (Mantine `Container`, size about
  `lg`). The header keeps the colour-scheme toggle.
- Cards and tables: 1px light borders, about 8px radius, no heavy shadows. Muted grey table header text.
- Buttons: the primary action is near-black in light mode, with a suitable light variant in dark mode.
- Status badges: subtle tints, as now.

## What the builder decides

- The exact theme tokens (primary colour scale, radius, the dark-mode equivalents), as long as they match B.
- Which ui.mantine.dev blocks to adapt, and how.
- How the Rules playground keeps its state (for example lifting it into a context above the routes, or a
  small store). Not localStorage persistence across reloads; surviving navigation is enough.
- Which order statuses count as "open" on the Overview tile (use the statuses the API returns).
- How many rows "Recent cases" shows (around 5, newest first).
