import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { describe, expect, it, vi } from "vitest";
import type { UnitView } from "../api/types";
import { server } from "../test/server";
import { UnitsPage } from "./UnitsPage";

const unit = (symbol: string, name: string, system: string | null = "SI"): UnitView => ({
  symbol,
  name,
  display: symbol,
  definition: null,
  system,
});
const meter = unit("m", "meter");
const cm = unit("cm", "centimetre", null);

const ROUNDED: Record<string, string> = {
  ROUND_UP: "31.73",
  ROUND_DOWN: "31.72",
  ROUND: "31.73",
  ROUND_UP_BY_STEP: "31.75",
  ROUND_DOWN_BY_STEP: "31.7",
  ROUND_TOWARDS_POSITIVE: "31.73",
  ROUND_TOWARDS_NEGATIVE: "31.72",
};

const currency = (code: string, symbol: string) => ({ code, name: code, symbol, minorUnitSymbol: null, ratio: "100" });

function renderPage(onUnit?: () => Response, conversions = [{ source: cm, target: meter, factor: "0.01" }]) {
  const seen: { path: string; body?: unknown; search?: string }[] = [];
  server.use(
    http.get("/api/currencies", () =>
      HttpResponse.json([currency("EUR", "€"), currency("GBP", "£"), currency("JPY", "¥")]),
    ),
    http.get("/api/units", () => HttpResponse.json([meter, unit("kg", "kilogram"), cm])),
    http.post("/api/units", async ({ request }) => {
      const body = await request.json();
      seen.push({ path: "units", body });
      return onUnit?.() ?? HttpResponse.json(unit("ft", "foot", null), { status: 201 });
    }),
    http.get("/api/units/describe", ({ request }) => {
      seen.push({ path: "describe", search: new URL(request.url).search });
      return HttpResponse.json({
        symbol: "kg*m*s^-2",
        name: "kilogram·meter·second^-2",
        display: "kg·m·s^-2",
        definition: "kilogram·meter·second^-2",
        system: "SI",
      });
    }),
    http.get("/api/unit-conversions", () => HttpResponse.json(conversions)),
    http.post("/api/unit-conversions", async ({ request }) => {
      const body = await request.json();
      seen.push({ path: "conversions", body });
      return HttpResponse.json({ source: meter, target: cm, factor: "100" }, { status: 201 });
    }),
    http.get("/api/quantities/convert", ({ request }) => {
      seen.push({ path: "convert", search: new URL(request.url).search });
      return HttpResponse.json({
        quantity: { amount: "250", unit: "cm" },
        converted: { amount: "2.5", unit: "m" },
        factor: "0.01",
      });
    }),
    http.get("/api/rounding", ({ request }) => {
      const params = new URL(request.url).searchParams;
      const strategy = params.get("strategy")!;
      seen.push({ path: "rounding", search: params.toString() });
      if (params.get("step") === "0") {
        return HttpResponse.json({ detail: "a step must be positive" }, { status: 400 });
      }
      return HttpResponse.json({ amount: params.get("amount"), strategy, rounded: ROUNDED[strategy] });
    }),
    http.get("/api/cost-per-unit", ({ request }) => {
      seen.push({ path: "cost", search: new URL(request.url).search });
      return HttpResponse.json({
        cost: { amount: "18.37", currency: "GBP" },
        unit: unit("man-hour", "man-hour", null),
        text: "£18.37 per man-hour",
      });
    }),
  );
  render(
    <MantineProvider env="test">
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <UnitsPage />
      </QueryClientProvider>
    </MantineProvider>,
  );
  return seen;
}

const region = (name: string) => screen.findByRole("region", { name });

async function choose(scope: HTMLElement, label: string | RegExp, option: string) {
  const input = within(scope).getByRole("combobox", { name: label });
  await userEvent.click(input);
  const listbox = document.getElementById(input.getAttribute("aria-controls")!)!;
  await userEvent.click(await within(listbox).findByRole("option", { name: option }));
}

