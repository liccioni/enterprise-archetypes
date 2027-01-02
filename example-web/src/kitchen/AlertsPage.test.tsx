import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter, Route, Routes } from "react-router";
import { describe, expect, it } from "vitest";
import { server } from "../test/server";
import type { AlertView, SiteSummaryView, SiteView } from "./api";
import { AlertsPage } from "./AlertsPage";

const sites: SiteSummaryView[] = [
  {
    id: "s1",
    party: "p-cafe",
    name: "Harbour Café",
    business: "p-biz",
    businessName: "Harbour Kitchens Ltd",
    timeZone: "Europe/London",
  },
  {
    id: "s2",
    party: "p-deli",
    name: "Hilltop Deli",
    business: "p-biz",
    businessName: "Harbour Kitchens Ltd",
    timeZone: "Europe/London",
  },
];

const cafe: SiteView = {
  ...sites[0]!,
  staff: [
    { party: "p-jo", name: "Jo Reed", roles: ["Opening chef"] },
    { party: "p-morgan", name: "Morgan Lee", roles: ["Kitchen manager"] },
  ],
  checklists: [],
};

const alert = (id: string, open: boolean, over: Partial<AlertView> = {}): AlertView => ({
  id,
  site: "s1",
  siteName: "Harbour Café",
  kind: "FAILED_CHECK",
  checklist: "c-open",
  checklistName: "Opening checks",
  businessDate: "2027-01-04",
  run: "r1",
  failedChecks: ["k2"],
  raisedAt: "2027-01-04T07:20:00Z",
  open,
  resolvedAt: open ? null : "2027-01-04T10:00:00Z",
  resolvedBy: open ? null : "p-morgan",
  resolvedByName: open ? null : "Morgan Lee",
  note: open ? "Failed: Freezer at or below -18C" : "door seal replaced",
  ...over,
});

function given(respond: (query: URLSearchParams) => AlertView[]) {
  const asked: string[] = [];
  server.use(
    http.get("/api/kitchen/sites", () => HttpResponse.json(sites)),
    http.get("/api/kitchen/sites/:id", () => HttpResponse.json(cafe)),
    http.get("/api/kitchen/alerts", ({ request }) => {
      const url = new URL(request.url);
      asked.push(url.search);
      return HttpResponse.json(respond(url.searchParams));
    }),
  );
  render(
    <MantineProvider>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter initialEntries={["/kitchen/alerts"]}>
          <Routes>
            <Route path="kitchen/alerts" element={<AlertsPage />} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
  return asked;
}

describe("AlertsPage", () => {
  it("filtersToOpenAlerts", async () => {
    const all = [
      alert("a-open", true),
      alert("a-deli", true, { site: "s2", siteName: "Hilltop Deli", kind: "MISSED_WINDOW", note: "No run" }),
      alert("a-done", false),
    ];
    const asked = given((query) =>
      all
        .filter((a) => query.get("open") !== "true" || a.open)
        .filter((a) => !query.get("site") || a.site === query.get("site")),
    );
    const table = await screen.findByRole("table");
    expect(await within(table).findByText("door seal replaced")).toBeInTheDocument();
    expect(within(table).getByRole("row", { name: /Hilltop Deli/ })).toHaveTextContent("missed window");

    await userEvent.click(screen.getByRole("checkbox", { name: "Open only" }));
    expect(await screen.findByText("Failed: Freezer at or below -18C")).toBeInTheDocument();
    expect(screen.queryByText("door seal replaced")).not.toBeInTheDocument();
    expect(asked).toContain("?open=true");

    await userEvent.selectOptions(screen.getByLabelText("Site"), "s2");
    expect(await screen.findByText("No run")).toBeInTheDocument();
    expect(screen.queryByText("Failed: Freezer at or below -18C")).not.toBeInTheDocument();
    expect(asked).toContain("?site=s2&open=true");
  });

  it("resolvesAnAlertWithANote", async () => {
    let resolved = false;
    let body: unknown;
    given(() => [resolved ? alert("a-open", false, { note: "moved stock, called engineer" }) : alert("a-open", true)]);
    server.use(
      http.post("/api/kitchen/alerts/:id/resolve", async ({ request, params }) => {
        body = { id: params.id, ...((await request.json()) as object) };
        resolved = true;
        return HttpResponse.json(alert("a-open", false, { note: "moved stock, called engineer" }));
      }),
    );
    const row = await screen.findByRole("row", { name: /Failed: Freezer/ });
    await userEvent.click(within(row).getByRole("button", { name: "Resolve" }));

    const form = await screen.findByRole("form", { name: "Resolve alert" });
    const save = within(form).getByRole("button", { name: "Resolve" });
    expect(save).toBeDisabled();
    await userEvent.selectOptions(await within(form).findByLabelText("Resolved by"), "p-morgan");
    await userEvent.type(within(form).getByLabelText("Note"), "moved stock, called engineer");
    await userEvent.click(save);

    expect(await screen.findByText("moved stock, called engineer")).toBeInTheDocument();
    expect(body).toEqual({ id: "a-open", party: "p-morgan", note: "moved stock, called engineer" });
    expect(screen.getByRole("row", { name: /moved stock/ })).toHaveTextContent("resolved");
    expect(screen.queryByRole("form", { name: "Resolve alert" })).not.toBeInTheDocument();
  });

  it("shows the server's refusal", async () => {
    given(() => [alert("a-open", true)]);
    server.use(
      http.post("/api/kitchen/alerts/:id/resolve", () =>
        HttpResponse.json({ detail: "alert a-open is already resolved" }, { status: 409 }),
      ),
    );
    await userEvent.click(await screen.findByRole("button", { name: "Resolve" }));
    const form = await screen.findByRole("form", { name: "Resolve alert" });
    await userEvent.selectOptions(await within(form).findByLabelText("Resolved by"), "p-morgan");
    await userEvent.type(within(form).getByLabelText("Note"), "done");
    await userEvent.click(within(form).getByRole("button", { name: "Resolve" }));
    expect(await within(form).findByRole("alert")).toHaveTextContent("alert a-open is already resolved");
  });
});
