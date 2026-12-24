import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter, Route, Routes, useLocation, useNavigate } from "react-router";
import { describe, expect, it } from "vitest";
import type { PartyRow } from "../api/types";
import { server } from "../test/server";
import { PartiesPage } from "./PartiesPage";

const rows: PartyRow[] = [
  {
    id: "p1",
    kind: "PERSON",
    name: "Ada Lovelace",
    description: null,
    addresses: [{ kind: "EMAIL", text: "ada@example.org", uses: [], validFrom: null, validTo: null }],
    roles: ["customer", "employee"],
  },
  { id: "p2", kind: "ORGANIZATION", name: "Acme Ltd", description: null, addresses: [], roles: [] },
  { id: "p3", kind: "PERSON", name: "Bob Barker", description: null, addresses: [], roles: ["supplier"] },
];

function Where() {
  return <p data-testid="where">{useLocation().pathname}</p>;
}

function PartyStub() {
  const navigate = useNavigate();
  return <button onClick={() => void navigate(-1)}>back</button>;
}

function renderPage(list: PartyRow[] = rows) {
  server.use(http.get("/api/parties", () => HttpResponse.json(list)));
  render(
    <MantineProvider>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter initialEntries={["/parties"]}>
          <Where />
          <Routes>
            <Route path="parties" element={<PartiesPage />} />
            <Route path="parties/:id" element={<PartyStub />} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
}

describe("PartiesPage", () => {
  it("opens a party with one history entry when its name is clicked", async () => {
    renderPage();
    await userEvent.click(await screen.findByRole("link", { name: "Ada Lovelace" }));
    await userEvent.click(await screen.findByRole("button", { name: "back" }));
    // A second push (from the row as well as the link) would leave us on the party page after one step back.
    expect(await screen.findByTestId("where")).toHaveTextContent(/^\/parties$/);
  });

  it("lists name, kind, first address and roles", async () => {
    renderPage();
    const ada = (await screen.findByText("Ada Lovelace")).closest("tr")!;
    expect(within(ada).getByText("person")).toBeInTheDocument();
    expect(within(ada).getByText("ada@example.org")).toBeInTheDocument();
    expect(within(ada).getByText("customer, employee")).toBeInTheDocument();
    const acme = screen.getByText("Acme Ltd").closest("tr")!;
    expect(within(acme).getByText("organization")).toBeInTheDocument();
    expect(within(acme).getAllByText("—").length).toBeGreaterThan(0);
  });

  it("filters by the search box", async () => {
    renderPage();
    await screen.findByText("Ada Lovelace");
    await userEvent.type(screen.getByPlaceholderText("Search parties"), "ac");
    expect(screen.getByText("Acme Ltd")).toBeInTheDocument();
    expect(screen.queryByText("Bob Barker")).not.toBeInTheDocument();
  });

  it("filters by kind", async () => {
    renderPage();
    await screen.findByText("Ada Lovelace");
    await userEvent.click(screen.getByText("Organization"));
    expect(screen.getByText("Acme Ltd")).toBeInTheDocument();
    expect(screen.queryByText("Ada Lovelace")).not.toBeInTheDocument();
  });

  it("says so when the filters match nothing, unlike an empty list", async () => {
    renderPage();
    await screen.findByText("Ada Lovelace");
    await userEvent.type(screen.getByPlaceholderText("Search parties"), "zzz");
    expect(screen.getByText("No parties match")).toBeInTheDocument();
    expect(screen.queryByText("No parties yet")).not.toBeInTheDocument();
  });

  it("links each name to its party", async () => {
    renderPage();
    expect(await screen.findByRole("link", { name: "Bob Barker" })).toHaveAttribute("href", "/parties/p3");
  });

  it("opens a party when its row is clicked", async () => {
    renderPage();
    await userEvent.click(await screen.findByText("Bob Barker"));
    expect(screen.getByTestId("where")).toHaveTextContent("/parties/p3");
  });

  it("says so when there are no parties", async () => {
    renderPage([]);
    expect(await screen.findByText("No parties yet")).toBeInTheDocument();
  });
});
