import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter } from "react-router";
import { describe, expect, it } from "vitest";
import type { StockView } from "../api/types";
import { server } from "../test/server";
import { InventoryCard } from "./InventoryCard";

const untracked: StockView = {
  tracked: false,
  kind: null,
  available: 0,
  reserved: 0,
  onOrder: 0,
  needsRestock: false,
  reorderLevel: null,
  heldBack: 0,
  releasedBy: null,
  instances: [],
  waitingList: [],
};

function renderCard(stock: StockView) {
  const tracked: unknown[] = [];
  let current = stock;
  server.use(
    http.get("/api/products/P1/stock", () => HttpResponse.json(current)),
    http.get("/api/products/P1/slots", () => HttpResponse.json([])),
    http.get("/api/capacity-managers", () =>
      HttpResponse.json([{ name: "twoWeeksAhead", description: "Puts a slot on sale 14 days before it starts" }]),
    ),
    http.put("/api/products/P1/service-inventory", async ({ request }) => {
      tracked.push(await request.json());
      current = { ...untracked, tracked: true, kind: "SERVICE" };
      return HttpResponse.json(current, { status: 201 });
    }),
  );
  render(
    <MantineProvider>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter>
          <InventoryCard productId="P1" />
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
  return tracked;
}

describe("InventoryCard", () => {
  it("shows the stock card for goods", async () => {
    renderCard({ ...untracked, tracked: true, kind: "GOODS", available: 3 });
    expect(await screen.findByText("Available 3 · Reserved 0 · On order 0")).toBeInTheDocument();
  });

  it("shows the slots card for a service", async () => {
    renderCard({ ...untracked, tracked: true, kind: "SERVICE", available: 2 });
    expect(await screen.findByText("On sale 2 · Held back 0 · Booked 0")).toBeInTheDocument();
  });

  it("offers to track an untracked product as a service", async () => {
    const tracked = renderCard(untracked);
    expect(await screen.findByText("Not tracked yet.")).toBeInTheDocument();
    await screen.findByDisplayValue("twoWeeksAhead · Puts a slot on sale 14 days before it starts");
    await userEvent.click(screen.getByRole("button", { name: "Track as a service" }));
    await waitFor(() => expect(tracked).toEqual([{ capacityManager: "twoWeeksAhead", cancellation: null }]));
    expect(await screen.findByText("On sale 0 · Held back 0 · Booked 0")).toBeInTheDocument();
  });

  it("can make bookings cancellable only while unpaid", async () => {
    const tracked = renderCard(untracked);
    await screen.findByDisplayValue("twoWeeksAhead · Puts a slot on sale 14 days before it starts");
    await userEvent.click(screen.getByRole("checkbox", { name: "Bookings can be cancelled only while unpaid" }));
    await userEvent.click(screen.getByRole("button", { name: "Track as a service" }));
    await waitFor(() =>
      expect(tracked).toEqual([
        { capacityManager: "twoWeeksAhead", cancellation: { name: "unpaid", condition: "NOT paid" } },
      ]),
    );
  });
});
