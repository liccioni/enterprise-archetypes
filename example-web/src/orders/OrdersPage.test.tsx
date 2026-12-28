import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter, Route, Routes, useLocation } from "react-router";
import { describe, expect, it } from "vitest";
import type { OrderSummary } from "../api/types";
import { server } from "../test/server";
import { OrdersPage } from "./OrdersPage";

const rows: OrderSummary[] = [
  {
    id: "abcdef12-0000",
    status: "OPEN",
    purchaser: { id: "p1", name: "Ada Lovelace" },
    total: { amount: "31.725", currency: "GBP" },
    dateCreated: "2026-01-02T03:04:05Z",
    discountedTotal: { amount: "28.5525", currency: "GBP" },
  },
  {
    id: "99999999-1111",
    status: "INITIALIZING",
    purchaser: null,
    total: null,
    dateCreated: "2026-01-01T03:04:05Z",
    discountedTotal: null,
  },
];

function Where() {
  return <p data-testid="where">{useLocation().pathname}</p>;
}

function renderPage(list: OrderSummary[] = rows) {
  server.use(http.get("/api/orders", () => HttpResponse.json(list)));
  render(
    <MantineProvider>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter initialEntries={["/orders"]}>
          <Where />
          <Routes>
            <Route path="orders" element={<OrdersPage />} />
            <Route path="orders/:id" element={<p>order page</p>} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
}

describe("OrdersPage", () => {
  it("shows short id, purchaser, status, total and date, in the order served", async () => {
    renderPage();
    const first = (await screen.findByText("abcdef12…")).closest("tr")!;
    expect(within(first).getByText("Ada Lovelace")).toBeInTheDocument();
    expect(within(first).getByText("open")).toBeInTheDocument();
    expect(within(first).getByText("£28.55")).toBeInTheDocument(); // after discounts, as the header says
    expect(screen.getByRole("columnheader", { name: "Total after discounts" })).toBeInTheDocument();
    expect(within(first).getByText(new Date(rows[0]!.dateCreated).toLocaleString())).toBeInTheDocument();
    const second = screen.getByText("99999999…").closest("tr")!;
    expect(within(second).getByText("initializing")).toBeInTheDocument();
    expect(within(second).getAllByText("—")).toHaveLength(2);
    const bodyRows = screen.getAllByRole("row").slice(1);
    expect(bodyRows[0]).toBe(first);
    expect(bodyRows[1]).toBe(second);
  });

  it("opens an order when its row is clicked", async () => {
    renderPage();
    await userEvent.click(await screen.findByText("Ada Lovelace"));
    expect(screen.getByTestId("where")).toHaveTextContent("/orders/abcdef12-0000");
  });

  it("links each id to its order", async () => {
    renderPage();
    expect(await screen.findByRole("link", { name: "99999999…" })).toHaveAttribute("href", "/orders/99999999-1111");
  });

  it("says so when there are no orders", async () => {
    renderPage([]);
    expect(await screen.findByText("No orders yet")).toBeInTheDocument();
  });

  it("has a New order button", async () => {
    renderPage();
    expect(await screen.findByRole("button", { name: "New order" })).toBeInTheDocument();
  });
});
