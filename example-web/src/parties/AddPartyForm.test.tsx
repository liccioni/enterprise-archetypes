import { MantineProvider } from "@mantine/core";
import { Notifications } from "@mantine/notifications";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter, Route, Routes, useLocation } from "react-router";
import { describe, expect, it, vi } from "vitest";
import { server } from "../test/server";
import { AddPartyForm } from "./AddPartyForm";

function Where() {
  return <p data-testid="where">{useLocation().pathname}</p>;
}

function renderForm() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  const invalidate = vi.spyOn(client, "invalidateQueries");
  const onDone = vi.fn();
  render(
    <MantineProvider>
      <Notifications />
      <QueryClientProvider client={client}>
        <MemoryRouter initialEntries={["/parties"]}>
          <Where />
          <Routes>
            <Route path="*" element={<AddPartyForm onDone={onDone} />} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
  return { invalidate, onDone };
}

describe("AddPartyForm", () => {
  it("needs first and last name for a person, before any request", async () => {
    renderForm();
    await userEvent.click(screen.getByRole("button", { name: "Add" }));
    expect(await screen.findByText("Enter the first name")).toBeInTheDocument();
    expect(screen.getByText("Enter the last name")).toBeInTheDocument();
  });

  it("validates as you type and on leaving a field, without submitting", async () => {
    renderForm();
    await userEvent.click(screen.getByLabelText("First name"));
    await userEvent.tab();
    expect(await screen.findByText("Enter the first name")).toBeInTheDocument();
    await userEvent.type(screen.getByLabelText("First name"), "A");
    await waitFor(() => expect(screen.queryByText("Enter the first name")).not.toBeInTheDocument());
  });

  it("needs a name for an organization", async () => {
    renderForm();
    await userEvent.click(screen.getByText("Organization"));
    await userEvent.click(screen.getByRole("button", { name: "Add" }));
    expect(await screen.findByText("Enter the name")).toBeInTheDocument();
  });

  it("shows the server's problem", async () => {
    server.use(
      http.post("/api/parties", () =>
        HttpResponse.json({ title: "Bad request", detail: "Name is taken" }, { status: 400 }),
      ),
    );
    renderForm();
    await userEvent.type(screen.getByLabelText("First name"), "Ada");
    await userEvent.type(screen.getByLabelText("Last name"), "Lovelace");
    await userEvent.click(screen.getByRole("button", { name: "Add" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Name is taken");
  });

  it("adds the party, notifies, refreshes the list and opens the party", async () => {
    let body: unknown;
    server.use(
      http.post("/api/parties", async ({ request }) => {
        body = await request.json();
        return HttpResponse.json(
          {
            id: "p9",
            kind: "PERSON",
            name: "Ada Lovelace",
            description: null,
            registeredIdentifiers: [],
            addresses: [],
          },
          { status: 201 },
        );
      }),
    );
    const { invalidate, onDone } = renderForm();
    await userEvent.type(screen.getByLabelText("First name"), "Ada");
    await userEvent.type(screen.getByLabelText("Last name"), "Lovelace");
    await userEvent.type(screen.getByLabelText("Email"), "ada@example.org");
    await userEvent.click(screen.getByRole("button", { name: "Add" }));
    expect(await screen.findByText("Added Ada Lovelace")).toBeInTheDocument();
    await waitFor(() => expect(screen.getByTestId("where")).toHaveTextContent("/parties/p9"));
    expect(onDone).toHaveBeenCalled();
    expect(invalidate).toHaveBeenCalledWith({ queryKey: ["parties"] });
    expect(body).toMatchObject({
      kind: "PERSON",
      givenName: "Ada",
      familyName: "Lovelace",
      addresses: [{ kind: "EMAIL", emailAddress: "ada@example.org", uses: ["home"] }],
    });
  });
});
