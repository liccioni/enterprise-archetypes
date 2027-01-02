import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter, Route, Routes, useLocation } from "react-router";
import { describe, expect, it } from "vitest";
import type { ProductView } from "../api/types";
import { server } from "../test/server";
import { ProductsPage } from "./ProductsPage";

const price = { amount: { amount: "9.99", currency: "GBP" }, validFrom: null, validTo: null, preconditions: null };
const products: ProductView[] = [
  { id: "WIDGET-1", name: "Widget", description: null, prices: [price, price] },
  { id: "GADGET-1", name: "Gadget", description: "A gadget", prices: [price] },
];

function Where() {
  return <p data-testid="where">{useLocation().pathname}</p>;
}

function renderPage(list: ProductView[] = products) {
  server.use(http.get("/api/products", () => HttpResponse.json(list)));
  render(
    <MantineProvider>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter initialEntries={["/products"]}>
          <Where />
          <Routes>
            <Route path="products" element={<ProductsPage />} />
            <Route path="products/:id" element={<p>product page</p>} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
}

describe("ProductsPage", () => {
  it("lists name, id and number of prices", async () => {
    renderPage();
    const row = (await screen.findByText("Widget")).closest("tr")!;
    expect(within(row).getByText("WIDGET-1")).toBeInTheDocument();
    expect(within(row).getByText("2")).toBeInTheDocument();
  });

  it("filters by name", async () => {
    renderPage();
    await screen.findByText("Widget");
    await userEvent.type(screen.getByPlaceholderText("Search products"), "gad");
    expect(screen.getByText("Gadget")).toBeInTheDocument();
    expect(screen.queryByText("Widget")).not.toBeInTheDocument();
  });

  it("says so when the search matches nothing", async () => {
    renderPage();
    await screen.findByText("Widget");
    await userEvent.type(screen.getByPlaceholderText("Search products"), "zzz");
    expect(screen.getByText("No products match")).toBeInTheDocument();
  });

  it("opens a product when its row is clicked", async () => {
    renderPage();
    await userEvent.click(await screen.findByText("WIDGET-1"));
    expect(screen.getByTestId("where")).toHaveTextContent("/products/WIDGET-1");
  });

  it("says so when there are no products", async () => {
    renderPage([]);
    expect(await screen.findByText("No products yet")).toBeInTheDocument();
  });

  it("marks a product sold by measure", async () => {
    const metre = { symbol: "m", name: "meter", display: "m", definition: null, system: "SI" };
    renderPage([{ ...products[0], measure: { preferred: metre, possible: [] } }, products[1]]);
    const row = (await screen.findByText("Widget")).closest("tr")!;
    expect(within(row).getByText("by the meter")).toBeInTheDocument();
    expect(within((await screen.findByText("Gadget")).closest("tr")!).queryByText(/^by /)).not.toBeInTheDocument();
  });
});
