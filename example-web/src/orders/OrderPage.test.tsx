import { MantineProvider } from "@mantine/core";
import { Notifications } from "@mantine/notifications";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { Link, MemoryRouter, Route, Routes } from "react-router";
import { describe, expect, it } from "vitest";
import type { OrderView } from "../api/types";
import { formatMoney } from "../lib/money";
import { orderFixture } from "../test/orders";
import { server } from "../test/server";
import { OrderPage } from "./OrderPage";

const gbp = (amount: string) => ({ amount, currency: "GBP" });

const open: OrderView = {
  ...orderFixture(),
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
      taxes: [{ type: "VAT", rate: "5.75" }],
    },
  ],
  total: gbp("31.725"),
  discountedTotal: gbp("31.725"),
  amountPaid: gbp("0"),
  balance: gbp("31.725"),
  stock: [],
};

const usd = (amount: string) => ({ amount, currency: "USD" });

function convertedTo(currency: string) {
  return currency === "USD"
    ? {
        currency,
        rate: "1.27",
        rateValidFrom: "2026-01-01T00:00:00Z",
        total: usd("40.29075"),
        discountedTotal: usd("40.29075"),
        amountInvoiced: usd("0"),
        amountPaid: usd("0"),
        balance: usd("40.29075"),
      }
    : {
        currency,
        rate: null,
        rateValidFrom: null,
        total: null,
        discountedTotal: null,
        amountInvoiced: null,
        amountPaid: null,
        balance: null,
      };
}

async function choose(label: string, option: string) {
  const input = screen.getByRole("combobox", { name: label });
  await userEvent.click(input);
  const listbox = document.getElementById(input.getAttribute("aria-controls")!)!;
  await userEvent.click(await within(listbox).findByRole("option", { name: option }));
}