describe("UnitsPage", () => {
  it("lists the built-in and added units", async () => {
    renderPage();
    const units = await region("Units");
    const row = (await within(units).findByText("centimetre")).closest("tr")!;
    expect(within(row).getByText("cm")).toBeInTheDocument();
    expect(within(row).getByText("added")).toBeInTheDocument();
    expect(within((await within(units).findByText("meter")).closest("tr")!).getByText("SI")).toBeInTheDocument();
  });

  it("adds a unit and shows a refusal", async () => {
    const seen = renderPage(() => HttpResponse.json({ detail: "a unit named metre already exists" }, { status: 409 }));
    const units = await region("Units");
    await userEvent.type(within(units).getByLabelText(/^Name/), "metre");
    await userEvent.type(within(units).getByLabelText(/^Symbol/), "mt");
    await userEvent.type(within(units).getByLabelText("Definition"), "the same");
    await userEvent.click(within(units).getByRole("button", { name: "Add unit" }));
    await waitFor(() =>
      expect(seen).toContainEqual({ path: "units", body: { name: "metre", symbol: "mt", definition: "the same" } }),
    );
    expect(await within(units).findByText("a unit named metre already exists")).toBeInTheDocument();
  });

  it("describes a derived unit as the library spells it", async () => {
    const seen = renderPage();
    const derived = await region("Derived units");
    await userEvent.type(within(derived).getByLabelText("Unit"), "kg m/s^2");
    await userEvent.click(within(derived).getByRole("button", { name: "Describe" }));
    expect(await within(derived).findByText("kg·m·s^-2")).toBeInTheDocument();
    expect(within(derived).getByText("kilogram·meter·second^-2", { exact: false })).toBeInTheDocument();
    expect(seen.find((s) => s.path === "describe")?.search).toBe("?unit=kg+m%2Fs%5E2");
  });

  it("lists and adds conversions", async () => {
    const seen = renderPage();
    const conversions = await region("Conversions");
    expect(await within(conversions).findByText("0.01")).toBeInTheDocument();
    await choose(conversions, /^From/, "m");
    await choose(conversions, /^To/, "cm");
    await userEvent.type(within(conversions).getByLabelText(/^Factor/), "100");
    await userEvent.click(within(conversions).getByRole("button", { name: "Add conversion" }));
    await waitFor(() =>
      expect(seen).toContainEqual({ path: "conversions", body: { source: "m", target: "cm", factor: "100" } }),
    );
  });

  it("converts a quantity", async () => {
    const seen = renderPage();
    const convert = await region("Convert");
    await userEvent.type(within(convert).getByLabelText("Amount"), "250");
    await choose(convert, "From", "cm");
    await choose(convert, "To", "m");
    await userEvent.click(within(convert).getByRole("button", { name: "Convert" }));
    expect(await within(convert).findByText("250 cm = 2.5 m (× 0.01)")).toBeInTheDocument();
    expect(seen.find((s) => s.path === "convert")?.search).toBe("?amount=250&from=cm&to=m");
  });

  it("rounds the amount with every strategy side by side", async () => {
    renderPage();
    const rounding = await region("Rounding");
    for (const [strategy, rounded] of Object.entries(ROUNDED)) {
      const row = (await within(rounding).findByText(strategy)).closest("tr")!;
      await waitFor(() => expect(within(row).getByText(rounded)).toBeInTheDocument());
    }
    const step = (await within(rounding).findByText("ROUND_UP_BY_STEP")).closest("tr")!;
    expect(within(step).getByText(/multiple of the step/)).toBeInTheDocument();
  });

  it("divides money by a quantity", async () => {
    const seen = renderPage();
    const cost = await region("Cost per unit");
    await userEvent.type(within(cost).getByLabelText("Amount"), "18.37");
    await userEvent.type(within(cost).getByLabelText("Quantity"), "1");
    await userEvent.type(within(cost).getByLabelText("Unit"), "man-hour");
    await userEvent.click(within(cost).getByRole("button", { name: "Divide" }));
    expect(await within(cost).findByText("18.37 GBP ÷ 1 man-hour = £18.37 per man-hour")).toBeInTheDocument();
    expect(seen.find((s) => s.path === "cost")?.search).toBe("?amount=18.37&currency=GBP&quantity=1&unit=man-hour");
    await userEvent.type(within(cost).getByLabelText("Quantity"), "0");
    expect(within(cost).queryByText(/per man-hour/)).not.toBeInTheDocument();
  });

  it("offers the currencies the app knows for a cost per unit", async () => {
    const seen = renderPage();
    const cost = await region("Cost per unit");
    await userEvent.type(within(cost).getByLabelText("Amount"), "500");
    await choose(cost, "Currency", "JPY");
    await userEvent.type(within(cost).getByLabelText("Quantity"), "2");
    await userEvent.type(within(cost).getByLabelText("Unit"), "kg");
    await userEvent.click(within(cost).getByRole("button", { name: "Divide" }));
    await waitFor(() =>
      expect(seen.find((s) => s.path === "cost")?.search).toBe("?amount=500&currency=JPY&quantity=2&unit=kg"),
    );
  });

  it("converts between derived units typed as references", async () => {
    const seen = renderPage();
    const convert = await region("Convert");
    await userEvent.type(within(convert).getByLabelText("Amount"), "1");
    await userEvent.type(within(convert).getByRole("combobox", { name: "From" }), "m^2");
    await userEvent.type(within(convert).getByRole("combobox", { name: "To" }), "cm^2");
    await userEvent.click(within(convert).getByRole("button", { name: "Convert" }));
    await waitFor(() => expect(seen.find((s) => s.path === "convert")?.search).toBe("?amount=1&from=m%5E2&to=cm%5E2"));
  });

  it("adds a conversion between typed derived units", async () => {
    const seen = renderPage();
    const conversions = await region("Conversions");
    await userEvent.type(within(conversions).getByRole("combobox", { name: /^From/ }), "m^2");
    await userEvent.type(within(conversions).getByRole("combobox", { name: /^To/ }), "cm^2");
    await userEvent.type(within(conversions).getByLabelText(/^Factor/), "10000");
    await userEvent.click(within(conversions).getByRole("button", { name: "Add conversion" }));
    await waitFor(() =>
      expect(seen).toContainEqual({ path: "conversions", body: { source: "m^2", target: "cm^2", factor: "10000" } }),
    );
  });

  it("keeps conversions whose symbols contain a dash apart", async () => {
    const error = vi.spyOn(console, "error").mockImplementation(() => {});
    const a = unit("a-b", "ab", null);
    const b = unit("a", "a", null);
    const c = unit("b-c", "bc", null);
    const d = unit("c", "c", null);
    renderPage(undefined, [
      { source: a, target: d, factor: "2" },
      { source: b, target: c, factor: "3" },
    ]);
    const conversions = await region("Conversions");
    expect(await within(conversions).findByText("2")).toBeInTheDocument();
    expect(within(conversions).getByText("3")).toBeInTheDocument();
    expect(error.mock.calls.flat().join(" ")).not.toMatch(/same key/);
    error.mockRestore();
  });

  it("says why a strategy can't round", async () => {
    renderPage();
    const rounding = await region("Rounding");
    const step = within(rounding).getByLabelText("Step");
    await userEvent.clear(step);
    await userEvent.type(step, "0");
    const row = within(rounding).getByText("ROUND_UP_BY_STEP").closest("tr")!;
    await waitFor(() => expect(row).toHaveTextContent("can't round: a step must be positive"));
  });

  it("waits for typing to stop before rounding", async () => {
    const seen = renderPage();
    const rounding = await region("Rounding");
    await waitFor(() => expect(seen.filter((s) => s.path === "rounding")).toHaveLength(7));
    const amount = within(rounding).getByLabelText("Amount to round");
    await userEvent.clear(amount);
    await userEvent.type(amount, "12.5");
    const row = within(rounding).getByText("ROUND_UP").closest("tr")!;
    await waitFor(() =>
      expect(seen.filter((s) => s.path === "rounding" && s.search?.includes("amount=12.5&"))).toHaveLength(7),
    );
    const amounts = new Set(
      seen.filter((s) => s.path === "rounding").map((s) => new URLSearchParams(s.search).get("amount")),
    );
    expect([...amounts]).toEqual(["31.725", "12.5"]);
    expect(row).toBeInTheDocument();
  });
});
