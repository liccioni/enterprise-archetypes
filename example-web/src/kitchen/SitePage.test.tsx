import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, within } from "@testing-library/react";
import { http, HttpResponse } from "msw";
import { MemoryRouter, Route, Routes } from "react-router";
import { describe, expect, it } from "vitest";
import { server } from "../test/server";
import type { AlertView, OverviewView, ReadingPoint, RunView, SiteView } from "./api";
import { SitePage } from "./SitePage";

const site: SiteView = {
  id: "s1",
  party: "p-cafe",
  name: "Harbour Café",
  business: "p-biz",
  businessName: "Harbour Kitchens Ltd",
  timeZone: "Europe/London",
  staff: [
    { party: "p-jo", name: "Jo Reed", roles: ["Kitchen staff", "Opening chef"] },
    { party: "p-morgan", name: "Morgan Lee", roles: ["Kitchen manager", "Kitchen staff"] },
  ],
  checklists: [
    {
      id: "c-open",
      site: "s1",
      name: "Opening checks",
      windowStart: "07:00:00",
      windowEnd: "09:00:00",
      roleType: "Opening chef",
      createdOn: "2026-12-29",
      checks: [],
    },
  ],
};

const overview: OverviewView = {
  sites: [
    {
      id: "s1",
      party: "p-cafe",
      name: "Harbour Café",
      timeZone: "Europe/London",
      today: "2027-01-05",
      openAlerts: 1,
      checklists: [
        {
          id: "c-open",
          name: "Opening checks",
          windowStart: "07:00:00",
          windowEnd: "09:00:00",
          status: "done",
          lateAndFailed: false,
          run: "r-today",
        },
      ],
    },
  ],
};

const run = (id: string, businessDate: string, passed = true): RunView => ({
  id,
  checklist: "c-open",
  businessDate,
  recordedBy: "p-jo",
  recordedByName: "Jo Reed",
  recordedAt: `${businessDate}T07:20:00Z`,
  late: false,
  readings: { freezerTemp: passed ? -20 : -12 },
  signedOffBy: null,
  signedOffByName: null,
  signedOffAt: null,
  checks: [
    {
      check: "k2",
      position: 2,
      label: "Freezer at or below -18C",
      responsibility: "Check freezer",
      passed,
      explanation: { result: passed, rules: [] },
    },
  ],
});

const alert = (id: string, open: boolean, note: string, businessDate: string): AlertView => ({
  id,
  site: "s1",
  siteName: "Harbour Café",
  kind: open ? "FAILED_CHECK" : "MISSED_WINDOW",
  checklist: "c-open",
  checklistName: "Opening checks",
  businessDate,
  run: null,
  failedChecks: [],
  raisedAt: `${businessDate}T09:30:00Z`,
  open,
  resolvedAt: open ? null : `${businessDate}T10:00:00Z`,
  resolvedBy: open ? null : "p-morgan",
  resolvedByName: open ? null : "Morgan Lee",
  note,
});

