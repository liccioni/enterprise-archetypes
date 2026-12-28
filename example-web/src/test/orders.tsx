import { MantineProvider } from "@mantine/core";
import { Notifications, notifications } from "@mantine/notifications";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render } from "@testing-library/react";
import { http, HttpResponse } from "msw";
import type { ReactElement } from "react";
import { MemoryRouter } from "react-router";
import type { OrderView } from "../api/types";
import { server } from "./server";

export const gbp = (amount: string) => ({ amount, currency: "GBP" });

/** An open sales order for 12 widgets at 2.50 with 17.5% VAT, nothing paid, no events past opening. */
export function orderFixture(over: Partial<OrderView> = {}): OrderView {
  return {
    id: "abcdef12-0000",
    kind: "SALES",
    status: "OPEN",
    dateCreated: "2026-01-02T03:04:05Z",
    salesChannel: "web",
    parties: { VENDOR: { id: "v1", name: "Acme Ltd" }, PURCHASER: { id: "p1", name: "Ada Lovelace" } },
    lines: [
      {
        id: "1",
        productType: "widget",
        description: "A widget",
        numberOrdered: 12,
        numberOutstanding: 12,
        unitPrice: gbp("2.5"),
        taxes: [{ type: "VAT", rate: "17.5" }],
      },
    ],
    total: gbp("35.25"),
    amountPaid: gbp("0"),
    balance: gbp("35.25"),
    stock: [],
    discounts: [],
    discountedTotal: gbp("35.25"),
    amountInvoiced: gbp("0"),
    termsAndConditions: null,
    orderReceiver: { id: "p1", name: "Ada Lovelace" },
    history: [{ index: 0, type: "Open", summary: "Opened", identifier: null, lines: [], unassessed: [] }],
    converted: null,
    ...over,
  };
}

export type Posted = { path: string; body: unknown };

/**
 * Renders an order component with a query client and router, answering every POST under /api/orders/:id with the
 * order, and records each POST's last path segment and body.
 */
export function renderWithOrder(element: ReactElement, answer: OrderView = orderFixture()) {
  notifications.clean(); // the store is global: an earlier test's notices would still be shown
  const posted: Posted[] = [];
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  server.use(
    http.get("/api/parties", () =>
      HttpResponse.json([
        { id: "p1", kind: "PERSON", name: "Ada Lovelace", description: null, addresses: [], roles: [] },
        { id: "p2", kind: "PERSON", name: "Carol Smith", description: null, addresses: [], roles: [] },
      ]),
    ),
    http.post("/api/orders/:id/:kind", async ({ request, params }) => {
      posted.push({ path: String(params.kind), body: await request.json() });
      return HttpResponse.json(answer);
    }),
  );
  render(
    <MantineProvider>
      <Notifications />
      <QueryClientProvider client={client}>
        <MemoryRouter>{element}</MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
  return { posted, client };
}
