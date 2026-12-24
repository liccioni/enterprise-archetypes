import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter, Route, Routes, useLocation, useNavigate } from "react-router";
import { describe, expect, it } from "vitest";
import type { CaseSummary } from "../api/types";
import { server } from "../test/server";
import { CasesPage } from "./CasesPage";

const bob = { id: "r1", type: "Customer", partyId: "p1", partyName: "Bob Barker" };
const alice = { id: "r2", type: "Customer service representative", partyId: "p2", partyName: "Alice Adams" };

const rows: CaseSummary[] = [
  {
    id: "c1",
    title: "Late widgets",
    priority: "high",
    raisedBy: bob,
    caseManager: alice,
    open: true,
    start: "2026-01-02T10:00:00Z",
    threads: 2,
  },
  {
    id: "c2",
    title: "Wrong colour",
    priority: "low",
    raisedBy: bob,
    caseManager: alice,
    open: false,
    start: "2026-01-03T10:00:00Z",
    threads: 1,
  },
];

function Where() {
  return <p data-testid="where">{useLocation().pathname}</p>;
}

function CaseStub() {
  const navigate = useNavigate();
  return <button onClick={() => void navigate(-1)}>back</button>;
}

function renderPage(list: CaseSummary[] = rows) {
  server.use(http.get("/api/cases", () => HttpResponse.json(list)));
  render(
    <MantineProvider>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter initialEntries={["/cases"]}>
          <Where />
          <Routes>
            <Route path="cases" element={<CasesPage />} />
            <Route path="cases/:id" element={<CaseStub />} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
}

describe("CasesPage", () => {
  it("lists the open cases by default, with their details", async () => {
    renderPage();
    const row = (await screen.findByRole("link", { name: "Late widgets" })).closest("tr")!;
    expect(within(row).getByText("Bob Barker")).toBeInTheDocument();
    expect(within(row).getByText("Alice Adams")).toBeInTheDocument();
    expect(within(row).getByText("high")).toBeInTheDocument();
    expect(within(row).getByText("Open")).toBeInTheDocument();
    expect(within(row).getByText(new Date("2026-01-02T10:00:00Z").toLocaleString())).toBeInTheDocument();
    expect(within(row).getByText("2")).toBeInTheDocument();
    expect(screen.queryByText("Wrong colour")).not.toBeInTheDocument();
  });

  it("filters to closed or all cases", async () => {
    renderPage();
    await screen.findByText("Late widgets");
    await userEvent.click(screen.getByRole("radio", { name: "Closed" }));
    expect(screen.getByText("Wrong colour")).toBeInTheDocument();
    expect(screen.queryByText("Late widgets")).not.toBeInTheDocument();
    await userEvent.click(screen.getByRole("radio", { name: "All" }));
    expect(screen.getByText("Late widgets")).toBeInTheDocument();
    expect(screen.getByText("Wrong colour")).toBeInTheDocument();
  });

  it("links each title to its case, opening it with one history entry", async () => {
    renderPage();
    expect(await screen.findByRole("link", { name: "Late widgets" })).toHaveAttribute("href", "/cases/c1");
    await userEvent.click(screen.getByRole("link", { name: "Late widgets" }));
    await userEvent.click(await screen.findByRole("button", { name: "back" }));
    expect(screen.getByTestId("where")).toHaveTextContent(/^\/cases$/);
  });

  it("opens a case when its row is clicked", async () => {
    renderPage();
    await userEvent.click(await screen.findByText("Alice Adams"));
    expect(screen.getByTestId("where")).toHaveTextContent("/cases/c1");
  });

  it("says so when no case matches the filter, unlike an empty list", async () => {
    renderPage([rows[1]!]);
    expect(await screen.findByText("No cases match")).toBeInTheDocument();
    expect(screen.queryByText("No cases yet")).not.toBeInTheDocument();
  });

  it("shows only the problem when the list fails to load", async () => {
    server.use(
      http.get("/api/cases", () => HttpResponse.json({ title: "Boom", detail: "Cases are down" }, { status: 500 })),
    );
    render(
      <MantineProvider>
        <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
          <MemoryRouter>
            <CasesPage />
          </MemoryRouter>
        </QueryClientProvider>
      </MantineProvider>,
    );
    expect(await screen.findByText("Cases are down")).toBeInTheDocument();
    expect(screen.queryByText("No cases match")).not.toBeInTheDocument();
    expect(screen.queryByText("No cases yet")).not.toBeInTheDocument();
  });

  it("says so when there are no cases", async () => {
    renderPage([]);
    expect(await screen.findByText("No cases yet")).toBeInTheDocument();
  });
});
