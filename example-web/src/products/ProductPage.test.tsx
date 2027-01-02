import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter, Route, Routes } from "react-router";
import { describe, expect, it } from "vitest";
import type { PriceView, ProductView } from "../api/types";
import { formatMoney } from "../lib/money";
import { server } from "../test/server";
import { ProductPage } from "./ProductPage";

const money = (amount: string) => ({ amount, currency: "GBP" });
const volume: PriceView = {
  amount: money("8.50"),
  validFrom: null,
  validTo: "2027-01-01T00:00:00Z",
  preconditions: {
    name: "volume discount",
    rules: [
      {
        name: "tenOrMore",
        terms: [
          { type: "variable", name: "quantityOrdered" },
          { type: "number", value: "10" },
          { type: "operator", operator: "GREATER_THAN_OR_EQUAL_TO" },
        ],
      },
    ],
    ruleOverrides: [],
  },
};
const standard: PriceView = { amount: money("9.99"), validFrom: null, validTo: null, preconditions: null };
const product: ProductView = { id: "WIDGET-1", name: "Widget", description: "A widget", prices: [standard, volume] };

let requested: string[] = [];

function renderPage(shown: ProductView = product) {
  requested = [];
  server.use(
    http.get("/api/products/WIDGET-1", () => HttpResponse.json(shown)),
    http.get("/api/products/WIDGET-1/stock", () =>
      HttpResponse.json({
        tracked: true,
        available: 20,
        reserved: 0,
        onOrder: 0,
        needsRestock: false,
        reorderLevel: null,
        instances: [],
        waitingList: [],
      }),
    ),
    http.get("/api/products/WIDGET-1/prices", ({ request }) => {
      const quantity = new URL(request.url).searchParams.get("quantity") ?? "";
      requested.push(quantity);
      if (quantity === "99") {
        return HttpResponse.json({ title: "Bad request", detail: "The rule needs the fact isMember" }, { status: 400 });
      }
      return HttpResponse.json([volume, standard]);
    }),
  );
  render(
    <MantineProvider>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter initialEntries={["/products/WIDGET-1"]}>
          <Routes>
            <Route path="products/:id" element={<ProductPage />} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
}

describe("ProductPage", () => {
  it("shows the product's stock", async () => {
    renderPage();
    expect(await screen.findByText("Available 20 · Reserved 0 · On order 0")).toBeInTheDocument();
  });

  it("lists every price with its period and rule text", async () => {
    renderPage();
    const prices = await screen.findByRole("table", { name: "Prices" });
    const open = within(prices).getByText(formatMoney(standard.amount)).closest("tr")!;
    expect(within(open).getByText("for everyone")).toBeInTheDocument();
    expect(within(open).getAllByText("—")).toHaveLength(2);
    const discounted = within(prices).getByText(formatMoney(volume.amount)).closest("tr")!;
    expect(within(discounted).getByText("tenOrMore: quantityOrdered >= 10")).toBeInTheDocument();
    expect(within(discounted).getAllByText("—")).toHaveLength(1);
  });

  it("quotes the prices that apply to 12, cheapest first", async () => {
    renderPage();
    const quoted = await screen.findByRole("table", { name: "Quote" });
    const amounts = within(quoted)
      .getAllByRole("row")
      .slice(1)
      .map((row) => within(row).getAllByRole("cell")[0]!.textContent);
    expect(amounts).toEqual([formatMoney(volume.amount), formatMoney(standard.amount)]);
    expect(requested).toEqual(["12"]);
  });

  it("rejects a quantity of 0 before any request", async () => {
    renderPage();
    await screen.findByRole("table", { name: "Quote" });
    const input = screen.getByLabelText("Quantity");
    await userEvent.clear(input);
    await userEvent.type(input, "0");
    expect(await screen.findByText("Enter a quantity of at least 1")).toBeInTheDocument();
    expect(requested).toEqual(["12"]);
  });

  it("shows the server's detail when a quote can't be worked out", async () => {
    renderPage();
    await screen.findByRole("table", { name: "Quote" });
    const input = screen.getByLabelText("Quantity");
    await userEvent.clear(input);
    await userEvent.type(input, "99");
    await waitFor(() => expect(screen.getByRole("alert")).toHaveTextContent("The rule needs the fact isMember"));
  });

  it("shows a product sold by measure with its prices per unit and a quote by measure", async () => {
    const unit = (symbol: string, name: string) => ({ symbol, name, display: symbol, definition: null, system: null });
    const cable: ProductView = {
      id: "WIDGET-1",
      name: "Speaker cable",
      description: null,
      prices: [{ ...standard, amount: money("3"), perUnit: "£3.00 per m" }],
      measure: { preferred: unit("m", "meter"), possible: [unit("cm", "centimetre"), unit("ft", "foot")] },
    };
    renderPage(cable);
    expect(await screen.findByText("Sold by the meter, also in cm, ft")).toBeInTheDocument();
    expect(screen.getByText("£3.00 per m")).toBeInTheDocument();
    expect(screen.getByRole("region", { name: "Quote by measure" })).toBeInTheDocument();
  });

  it("has no quote by measure for a product counted in items", async () => {
    renderPage();
    await screen.findByText("Every price");
    expect(screen.queryByRole("region", { name: "Quote by measure" })).not.toBeInTheDocument();
    expect(screen.queryByText(/Sold by/)).not.toBeInTheDocument();
  });
});
