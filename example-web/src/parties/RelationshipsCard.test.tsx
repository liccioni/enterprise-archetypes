import { MantineProvider } from "@mantine/core";
import { Notifications } from "@mantine/notifications";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter } from "react-router";
import { describe, expect, it, vi } from "vitest";
import type { PartyRow, RoleView } from "../api/types";
import type { PartyRelationshipView, RelationshipTypeView } from "../roles/api";
import { server } from "../test/server";
import { RelationshipsCard } from "./RelationshipsCard";

const employment: PartyRelationshipView = {
  id: "2",
  type: "Employment",
  client: { role: "r9", roleType: "Employer", party: "p9", partyName: "Acme Ltd" },
  supplier: { role: "r1", roleType: "Employee", party: "p1", partyName: "Ada Lovelace" },
  validFrom: null,
  validTo: null,
};

const mentoring: PartyRelationshipView = {
  id: "1",
  type: "Mentoring",
  client: { role: "r1", roleType: "Mentor", party: "p1", partyName: "Ada Lovelace" },
  supplier: { role: "r7", roleType: "Mentee", party: "p7", partyName: null },
  validFrom: null,
  validTo: null,
};

const role = (id: string, party: string, type: string): RoleView => ({
  id,
  party,
  type,
  responsibilities: [],
  relationships: [],
});

const types: RelationshipTypeView[] = [
  {
    name: "Employment",
    description: null,
    allowed: [{ client: "Employer", supplier: "Employee" }],
    requirements: null,
  },
];

const parties: PartyRow[] = [
  { id: "p1", kind: "PERSON", name: "Ada Lovelace", description: null, addresses: [], roles: ["Employee"] },
  { id: "p9", kind: "ORGANIZATION", name: "Acme Ltd", description: null, addresses: [], roles: ["Employer"] },
];

function renderCard(relationships: PartyRelationshipView[] = [employment, mentoring]) {
  server.use(
    http.get("/api/parties/p1/relationships", () => HttpResponse.json(relationships)),
    http.get("/api/parties/p1/roles", () => HttpResponse.json([role("r1", "p1", "Employee")])),
    http.get("/api/parties/p9/roles", () => HttpResponse.json([role("r9", "p9", "Employer")])),
    http.get("/api/relationship-types", () => HttpResponse.json(types)),
    http.get("/api/parties", () => HttpResponse.json(parties)),
  );
  render(
    <MantineProvider>
      <Notifications />
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter>
          <RelationshipsCard partyId="p1" />
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
}

/** Opens the form and picks Ada's Employee role, Employment, and Acme's Employer role. */
async function fillTheForm() {
  await userEvent.click(await screen.findByRole("button", { name: "Form a relationship" }));
  const dialog = within(await screen.findByRole("dialog", { name: "Form a relationship" }));
  const role = dialog.getByLabelText("This party's role");
  await within(role).findByRole("option", { name: /^Employee/ });
  await userEvent.selectOptions(role, "r1");
  const type = dialog.getByLabelText("Relationship type");
  await within(type).findByRole("option", { name: "Employment" });
  await userEvent.selectOptions(type, "Employment");
  const other = dialog.getByLabelText("The other party");
  await within(other).findByRole("option", { name: "Acme Ltd" });
  await userEvent.selectOptions(other, "p9");
  const theirs = dialog.getByLabelText("Their role");
  await within(theirs).findByRole("option", { name: /^Employer/ });
  await userEvent.selectOptions(theirs, "r9");
  return dialog;
}

describe("RelationshipsCard", () => {
  it("lists the party's relationships, each linking to the other party, and no dates", async () => {
    renderCard();
    const employmentRow = within((await screen.findByText("Employment")).closest("tr")!);
    expect(employmentRow.getByText("Employee (supplier)")).toBeInTheDocument();
    expect(employmentRow.getByRole("link", { name: "Acme Ltd" })).toHaveAttribute("href", "/parties/p9");
    expect(employmentRow.getByText("Employer")).toBeInTheDocument();

    const mentoringRow = within(screen.getByText("Mentoring").closest("tr")!);
    expect(mentoringRow.getByText("Mentor (client)")).toBeInTheDocument();
    // A party whose name is gone is shown by its identifier.
    expect(mentoringRow.getByRole("link", { name: "p7" })).toHaveAttribute("href", "/parties/p7");

    const headers = screen.getAllByRole("columnheader").map((h) => h.textContent);
    expect(headers).toEqual(["Relationship", "As", "With", "Their role"]);
    expect(screen.queryByText(/open-ended|always|valid/i)).not.toBeInTheDocument();
  });

  it("says when the party is in none", async () => {
    renderCard([]);
    expect(await screen.findByText("In no relationships.")).toBeInTheDocument();
  });

  it("forms a relationship, the other party's role as client when the type allows only that way round", async () => {
    let body: unknown;
    server.use(
      http.post("/api/relationships", async ({ request }) => {
        body = await request.json();
        return HttpResponse.json({ client: "r9", supplier: "r1", type: "Employment" }, { status: 201 });
      }),
    );
    renderCard();
    const dialog = await fillTheForm();
    expect(dialog.getByText("Employer is the client, Employee the supplier.")).toBeInTheDocument();
    await userEvent.click(dialog.getByRole("button", { name: "Form relationship" }));

    await vi.waitFor(() => expect(body).toEqual({ client: "r9", supplier: "r1", type: "Employment" }));
    expect(await screen.findByText("Employment formed")).toBeInTheDocument();
  });

  it("shows the server's reason for a pair the type doesn't allow, and keeps the choices", async () => {
    server.use(
      http.get("/api/relationship-types", () =>
        HttpResponse.json([{ ...types[0], allowed: [{ client: "Manager", supplier: "Employee" }] }]),
      ),
      http.post("/api/relationships", () =>
        HttpResponse.json(
          {
            title: "Bad Request",
            detail: "§5.7 Employment doesn't allow Employee as client and Employer as supplier",
          },
          { status: 400 },
        ),
      ),
    );
    renderCard();
    const dialog = await fillTheForm();
    await userEvent.click(dialog.getByRole("button", { name: "Form relationship" }));

    expect(
      await dialog.findByText("§5.7 Employment doesn't allow Employee as client and Employer as supplier"),
    ).toBeInTheDocument();
    expect(dialog.getByLabelText("Their role")).toHaveValue("r9");
  });
});
