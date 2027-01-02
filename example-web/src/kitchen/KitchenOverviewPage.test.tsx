import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter, Route, Routes } from "react-router";
import { describe, expect, it } from "vitest";
import { server } from "../test/server";
import type { OverviewView } from "./api";
import { KitchenOverviewPage } from "./KitchenOverviewPage";

const overview: OverviewView = {
  sites: [
    {
      id: "s-central",
      party: "p-central",
      name: "Central Kitchen",
      timeZone: "Europe/London",
      today: "2027-01-05",
      openAlerts: 2,
      checklists: [
        {
          id: "c-close",
          name: "Closing checks",
          windowStart: "21:00:00",
          windowEnd: "23:00:00",
          status: "due",
          lateAndFailed: false,
          run: null,
        },
        {
          id: "c-open",
          name: "Opening checks",
          windowStart: "07:00:00",
          windowEnd: "09:00:00",
          status: "missed",
          lateAndFailed: false,
          run: null,
        },
      ],
    },
    {
      id: "s-cafe",
      party: "p-cafe",
      name: "Harbour Café",
      timeZone: "Europe/London",
      today: "2027-01-05",
      openAlerts: 0,
      checklists: [
        {
          id: "c-cafe-open",
          name: "Opening checks",
          windowStart: "07:00:00",
          windowEnd: "09:00:00",
          status: "failed",
          lateAndFailed: false,
          run: "r1",
        },
      ],
    },
  ],
};

function given(body: OverviewView = overview) {
  server.use(http.get("/api/kitchen/overview", () => HttpResponse.json(body)));
  render(
    <MantineProvider>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter initialEntries={["/kitchen"]}>
          <Routes>
            <Route path="kitchen" element={<KitchenOverviewPage />} />
            <Route path="kitchen/sites/:id" element={<p>site page</p>} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
}

describe("KitchenOverviewPage", () => {
  it("showsEachSiteWithItsChecklistStatuses", async () => {
    given();
    const central = await screen.findByRole("region", { name: "Central Kitchen" });
    const opening = within(central).getByRole("row", { name: /Opening checks/ });
    expect(within(opening).getByText("07:00–09:00")).toBeInTheDocument();
    expect(within(opening).getByText("missed")).toBeInTheDocument();
    expect(within(central).getByRole("row", { name: /Closing checks/ })).toHaveTextContent("due");
    expect(within(central).getByText("2 open alerts")).toBeInTheDocument();

    const cafe = screen.getByRole("region", { name: "Harbour Café" });
    expect(within(cafe).getByRole("row", { name: /Opening checks/ })).toHaveTextContent("failed");
    expect(within(cafe).getByText("No open alerts")).toBeInTheDocument();
  });

  it("showsAnEmptyStateWithNoSites", async () => {
    given({ sites: [] });
    expect(await screen.findByText("No kitchen sites yet")).toBeInTheDocument();
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it("linksToTheSitePage", async () => {
    given();
    await userEvent.click(await screen.findByRole("link", { name: "Harbour Café" }));
    expect(await screen.findByText("site page")).toBeInTheDocument();
  });

  it("linksToTheAlerts", async () => {
    given();
    expect(await screen.findByRole("link", { name: "Alerts" })).toHaveAttribute("href", "/kitchen/alerts");
  });

  it("shows what went wrong when the overview fails", async () => {
    server.use(http.get("/api/kitchen/overview", () => HttpResponse.json({ detail: "boom" }, { status: 500 })));
    render(
      <MantineProvider>
        <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
          <MemoryRouter>
            <KitchenOverviewPage />
          </MemoryRouter>
        </QueryClientProvider>
      </MantineProvider>,
    );
    expect(await screen.findByRole("alert")).toHaveTextContent("boom");
  });
});
