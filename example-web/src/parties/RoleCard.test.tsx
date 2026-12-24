import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter } from "react-router";
import { describe, expect, it, vi } from "vitest";
import type { RoleTypeView, RoleView } from "../api/types";
import { server } from "../test/server";
import { RoleCard } from "./RoleCard";

const role: RoleView = {
  id: "r1",
  party: "p1",
  type: "Employee",
  relationships: [{ client: "r9", supplier: "r1", type: "Employment" }],
  responsibilities: [
    {
      name: "Review",
      description: "Review work",
      mandatory: true,
      validFrom: null,
      validTo: null,
      signedBy: null,
      signedAt: null,
      reason: null,
    },
    {
      name: "Sign off",
      description: null,
      mandatory: false,
      validFrom: "2026-01-01T00:00:00Z",
      validTo: null,
      signedBy: "p2",
      signedAt: null,
      reason: "approved",
    },
  ],
};

const type: RoleTypeView = {
  name: "Employee",
  description: null,
  playedBy: ["PERSON"],
  requirements: null,
  mandatory: [],
  optional: [
    { name: "Review", description: null, conditions: null, requirements: null },
    { name: "Mentor", description: null, conditions: null, requirements: null },
  ],
};

function renderCard(refreshed: () => void = () => {}) {
  server.use(
    http.get("/api/role-types/Employee", () => HttpResponse.json(type)),
    http.get("/api/parties/p2", () =>
      HttpResponse.json({ id: "p2", kind: "PERSON", name: "Grace Hopper", registeredIdentifiers: [], addresses: [] }),
    ),
  );
  render(
    <MantineProvider>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter>
          <RoleCard role={role} onChanged={refreshed} />
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
}

describe("RoleCard", () => {
  it("shows the type, relationships and each responsibility with its period and outcome", async () => {
    renderCard();
    expect(screen.getByText("Employee")).toBeInTheDocument();
    expect(screen.getByText(/Employment \(as supplier\)/)).toBeInTheDocument();
    expect(screen.getByText("Review work")).toBeInTheDocument();
    expect(screen.getByText("comes with the role")).toBeInTheDocument();
    expect(screen.getByText("always")).toBeInTheDocument();
    expect(screen.getByText(/ to …/)).toBeInTheDocument();
    expect(await screen.findByText(/Grace Hopper \(approved\)/)).toBeInTheDocument();
  });

  it("gives an optional responsibility the role does not yet hold", async () => {
    let body: unknown;
    server.use(
      http.post("/api/roles/r1/responsibilities", async ({ request }) => {
        body = await request.json();
        return HttpResponse.json({}, { status: 201 });
      }),
    );
    let changed = 0;
    renderCard(() => changed++);
    await userEvent.click(await screen.findByRole("button", { name: "Give" }));
    await vi.waitFor(() => expect(body).toEqual({ name: "Mentor" }));
    await vi.waitFor(() => expect(changed).toBe(1));
  });

  it("assesses an outcome and shows the verdict", async () => {
    let body: unknown;
    server.use(
      http.post("/api/roles/r1/responsibilities/Review/assessment", async ({ request }) => {
        body = await request.json();
        return HttpResponse.json({ satisfied: true });
      }),
    );
    renderCard();
    await userEvent.type(screen.getByLabelText("Outcome for Review"), "reviewsDone=4");
    await userEvent.click(screen.getAllByRole("button", { name: "Assess" })[0]!);
    expect(await screen.findByText("Satisfied")).toBeInTheDocument();
    expect(body).toEqual({ reviewsDone: 4 });
  });

  it("says a malformed outcome without calling the server", async () => {
    renderCard();
    await userEvent.type(screen.getByLabelText("Outcome for Review"), "oops");
    await userEvent.click(screen.getAllByRole("button", { name: "Assess" })[0]!);
    expect(await screen.findByRole("alert")).toHaveTextContent("“oops”");
  });
});
