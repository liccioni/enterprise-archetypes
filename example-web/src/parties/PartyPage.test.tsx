import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter, Route, Routes } from "react-router";
import { describe, expect, it } from "vitest";
import type { CaseSummary, Facts, OrderSummary, PartyView, RoleView } from "../api/types";
import { server } from "../test/server";
import { PartyPage } from "./PartyPage";

const party: PartyView = {
  id: "p1",
  kind: "PERSON",
  name: "Ada Lovelace",
  description: "Mathematician",
  registeredIdentifiers: [{ identifier: "AB123", type: "passport", registrationAuthority: "UK" }],
  addresses: [
    {
      kind: "EMAIL",
      text: "ada@example.org",
      uses: ["home", "work"],
      validFrom: null,
      validTo: null,
    },
  ],
};

const employee: RoleView = { id: "r1", party: "p1", type: "Employee", responsibilities: [], relationships: [] };

const order: OrderSummary = {
  id: "abcdef12-0000",
  status: "OPEN",
  purchaser: { id: "p1", name: "Ada Lovelace" },
  total: { amount: "31.725", currency: "GBP" },
  dateCreated: "2026-01-02T03:04:05Z",
  discountedTotal: { amount: "28.5525", currency: "GBP" },
};

interface Setup {
  party?: PartyView;
  roles?: RoleView[];
  orders?: OrderSummary[];
  facts?: Facts;
  cases?: Record<string, CaseSummary[]>;
}