function renderPage(
  onEvent?: (body: unknown) => Response | undefined,
  shown: OrderView = open,
  client = new QueryClient({ defaultOptions: { queries: { retry: false } } }),
) {
  const posted: unknown[] = [];
  server.use(
    http.get("/api/orders/:id", ({ request }) => {
      const currency = new URL(request.url).searchParams.get("currency");
      return HttpResponse.json(currency ? { ...shown, converted: convertedTo(currency) } : shown);
    }),
    http.get("/api/currencies", () =>
      HttpResponse.json(
        ["GBP", "EUR", "USD"].map((code) => ({ code, name: code, symbol: code, minorUnitSymbol: null, ratio: "100" })),
      ),
    ),
    http.get("/api/parties", () => HttpResponse.json([])),
    http.post("/api/orders/:id/events", async ({ request }) => {
      const body = await request.json();
      posted.push(body);
      return onEvent?.(body) ?? HttpResponse.json({ ...open, status: "CANCELLED" });
    }),
  );
  render(
    <MantineProvider env="test">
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
    const details = screen.getByText("Sales channel", { exact: false }).closest(".mantine-Card-root") as HTMLElement;
    expect(within(details).getByText("vendor")).toBeInTheDocument(); // the party editor lists roles too
    // purchaser and order receiver
    for (const link of screen.getAllByRole("link", { name: "Ada Lovelace" })) {
      expect(link).toHaveAttribute("href", "/parties/p1");
    }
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

  it("shows the discounted total and the amount invoiced, and works the balance from the discounted total", async () => {
    renderPage(undefined, {
      ...open,
      discountedTotal: gbp("28.5525"),
      amountInvoiced: gbp("10"),
      amountPaid: gbp("5"),
      balance: gbp("23.5525"),
    });
    expect((await screen.findByText("Discounted")).nextSibling).toHaveTextContent("£28.55");
    expect(screen.getByText("Invoiced").nextSibling).toHaveTextContent("£10.00");
    expect(screen.getByText("Balance").nextSibling).toHaveTextContent("£23.55");
    expect(screen.getByRole("button", { name: "Take payment of £23.55" })).toBeInTheDocument();
  });

  it("shows the history, terms and order receiver, with the editors while open", async () => {
    renderPage(undefined, {
      ...open,
      termsAndConditions: "Payment within 30 days",
      orderReceiver: { id: "p1", name: "Ada Lovelace" },
      history: [
        { index: 0, type: "Open", summary: "Opened", identifier: null, lines: [], unassessed: [] },
        {
          index: 1,
          type: "AmendTermsAndConditions",
          summary: "Terms set",
          identifier: null,
          lines: [],
          unassessed: [],
        },
      ],
    });
    expect(await screen.findByRole("heading", { name: "History" })).toBeInTheDocument();
    expect(screen.getByText("Terms set")).toBeInTheDocument();
    const details = screen.getByText("Sales channel", { exact: false }).closest(".mantine-Card-root") as HTMLElement;
    expect(within(details).getByText("order receiver")).toBeInTheDocument();
    expect(screen.getByLabelText("Terms and conditions")).toHaveValue("Payment within 30 days");
    for (const heading of ["Amend lines", "Amend parties", "Money"]) {
      expect(screen.getByRole("heading", { name: heading })).toBeInTheDocument();
    }
  });

  it("shows the totals in another currency at the rate valid when the order was created", async () => {
    renderPage();
    await screen.findByText("widget");
    await choose("Show in", "USD");
    const converted = await screen.findByText(/In USD at 1.27/);
    const dollars = formatMoney(usd("40.29"));
    expect(converted).toHaveTextContent(`total ${dollars}`);
    expect(converted).toHaveTextContent(`balance ${dollars}`);
    expect(converted).toHaveTextContent("from 1 Jan 2026");
  });

  it("says when there's no rate rather than guessing one", async () => {
    renderPage();
    await screen.findByText("widget");
    await choose("Show in", "EUR");
    expect(await screen.findByText("No GBP→EUR rate on 2 Jan 2026")).toBeInTheDocument();
  });

  it("forgets the Show in currency on moving to another order", async () => {
    const dollars: OrderView = { ...open, id: "dollars-0000", total: usd("10"), discountedTotal: usd("10") };
    const asked: string[] = [];
    server.use(
      http.get("/api/orders/:id", ({ params, request }) => {
        const currency = new URL(request.url).searchParams.get("currency");
        asked.push(`${String(params.id)} ${currency ?? ""}`.trim());
        const order = params.id === dollars.id ? dollars : open;
        if (currency === order.total?.currency) return HttpResponse.json({ detail: "same currency" }, { status: 400 });
        return HttpResponse.json(currency ? { ...order, converted: convertedTo(currency) } : order);
      }),
      http.get("/api/currencies", () =>
        HttpResponse.json(
          ["GBP", "EUR", "USD"].map((code) => ({
            code,
            name: code,
            symbol: code,
            minorUnitSymbol: null,
            ratio: "100",
          })),
        ),
      ),
      http.get("/api/parties", () => HttpResponse.json([])),
    );
    render(
      <MantineProvider env="test">
        <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
          <MemoryRouter initialEntries={["/orders/abcdef12-0000"]}>
            <Routes>
              <Route
                path="orders/:id"
                element={
                  <>
                    <Link to="/orders/dollars-0000">Next order</Link>
                    <OrderPage />
                  </>
                }
              />
            </Routes>
          </MemoryRouter>
        </QueryClientProvider>
      </MantineProvider>,
    );
    await screen.findByText("widget");
    await choose("Show in", "USD");
    expect(await screen.findByText(/In USD at 1.27/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole("link", { name: "Next order" }));
    await waitFor(() => expect(asked).toContain("dollars-0000"));
    await screen.findByText("widget");
    expect(screen.getByRole("combobox", { name: "Show in" })).toHaveValue("");
    expect(screen.queryByText(/In USD at/)).not.toBeInTheDocument();
    expect(screen.queryByText("same currency")).not.toBeInTheDocument();
    expect(asked).not.toContain("dollars-0000 USD");
  });

  it("asks how a payment was made before taking it", async () => {
    const posted = renderPage();
    await userEvent.click(await screen.findByRole("button", { name: "Take payment of £31.73" }));
    expect(posted).toEqual([]);
    const paidBy = within(screen.getByRole("group", { name: "Paid by" }));
    await userEvent.click(paidBy.getByText("Cash"));
    await userEvent.click(screen.getByRole("button", { name: "Record payment" }));
    await waitFor(() =>
      expect(posted).toEqual([{ type: "ACCEPT_PAYMENT", amount: "31.73", currency: "GBP", method: { type: "CASH" } }]),
    );
  });

  it("takes a payment without recording how", async () => {
    const posted = renderPage();
    await userEvent.click(await screen.findByRole("button", { name: "Take payment of £31.73" }));
    await userEvent.click(screen.getByRole("button", { name: "Record payment" }));
    await waitFor(() => expect(posted).toEqual([{ type: "ACCEPT_PAYMENT", amount: "31.73", currency: "GBP" }]));
  });

  it("can put the payment off", async () => {
    renderPage();
    await userEvent.click(await screen.findByRole("button", { name: "Take payment of £31.73" }));
    await userEvent.click(screen.getByRole("button", { name: "Not now" }));
    expect(screen.queryByRole("group", { name: "Paid by" })).not.toBeInTheDocument();
  });

  it("takes the balance due when the payment is recorded, not when the form was opened", async () => {
    const discounted: OrderView = {
      ...open,
      discounts: [{ kind: "PERCENTAGE", percentage: "10", amount: null, reason: "loyal" }],
      discountedTotal: gbp("28.5525"),
      balance: gbp("28.5525"),
      history: [
        ...open.history,
        { index: 1, type: "Discount", summary: "10% off (loyal)", identifier: null, lines: [], unassessed: [] },
      ],
    };
    const posted = renderPage(() => {
      server.use(http.get("/api/orders/:id", () => HttpResponse.json(discounted))); // the page re-reads the order
      return HttpResponse.json(discounted);
    });
    await userEvent.click(await screen.findByRole("button", { name: "Take payment of £31.73" }));
    await userEvent.type(screen.getByLabelText("Discount"), "10");
    await userEvent.type(screen.getByLabelText(/Discount reason/), "loyal");
    await userEvent.click(screen.getByRole("button", { name: "Give discount" }));
    await screen.findByRole("button", { name: "Take payment of £28.55" });
    await userEvent.click(screen.getByRole("button", { name: "Record payment" }));
    await waitFor(() => expect(posted.at(-1)).toEqual({ type: "ACCEPT_PAYMENT", amount: "28.55", currency: "GBP" }));
  });

  it("forgets the payment details when the payment is put off", async () => {
    renderPage();
    await userEvent.click(await screen.findByRole("button", { name: "Take payment of £31.73" }));
    await userEvent.click(within(screen.getByRole("group", { name: "Paid by" })).getByText("Cheque"));
    await userEvent.type(screen.getByLabelText("Cheque number"), "000123");
    await userEvent.click(screen.getByRole("button", { name: "Not now" }));
    await userEvent.click(screen.getByRole("button", { name: "Take payment of £31.73" }));
    expect(screen.queryByLabelText("Cheque number")).not.toBeInTheDocument();
  });
});
