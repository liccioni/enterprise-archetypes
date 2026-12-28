import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, within } from "@testing-library/react";
import { http, HttpResponse } from "msw";
import { MemoryRouter } from "react-router";
import { describe, expect, it } from "vitest";
import type { CaseSummary } from "../api/types";
import { server } from "../test/server";
import { OverviewPage } from "./OverviewPage";

const role = (name: string) => ({ id: `r-${name}`, type: "Customer", partyId: `p-${name}`, partyName: name });
const kase = (n: number, open = true): CaseSummary => ({
  id: `c${n}`,
  title: `Case ${n}`,
  priority: "normal",
  raisedBy: role(`Raiser ${n}`),
  caseManager: role("Alice Smith"),
  open,
  start: `2026-12-${String(10 + n).padStart(2, "0")}T10:00:00Z`,
  threads: 1,
});

function given({
  orders = HttpResponse.json([{ status: "OPEN" }, { status: "CLOSED" }, { status: "INITIALIZING" }]),
  cases = [kase(1), kase(2, false)],
  ruleSets = HttpResponse.json([{ id: "1" }, { id: "2" }]),
  client = new QueryClient({ defaultOptions: { queries: { retry: false } } }),
  needsRestock = [false],
}: {
  orders?: Response;
  cases?: CaseSummary[];
  ruleSets?: Response;
  client?: QueryClient;
  needsRestock?: boolean[];
} = {}) {
  server.use(
    http.get("/api/parties", () => HttpResponse.json([{ id: "a" }, { id: "b" }, { id: "c" }])),
    http.get("/api/orders", () => orders),
    http.get("/api/cases", () => HttpResponse.json(cases)),
    http.get("/api/rule-sets", () => ruleSets),
    http.get("/api/products", () => HttpResponse.json(needsRestock.map((_, n) => ({ id: `P${n}`, name: `P${n}` })))),
    http.get("/api/products/:id/stock", ({ params }) =>
      HttpResponse.json({ tracked: true, needsRestock: needsRestock[Number(String(params.id).slice(1))] }),
    ),
  );
  render(
    <MantineProvider>
      <QueryClientProvider client={client}>
        <MemoryRouter>
          <OverviewPage />
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
}

const tile = (label: string) => document.querySelector<HTMLElement>(`[data-tile="${label}"]`)!;

describe("OverviewPage", () => {
  it("counts parties, open orders, open cases and rule sets", async () => {
    given();
    expect(screen.getByRole("heading", { level: 2, name: "Overview" })).toBeInTheDocument();
    expect(await within(tile("Parties")).findByText("3")).toBeInTheDocument();
    expect(await within(tile("Open orders")).findByText("2")).toBeInTheDocument();
    expect(await within(tile("Open cases")).findByText("1")).toBeInTheDocument();
    expect(await within(tile("Rule sets")).findByText("2")).toBeInTheDocument();
  });

  it("lists the five newest cases, newest first, linking to each case", async () => {
    given({ cases: [1, 2, 3, 4, 5, 6].map((n) => kase(n)) });
    const table = await screen.findByRole("table", { name: "Recent cases" });
    const rows = within(table).getAllByRole("row").slice(1);
    expect(rows).toHaveLength(5);
    expect(within(rows[0]).getByRole("link", { name: "Case 6" })).toHaveAttribute("href", "/cases/c6");
    expect(within(rows[0]).getByText("Raiser 6")).toBeInTheDocument();
    expect(within(table).queryByText("Case 1")).not.toBeInTheDocument();
  });

  it("says so when there are no cases yet", async () => {
    given({ cases: [] });
    expect(await screen.findByText("No cases yet.")).toBeInTheDocument();
  });

  it("shows a dash for a tile whose list fails and keeps the others", async () => {
    given({ orders: HttpResponse.json({ title: "boom" }, { status: 500 }) });
    expect(await within(tile("Open orders")).findByText("–")).toBeInTheDocument();
    expect(await within(tile("Parties")).findByText("3")).toBeInTheDocument();
  });

  it("shows a dash when a list fails even if another page cached it earlier", async () => {
    const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    client.setQueryData(["rule-sets"], []);
    given({ ruleSets: HttpResponse.json({ title: "boom" }, { status: 500 }), client });
    expect(await within(tile("Rule sets")).findByText("–")).toBeInTheDocument();
  });

  it("counts the products that need restocking", async () => {
    given({ needsRestock: [true, false, true] });
    expect(await within(await waitForTile("Needs restock")).findByText("2")).toBeInTheDocument();
  });

  it("links the restock tile to the product when only one needs restocking", async () => {
    given({ needsRestock: [false, true] });
    const link = await within(await waitForTile("Needs restock")).findByRole("link");
    expect(link).toHaveAttribute("href", "/products/P1");
  });

  it("links the restock tile to the product list when several need restocking", async () => {
    given({ needsRestock: [true, true] });
    const link = await within(await waitForTile("Needs restock")).findByRole("link");
    expect(link).toHaveAttribute("href", "/products");
  });

  it("has no restock tile while nothing needs restocking", async () => {
    given({ needsRestock: [false] });
    expect(await within(tile("Rule sets")).findByText("2")).toBeInTheDocument();
    expect(document.querySelector('[data-tile="Needs restock"]')).toBeNull();
  });
});

async function waitForTile(label: string) {
  return screen.findByText(label).then((text) => text.closest<HTMLElement>("[data-tile]")!);
}
