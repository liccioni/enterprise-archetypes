import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { describe, expect, it } from "vitest";
import type { MeasureView, UnitView } from "../api/types";
import { server } from "../test/server";
import { MeasuredQuoteCard } from "./MeasuredQuoteCard";

const unit = (symbol: string, name: string): UnitView => ({
  symbol,
  name,
  display: symbol,
  definition: null,
  system: null,
});
const measure: MeasureView = {
  preferred: unit("m", "meter"),
  possible: [unit("cm", "centimetre"), unit("ft", "foot")],
};

function renderCard(answer?: () => Response) {
  const seen: string[] = [];
  server.use(
    http.get("/api/products/CABLE-1/measured-quote", ({ request }) => {
      seen.push(new URL(request.url).search);
      return (
        answer?.() ??
        HttpResponse.json({
          quantity: { amount: "250", unit: "cm" },
          inPreferred: { amount: "2.5", unit: "m" },
          price: { amount: { amount: "3", currency: "GBP" }, validFrom: null, validTo: null, preconditions: null },
          cost: { amount: "7.5", currency: "GBP" },
          costPerUnit: "£3.00 per m",
        })
      );
    }),
  );
  render(
    <MantineProvider env="test">
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MeasuredQuoteCard productId="CABLE-1" measure={measure} />
      </QueryClientProvider>
    </MantineProvider>,
  );
  return seen;
}

async function quote(amount: string, unitSymbol: string) {
  const card = screen.getByRole("region", { name: "Quote by measure" });
  await userEvent.type(within(card).getByLabelText("Amount"), amount);
  const input = within(card).getByRole("combobox", { name: "Unit" });
  await userEvent.click(input);
  const listbox = document.getElementById(input.getAttribute("aria-controls")!)!;
  await userEvent.click(await within(listbox).findByRole("option", { name: unitSymbol }));
  await userEvent.click(within(card).getByRole("button", { name: "Quote" }));
  return card;
}

describe("MeasuredQuoteCard", () => {
  it("quotes a quantity in any unit the product is sold in", async () => {
    const seen = renderCard();
    const card = await quote("250", "cm");
    expect(await within(card).findByText("250 cm = 2.5 m: £7.50 at £3.00 per m")).toBeInTheDocument();
    expect(seen).toEqual(["?amount=250&unit=cm"]);
  });

  it("shows why a quote is refused", async () => {
    renderCard(() => HttpResponse.json({ detail: "no conversion from ft to m" }, { status: 400 }));
    const card = await quote("10", "ft");
    expect(await within(card).findByText("no conversion from ft to m")).toBeInTheDocument();
  });
});
