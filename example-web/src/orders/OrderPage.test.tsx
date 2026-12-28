import { MantineProvider } from "@mantine/core";
import { Notifications } from "@mantine/notifications";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter, Route, Routes } from "react-router";
import { describe, expect, it } from "vitest";
import type { OrderView } from "../api/types";
import { server } from "../test/server";
import { OrderPage } from "./OrderPage";

const gbp = (amount: string) => ({ amount, currency: "GBP" });

const open: OrderView = {
  id: "abcdef12-0000",
  kind: "SALES",
  status: "OPEN",
  dateCreated: "2026-01-02T03:04:05Z",
  salesChannel: "web",
  parties: { VENDOR: { id: "v1", name: "Acme Ltd" }, PURCHASER: { id: "p1", name: "Ada Lovelace" } },
  lines: [
    {
      id: "L1",
      productType: "widget",
      description: "A widget",
      numberOrdered: 12,
      numberOutstanding: 12,
      unitPrice: gbp("2.5"),
    },
  ],
  total: gbp("31.725"),
  amountPaid: gbp("0"),
  balance: gbp("31.725"),
  stock: [],
};

function renderPage(
  onEvent?: (body: unknown) => Response | undefined,
  shown: OrderView = open,
  client = new QueryClient({ defaultOptions: { queries: { retry: false } } }),
) {
  const posted: unknown[] = [];
  server.use(
    http.get("/api/orders/:id", () => HttpResponse.json(shown)),
    http.post("/api/orders/:id/events", async ({ request }) => {
      const body = await request.json();
      posted.push(body);
      return onEvent?.(body) ?? HttpResponse.json({ ...open, status: "CANCELLED" });
    }),
  );
  render(
    <MantineProvider>
      <Notifications />
      <QueryClientProvider client={client}>
        <MemoryRouter initialEntries={["/orders/abcdef12-0000"]}>
          <Routes>
            <Route path="orders/:id" element={<OrderPage />} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
  return posted;
}

describe("OrderPage", () => {
  it("shows lines, parties by role and the totals", async () => {
    renderPage();
    const line = (await screen.findByText("widget")).closest("tr")!;
    expect(within(line).getByText("A widget")).toBeInTheDocument();
    expect(within(line).getByText("£2.50")).toBeInTheDocument();
    expect(within(line).getAllByText("12")).toHaveLength(2);
    expect(screen.getByText("Acme Ltd")).toBeInTheDocument();
    expect(screen.getByText("vendor")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Ada Lovelace" })).toHaveAttribute("href", "/parties/p1");
    expect(screen.getByText("Total").nextSibling).toHaveTextContent("£31.73");
    expect(screen.getByText("Paid").nextSibling).toHaveTextContent("£0.00");
    expect(screen.getByText("Balance").nextSibling).toHaveTextContent("£31.73");
  });

  it("posts an action's event and re-renders from the response", async () => {
    const posted = renderPage();
    await userEvent.click(await screen.findByRole("button", { name: "Cancel the order" }));
    await waitFor(() => expect(posted).toEqual([{ type: "CANCEL", reason: "cancelled from the back office" }]));
    expect(await screen.findByText(/takes no more events/)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Cancel the order" })).not.toBeInTheDocument();
  });

  it("shows a refusal and leaves the order as it was", async () => {
    renderPage(() =>
      HttpResponse.json({ title: "Conflict", detail: "The order cannot be cancelled now" }, { status: 409 }),
    );
    await userEvent.click(await screen.findByRole("button", { name: "Cancel the order" }));
    expect(await screen.findByText("The order cannot be cancelled now")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Cancel the order" })).toBeInTheDocument();
    expect(screen.getByText("widget")).toBeInTheDocument();
  });

  it("shows the order's stock and holds despatch while it waits", async () => {
    renderPage(undefined, {
      ...open,
      stock: [{ product: "widget", state: "WAITING", serials: [], waitingPosition: 1, slots: [] }],
    });
    expect(await screen.findByText("On the waiting list (1st)")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Despatch 12 outstanding" })).toBeDisabled();
    expect(screen.getByText("Waiting for stock")).toBeInTheDocument();
  });

  it("receives an open purchase order", async () => {
    const posted = renderPage(() => HttpResponse.json({ ...open, kind: "PURCHASE" }), { ...open, kind: "PURCHASE" });
    await userEvent.click(await screen.findByRole("button", { name: "Receive" }));
    await waitFor(() => expect(posted).toEqual([{ type: "RECEIPT" }]));
  });

  it("refreshes cached stock after an order event", async () => {
    const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    client.setQueryData(["stock", "widget"], { tracked: true });
    renderPage(undefined, open, client);
    await userEvent.click(await screen.findByRole("button", { name: "Despatch 12 outstanding" }));
    await waitFor(() => expect(client.getQueryState(["stock", "widget"])?.isInvalidated).toBe(true));
  });
});