function renderPage(setup: Setup = {}) {
  let current = setup.party ?? party;
  let facts = setup.facts ?? { age: 34 };
  const seen: Record<string, unknown> = {};
  server.use(
    http.get("/api/parties/p1", () => HttpResponse.json(current)),
    http.get("/api/parties/missing", () => HttpResponse.json({ title: "Not found" }, { status: 404 })),
    http.get("/api/parties/p1/capabilities", () => HttpResponse.json(facts)),
    http.get("/api/parties/p1/roles", () => HttpResponse.json(setup.roles ?? [employee])),
    http.get("/api/parties/p1/relationships", () => HttpResponse.json([])),
    http.get("/api/role-types/:name", () =>
      HttpResponse.json({
        name: "Employee",
        description: null,
        playedBy: [],
        requirements: null,
        mandatory: [],
        optional: [],
      }),
    ),
    http.get("/api/orders", () => HttpResponse.json(setup.orders ?? [order])),
    http.get("/api/cases", ({ request }) =>
      HttpResponse.json(setup.cases?.[new URL(request.url).searchParams.get("raisedBy") ?? ""] ?? []),
    ),
    http.post("/api/parties/p1/addresses", async ({ request }) => {
      seen.address = await request.json();
      current = {
        ...current,
        addresses: [
          ...current.addresses,
          { kind: "GEOGRAPHIC", text: "1 High St, Leeds", uses: ["home"], validFrom: null, validTo: null },
        ],
      };
      return HttpResponse.json(current, { status: 201 });
    }),
    http.put("/api/parties/p1/capabilities", async ({ request }) => {
      facts = (await request.json()) as Facts;
      seen.facts = facts;
      return HttpResponse.json(facts);
    }),
  );
  render(
    <MantineProvider>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter initialEntries={["/parties/p1"]}>
          <Routes>
            <Route path="parties/:id" element={<PartyPage />} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
  return seen;
}

function renderMissing() {
  server.use(http.get("/api/parties/missing", () => HttpResponse.json({ title: "Not found" }, { status: 404 })));
  render(
    <MantineProvider>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter initialEntries={["/parties/missing"]}>
          <Routes>
            <Route path="parties/:id" element={<PartyPage />} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
}

describe("PartyPage", () => {
  it("has a card for the party's relationships", async () => {
    renderPage();
    expect(await screen.findByRole("heading", { name: "Relationships" })).toBeInTheDocument();
    expect(await screen.findByText("In no relationships.")).toBeInTheDocument();
  });

  it("shows the party, identifiers and addresses", async () => {
    renderPage();
    expect(await screen.findByRole("heading", { name: /Ada Lovelace/ })).toBeInTheDocument();
    expect(screen.getByText("person")).toBeInTheDocument();
    expect(screen.getByText("Mathematician")).toBeInTheDocument();
    expect(screen.getByText("AB123")).toBeInTheDocument();
    expect(screen.getByText("passport")).toBeInTheDocument();
    const row = screen.getByText("ada@example.org").closest("tr")!;
    expect(within(row).getByText("email")).toBeInTheDocument();
    expect(within(row).getByText("home, work")).toBeInTheDocument();
    expect(within(row).getByText("always")).toBeInTheDocument();
  });

  it("adds an address and refreshes", async () => {
    const seen = renderPage();
    await screen.findByText("ada@example.org");
    await userEvent.selectOptions(screen.getByLabelText("Kind of address"), "GEOGRAPHIC");
    await userEvent.type(screen.getByLabelText("Address line"), "1 High St");
    await userEvent.type(screen.getByLabelText("City"), "Leeds");
    await userEvent.click(screen.getByRole("button", { name: "Add address" }));
    expect(await screen.findByText("1 High St, Leeds")).toBeInTheDocument();
    expect(seen.address).toMatchObject({ kind: "GEOGRAPHIC", lines: ["1 High St"], city: "Leeds", uses: ["home"] });
  });

  it("asks to fill the address in when it is blank", async () => {
    renderPage();
    await screen.findByText("ada@example.org");
    await userEvent.click(screen.getByRole("button", { name: "Add address" }));
    expect(await screen.findByText("Fill in the address first.")).toBeInTheDocument();
  });

  it("shows capabilities as text and saves the parsed facts", async () => {
    const seen = renderPage();
    const input = await screen.findByLabelText("Capabilities");
    await waitFor(() => expect(input).toHaveValue("age=34"));
    await userEvent.clear(input);
    await userEvent.type(input, "age=35, member=true");
    await userEvent.click(screen.getByRole("button", { name: "Save" }));
    await waitFor(() => expect(seen.facts).toEqual({ age: 35, member: true }));
  });

  it("cannot save capabilities that failed to load, so it cannot wipe them", async () => {
    renderPage();
    server.use(http.get("/api/parties/p1/capabilities", () => HttpResponse.json({ title: "Boom" }, { status: 500 })));
    await screen.findByText("Boom");
    expect(screen.getByLabelText("Capabilities")).toBeDisabled();
    expect(screen.getByRole("button", { name: "Save" })).toBeDisabled();
  });

  it("says a malformed capability before submitting, and holds Save back", async () => {
    renderPage();
    const input = await screen.findByLabelText("Capabilities");
    await waitFor(() => expect(input).toHaveValue("age=34"));
    await userEvent.type(input, ", member");
    expect(await screen.findByText(/“member”/)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Save" })).toBeDisabled();
  });

  it("gives a role and shows a missing fact", async () => {
    renderPage({ roles: [] });
    server.use(
      http.post("/api/parties/p1/roles", async ({ request }) => {
        expect(await request.json()).toEqual({ type: "Employee" });
        return HttpResponse.json({ title: "Missing fact", detail: "Needs age" }, { status: 409 });
      }),
    );
    await screen.findByText("Plays no roles.");
    await userEvent.click(screen.getByRole("button", { name: "Give role" }));
    expect(await screen.findByText("Needs age")).toBeInTheDocument();
  });

  it("lists the party's orders with links", async () => {
    renderPage();
    const link = await screen.findByRole("link", { name: "abcdef12…" });
    expect(link).toHaveAttribute("href", "/orders/abcdef12-0000");
    const row = link.closest("tr")!;
    expect(within(row).getByText("open")).toBeInTheDocument();
    expect(within(row).getByText(/28\.55/)).toBeInTheDocument();
  });

  it("opens a new order for this party as the customer", async () => {
    renderPage();
    server.use(
      http.get("/api/parties", () =>
        HttpResponse.json([
          { id: "p1", kind: "PERSON", name: "Ada Lovelace", description: null, addresses: [], roles: [] },
        ]),
      ),
      http.get("/api/products", () => HttpResponse.json([])),
    );
    await userEvent.click(await screen.findByRole("button", { name: "New order" }));
    await waitFor(() => expect(screen.getByRole("combobox", { name: "Customer" })).toHaveValue("Ada Lovelace"));
  });

  it("lists the cases raised by each of the party's customer-side roles", async () => {
    const customer: RoleView = { id: "r-cust", party: "p1", type: "Customer", responsibilities: [], relationships: [] };
    const agent: RoleView = { ...customer, id: "r-agent", type: "Customer agent" };
    const ref = (id: string, type: string, partyName: string) => ({ id, type, partyId: `p-${id}`, partyName });
    const alice = ref("r-alice", "Customer service representative", "Alice Adams");
    const summary = (id: string, title: string, raisedBy: ReturnType<typeof ref>, open: boolean): CaseSummary => ({
      id,
      title,
      priority: "high",
      raisedBy,
      caseManager: alice,
      open,
      start: "2026-01-02T10:00:00Z",
      threads: 1,
    });
    renderPage({
      roles: [employee, customer, agent],
      cases: {
        "r-cust": [summary("c1", "Late widgets", ref("r-cust", "Customer", "Ada Lovelace"), true)],
        "r-agent": [summary("c2", "Wrong colour", ref("r-agent", "Customer agent", "Ada Lovelace"), false)],
        r1: [summary("c3", "Not a customer case", ref("r1", "Employee", "Ada Lovelace"), true)],
      },
    });
    const link = await screen.findByRole("link", { name: "Late widgets" });
    expect(link).toHaveAttribute("href", "/cases/c1");
    const row = link.closest("tr")!;
    expect(within(row).getByText("Customer")).toBeInTheDocument();
    expect(within(row).getByText("Alice Adams")).toBeInTheDocument();
    expect(within(row).getByText("Open")).toBeInTheDocument();
    const other = (await screen.findByRole("link", { name: "Wrong colour" })).closest("tr")!;
    expect(within(other).getByText("Customer agent")).toBeInTheDocument();
    expect(within(other).getByText("Closed")).toBeInTheDocument();
    expect(screen.queryByText("Not a customer case")).not.toBeInTheDocument();
  });

  it("has an empty state for addresses, roles and orders", async () => {
    renderPage({ party: { ...party, addresses: [], registeredIdentifiers: [] }, roles: [], orders: [] });
    expect(await screen.findByText(/An order needs a postal address/)).toBeInTheDocument();
    expect(await screen.findByText("Plays no roles.")).toBeInTheDocument();
    expect(await screen.findByText("No orders with this party.")).toBeInTheDocument();
    expect(await screen.findByText("Raised no cases.")).toBeInTheDocument();
  });

  it("says when there is no such party", async () => {
    renderMissing();
    expect(await screen.findByText("No party missing")).toBeInTheDocument();
  });
});
