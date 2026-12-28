import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { describe, expect, it } from "vitest";
import type { ExchangeRateView } from "../api/types";
import { formatMoney } from "../lib/money";
import { server } from "../test/server";
import { ExchangeRatesPage } from "./ExchangeRatesPage";

const currencies = [
  { code: "GBP", name: "Pound sterling", symbol: "£", minorUnitSymbol: "p", ratio: "100" },
  { code: "EUR", name: "Euro", symbol: "€", minorUnitSymbol: "c", ratio: "100" },
  { code: "USD", name: "US dollar", symbol: "$", minorUnitSymbol: "¢", ratio: "100" },
];

const usd: ExchangeRateView = {
  from: "GBP",
  to: "USD",
  rate: "1.27",
  validFrom: "2026-12-01T00:00:00Z",
  validTo: "2027-01-27T00:00:00Z",
  type: null,
};

function renderPage(onRate?: (body: unknown) => Response) {
  const seen: { path: string; body?: unknown; search?: string }[] = [];
  let rates: ExchangeRateView[] = [usd];
  server.use(
    http.get("/api/currencies", () => HttpResponse.json(currencies)),
    http.get("/api/exchange-rate-types", () =>
      HttpResponse.json([
        { identifier: "card", description: "Rates a card network applies", validFrom: null, validTo: null },
      ]),
    ),
    http.get("/api/exchange-rates", () => HttpResponse.json(rates)),
    http.post("/api/exchange-rates", async ({ request }) => {
      const body = await request.json();
      seen.push({ path: "rates", body });
      if (onRate) return onRate(body);
      rates = [...rates, { ...usd, to: "EUR", rate: "1.17" }];
      return HttpResponse.json({ ...usd, to: "EUR", rate: "1.17" }, { status: 201 });
    }),
    http.post("/api/exchange-rate-types", async ({ request }) => {
      const body = await request.json();
      seen.push({ path: "types", body });
      return HttpResponse.json({ ...(body as object), validFrom: null, validTo: null }, { status: 201 });
    }),
    http.get("/api/conversions", ({ request }) => {
      seen.push({ path: "conversions", search: new URL(request.url).search });
      return HttpResponse.json({
        amount: { amount: "100", currency: "GBP" },
        converted: { amount: "127", currency: "USD" },
        rate: usd,
      });
    }),
  );
  render(
    <MantineProvider env="test">
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <ExchangeRatesPage />
      </QueryClientProvider>
    </MantineProvider>,
  );
  return seen;
}

async function choose(scope: HTMLElement, label: string, option: string) {
  const input = within(scope).getByRole("combobox", { name: label });
  await userEvent.click(input);
  const listbox = document.getElementById(input.getAttribute("aria-controls")!)!;
  await userEvent.click(await within(listbox).findByRole("option", { name: option }));
}

const region = (name: string) => screen.findByRole("region", { name });

describe("ExchangeRatesPage", () => {
  it("lists the currencies, the rate types and the rates", async () => {
    renderPage();
    const currencyCard = await region("Currencies");
    expect(await within(currencyCard).findByText("Pound sterling")).toBeInTheDocument();
    const types = await region("Rate types");
    expect(await within(types).findByText("Rates a card network applies")).toBeInTheDocument();
    const rates = await region("Rates");
    const row = (await within(rates).findByText("1.27")).closest("tr")!;
    expect(within(row).getByText("GBP")).toBeInTheDocument();
    expect(within(row).getByText("USD")).toBeInTheDocument();
    expect(within(row).getByText("Untyped")).toBeInTheDocument();
  });

  it("adds a rate", async () => {
    const seen = renderPage();
    const rates = await region("Rates");
    await within(rates).findByText("1.27");
    await choose(rates, "From", "GBP");
    await choose(rates, "To", "EUR");
    await userEvent.type(within(rates).getByLabelText("Rate"), "1.17");
    await userEvent.type(within(rates).getByLabelText("Valid from"), "2027-02-01");
    await choose(rates, "Type", "card");
    // a rate with no end would block every later rate for the pair, and nothing can end it, so the form asks for one
    expect(within(rates).getByRole("button", { name: "Add rate" })).toBeDisabled();
    await userEvent.type(within(rates).getByLabelText(/^Valid to/), "2027-03-01");
    await userEvent.click(within(rates).getByRole("button", { name: "Add rate" }));
    await waitFor(() =>
      expect(seen).toContainEqual({
        path: "rates",
        body: {
          from: "GBP",
          to: "EUR",
          rate: "1.17",
          validFrom: "2027-02-01T00:00:00Z",
          validTo: "2027-03-01T00:00:00Z",
          type: "card",
        },
      }),
    );
    expect(await within(rates).findByText("1.17")).toBeInTheDocument();
  });

  it("shows why a rate is refused", async () => {
    renderPage(() => HttpResponse.json({ detail: "a rate from GBP to USD already applies" }, { status: 409 }));
    const rates = await region("Rates");
    await within(rates).findByText("1.27");
    await choose(rates, "From", "GBP");
    await choose(rates, "To", "USD");
    await userEvent.type(within(rates).getByLabelText("Rate"), "1.3");
    await userEvent.type(within(rates).getByLabelText(/^Valid to/), "2027-03-01");
    await userEvent.click(within(rates).getByRole("button", { name: "Add rate" }));
    expect(await within(rates).findByText("a rate from GBP to USD already applies")).toBeInTheDocument();
  });

  it("adds a rate type", async () => {
    const seen = renderPage();
    const types = await region("Rate types");
    await userEvent.type(within(types).getByLabelText("Identifier"), "tourist");
    await userEvent.type(within(types).getByLabelText("Description"), "Bureau rates");
    await userEvent.click(within(types).getByRole("button", { name: "Add type" }));
    await waitFor(() =>
      expect(seen).toContainEqual({ path: "types", body: { identifier: "tourist", description: "Bureau rates" } }),
    );
  });

  it("converts an amount at the rate valid then", async () => {
    const seen = renderPage();
    const convert = await region("Convert");
    await userEvent.type(within(convert).getByLabelText("Amount"), "100");
    await choose(convert, "From", "GBP");
    await choose(convert, "To", "USD");
    await userEvent.type(within(convert).getByLabelText("On"), "2026-12-28");
    await userEvent.click(within(convert).getByRole("button", { name: "Convert" }));
    expect(
      await within(convert).findByText(`£100.00 = ${formatMoney({ amount: "127", currency: "USD" })} at 1.27`),
    ).toBeInTheDocument();
    expect(seen.find((s) => s.path === "conversions")?.search).toBe(
      "?amount=100&from=GBP&to=USD&at=2026-12-28T00%3A00%3A00Z",
    );
    expect(seen.some((s) => s.path === "rates")).toBe(false);
  });
});
