import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { describe, expect, it } from "vitest";
import type { StockView } from "../api/types";
import { server } from "../test/server";
import { StockCard } from "./StockCard";

const stock = (over: Partial<StockView> = {}): StockView => ({
  tracked: true,
  kind: "GOODS",
  available: 20,
  reserved: 0,
  onOrder: 10,
  needsRestock: false,
  reorderLevel: 25,
  heldBack: 0,
  releasedBy: null,
  instances: [{ serial: "WIDGET-1-0001", status: "AVAILABLE" }],
  waitingList: [],
  ...over,
});

function renderCard(first: StockView, afterAdd?: StockView) {
  const added: unknown[] = [];
  let current = first;
  server.use(
    http.get("/api/products/WIDGET-1/stock", () => HttpResponse.json(current)),
    http.post("/api/products/WIDGET-1/stock", async ({ request }) => {
      added.push(await request.json());
      current = afterAdd ?? current;
      return HttpResponse.json(current);
    }),
  );
  render(
    <MantineProvider>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <StockCard productId="WIDGET-1" />
      </QueryClientProvider>
    </MantineProvider>,
  );
  return added;
}

describe("StockCard", () => {
  it("shows the counts and no warning when stock is fine", async () => {
    renderCard(stock());
    expect(await screen.findByText("Available 20 · Reserved 0 · On order 10")).toBeInTheDocument();
    expect(screen.queryByText(/Needs restock/)).not.toBeInTheDocument();
    expect(screen.getByText("WIDGET-1-0001")).toBeInTheDocument();
  });

  it("warns when the stock needs restocking", async () => {
    renderCard(stock({ available: 4, needsRestock: true }));
    expect(
      await screen.findByText("Needs restock: available + on order is below the reorder level (25)"),
    ).toBeInTheDocument();
  });

  it("lists the waiting list", async () => {
    renderCard(
      stock({
        available: 0,
        waitingList: [
          { requestId: "o1-WIDGET-1", requester: "Bob Jones", number: 25, received: "2026-12-28T10:00:00Z" },
        ],
      }),
    );
    expect(await screen.findByText("Waiting list")).toBeInTheDocument();
    expect(screen.getByText("Bob Jones")).toBeInTheDocument();
    expect(screen.getByText("25")).toBeInTheDocument();
  });

  it("adds stock and shows the new counts", async () => {
    const added = renderCard(stock(), stock({ available: 25 }));
    await userEvent.click(await screen.findByRole("button", { name: "Add stock" }));
    await waitFor(() => expect(added).toEqual([{ count: 5 }]));
    expect(await screen.findByText("Available 25 · Reserved 0 · On order 10")).toBeInTheDocument();
  });

  it("is hidden for a product whose stock isn't tracked", async () => {
    renderCard(stock({ tracked: false }));
    await waitFor(() => expect(document.querySelector("[data-stock-card]")).toBeNull());
    expect(screen.queryByText("Stock")).not.toBeInTheDocument();
  });
});
