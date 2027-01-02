import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { describe, expect, it, vi } from "vitest";
import type { RoleTypeView, RuleSetJson } from "../api/types";
import { server } from "../test/server";
import type { RelationshipTypeView } from "./api";
import { RolesPage } from "./RolesPage";

const rule = (name: string, variable: string, value: string): RuleSetJson => ({
  name,
  rules: [
    {
      name,
      terms: [
        { type: "variable", name: variable },
        { type: "number", value },
        { type: "operator", operator: "GREATER_THAN_OR_EQUAL_TO" },
      ],
    },
  ],
  ruleOverrides: [],
});

const employee: RoleTypeView = {
  name: "Employee",
  description: "Works for an employer",
  playedBy: ["PERSON"],
  requirements: rule("adult", "age", "18"),
  mandatory: [
    {
      name: "Timesheets",
      description: "Hand in timesheets",
      conditions: rule("on time", "timesheetsLate", "0"),
      requirements: null,
    },
  ],
  optional: [{ name: "Review", description: null, conditions: null, requirements: rule("senior", "seniority", "3") }],
};

const employer: RoleTypeView = {
  name: "Employer",
  description: null,
  playedBy: ["ORGANIZATION", "PERSON"],
  requirements: null,
  mandatory: [],
  optional: [],
};

const employment: RelationshipTypeView = {
  name: "Employment",
  description: "A contract of work",
  allowed: [{ client: "Employer", supplier: "Employee" }],
  requirements: null,
};

function renderPage(roleTypes = [employee, employer], relationshipTypes = [employment]) {
  server.use(
    http.get("/api/role-types", () => HttpResponse.json(roleTypes)),
    http.get("/api/relationship-types", () => HttpResponse.json(relationshipTypes)),
  );
  render(
    <MantineProvider>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <RolesPage />
      </QueryClientProvider>
    </MantineProvider>,
  );
}

const rowOf = async (name: string) => (await screen.findByText(name)).closest("tr")!;

describe("RolesPage", () => {
  it("lists each role type: who may play it, its requirements and its responsibilities with their rules", async () => {
    renderPage();
    const row = within(await rowOf("Employee"));
    expect(row.getByText("Works for an employer")).toBeInTheDocument();
    expect(row.getByText("person")).toBeInTheDocument();
    expect(row.getByText(/^adult: /)).toBeInTheDocument();
    expect(row.getByText("Timesheets")).toBeInTheDocument();
    expect(row.getByText("(mandatory)")).toBeInTheDocument();
    expect(row.getByText(/^on time: /)).toBeInTheDocument();
    expect(row.getByText("Review")).toBeInTheDocument();
    expect(row.getByText("(optional)")).toBeInTheDocument();
    expect(row.getByText(/^senior: /)).toBeInTheDocument();
    expect(within(await rowOf("Employer")).getByText("organization, person")).toBeInTheDocument();
  });

  it("lists a responsibility that is both mandatory and optional twice, without a key clash", async () => {
    const errors = vi.spyOn(console, "error");
    const both: RoleTypeView = {
      ...employer,
      name: "Steward",
      mandatory: [{ name: "Audit", description: null, conditions: null, requirements: null }],
      optional: [{ name: "Audit", description: null, conditions: null, requirements: null }],
    };
    renderPage([both], []);
    const row = within(await rowOf("Steward"));
    expect(row.getAllByText("Audit")).toHaveLength(2);
    expect(row.getByText("(mandatory)")).toBeInTheDocument();
    expect(row.getByText("(optional)")).toBeInTheDocument();
    expect(errors).not.toHaveBeenCalledWith(expect.stringContaining("same key"), expect.anything(), expect.anything());
    errors.mockRestore();
  });

  it("lists each relationship type with its allowed client → supplier pairs", async () => {
    renderPage();
    const row = within(await rowOf("Employment"));
    expect(row.getByText("A contract of work")).toBeInTheDocument();
    expect(row.getByText("Employer → Employee")).toBeInTheDocument();
  });

  it("says when there are none", async () => {
    renderPage([], []);
    expect(await screen.findByText("No role types.")).toBeInTheDocument();
    expect(screen.getByText("No relationship types.")).toBeInTheDocument();
  });

  it("opens the forms to define each, offering the role types known as a relationship's sides", async () => {
    renderPage();
    await rowOf("Employee");
    await userEvent.click(screen.getByRole("button", { name: "Define role type" }));
    expect(await screen.findByRole("dialog", { name: "Define a role type" })).toBeInTheDocument();
    await userEvent.keyboard("{Escape}");

    await userEvent.click(screen.getByRole("button", { name: "Define relationship type" }));
    const dialog = within(await screen.findByRole("dialog", { name: "Define a relationship type" }));
    const client = dialog.getByLabelText("Client 1");
    expect(
      within(client)
        .getAllByRole("option")
        .map((o) => o.textContent),
    ).toEqual(["Choose…", "Employee", "Employer"]);
  });

  it("shows why the lists couldn't load", async () => {
    server.use(
      http.get("/api/role-types", () => HttpResponse.json({ detail: "database down" }, { status: 500 })),
      http.get("/api/relationship-types", () => HttpResponse.json([])),
    );
    render(
      <MantineProvider>
        <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
          <RolesPage />
        </QueryClientProvider>
      </MantineProvider>,
    );
    expect(await screen.findByText("database down")).toBeInTheDocument();
  });
});