function given({
  siteBody = site,
  runs = [run("r-today", "2027-01-05"), run("r-old", "2026-12-20"), run("r-fail", "2027-01-01", false)],
  // The server sends open first; the page must keep them first even if it didn't.
  alerts = [
    alert("a-done", false, "door seal replaced", "2027-01-03"),
    alert("a-open", true, "Failed: Freezer", "2027-01-01"),
  ],
  readings = [
    { date: "2027-01-01", value: -12 },
    { date: "2027-01-02", value: -20 },
  ],
}: { siteBody?: SiteView; runs?: RunView[]; alerts?: AlertView[]; readings?: ReadingPoint[] } = {}) {
  const asked: string[] = [];
  server.use(
    http.get("/api/kitchen/sites/:id", () => HttpResponse.json(siteBody)),
    http.get("/api/kitchen/overview", () => HttpResponse.json(overview)),
    http.get("/api/kitchen/checklists/:id/runs", () => HttpResponse.json(runs)),
    http.get("/api/kitchen/alerts", ({ request }) => {
      asked.push(new URL(request.url).search);
      return HttpResponse.json(alerts);
    }),
    http.get("/api/kitchen/readings", ({ request }) => {
      asked.push(new URL(request.url).search);
      return HttpResponse.json(readings);
    }),
  );
  render(
    <MantineProvider>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter initialEntries={["/kitchen/sites/s1"]}>
          <Routes>
            <Route path="kitchen/sites/:id" element={<SitePage />} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
  return asked;
}

describe("SitePage", () => {
  it("listsStaffWithRolesAndLinks", async () => {
    given();
    expect(await screen.findByRole("heading", { name: "Harbour Café" })).toBeInTheDocument();
    const staff = screen.getByRole("region", { name: "Staff" });
    expect(within(staff).getByRole("link", { name: "Jo Reed" })).toHaveAttribute("href", "/parties/p-jo");
    const morgan = within(staff).getByRole("row", { name: /Morgan Lee/ });
    expect(within(morgan).getByText("Kitchen manager")).toBeInTheDocument();
    expect(within(morgan).getByRole("link", { name: "Morgan Lee" })).toHaveAttribute("href", "/parties/p-morgan");
  });

  it("links each checklist with today's status", async () => {
    given();
    const checklists = await screen.findByRole("region", { name: "Checklists" });
    expect(within(checklists).getByRole("link", { name: "Opening checks" })).toHaveAttribute(
      "href",
      "/kitchen/checklists/c-open",
    );
    expect(await within(checklists).findByText("done")).toBeInTheDocument();
  });

  it("shows the last seven days of runs", async () => {
    given();
    const runs = await screen.findByRole("region", { name: "Runs in the last 7 days" });
    expect(await within(runs).findByRole("row", { name: /5 Jan 2027/ })).toHaveTextContent("passed");
    expect(within(runs).getByRole("row", { name: /1 Jan 2027/ })).toHaveTextContent("failed");
    expect(within(runs).queryByText(/20 Dec 2026/)).not.toBeInTheDocument();
  });

  it("showsOpenAlertsFirst", async () => {
    const asked = given();
    const alerts = await screen.findByRole("region", { name: "Alerts" });
    const rows = await within(alerts).findAllByRole("row");
    const body = rows.slice(1);
    expect(body[0]).toHaveTextContent("open");
    expect(body[0]).toHaveTextContent("Failed: Freezer");
    expect(body[1]).toHaveTextContent("resolved");
    expect(body[1]).toHaveTextContent("door seal replaced");
    expect(asked).toContain("?site=s1");
  });

  it("drawsTheFreezerReadings", async () => {
    const asked = given();
    expect(await screen.findByRole("img", { name: "freezerTemp readings" })).toBeInTheDocument();
    expect(asked).toContain("?site=s1&variable=freezerTemp");
  });

  it("shows empty states for a site with nothing yet", async () => {
    given({ siteBody: { ...site, staff: [], checklists: [] }, runs: [], alerts: [], readings: [] });
    expect(await screen.findByText("No staff yet")).toBeInTheDocument();
    expect(screen.getByText("No checklists yet")).toBeInTheDocument();
    expect(screen.getByText("No runs in the last 7 days")).toBeInTheDocument();
    expect(await screen.findByText("No alerts")).toBeInTheDocument();
    expect(await screen.findByText("No freezerTemp readings yet")).toBeInTheDocument();
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it("shows what went wrong for an unknown site", async () => {
    server.use(
      http.get("/api/kitchen/sites/:id", () => HttpResponse.json({ detail: "no site nope" }, { status: 404 })),
      http.get("/api/kitchen/overview", () => HttpResponse.json({ sites: [] })),
      http.get("/api/kitchen/alerts", () => HttpResponse.json([])),
      http.get("/api/kitchen/readings", () => HttpResponse.json({ detail: "no site nope" }, { status: 404 })),
    );
    render(
      <MantineProvider>
        <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
          <MemoryRouter initialEntries={["/kitchen/sites/nope"]}>
            <Routes>
              <Route path="kitchen/sites/:id" element={<SitePage />} />
            </Routes>
          </MemoryRouter>
        </QueryClientProvider>
      </MantineProvider>,
    );
    expect((await screen.findAllByRole("alert"))[0]).toHaveTextContent("no site nope");
  });

  it("shows what went wrong when the overview fails", async () => {
    given();
    server.use(
      http.get("/api/kitchen/overview", () => HttpResponse.json({ detail: "overview down" }, { status: 500 })),
    );
    expect(await screen.findByRole("heading", { name: "Harbour Café" })).toBeInTheDocument();
    expect(await screen.findByText("overview down")).toBeInTheDocument();
  });
});
