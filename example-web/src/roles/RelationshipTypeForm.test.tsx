import { MantineProvider } from "@mantine/core";
import { Notifications } from "@mantine/notifications";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { describe, expect, it, vi } from "vitest";
import { server } from "../test/server";
import { RelationshipTypeForm } from "./RelationshipTypeForm";

function renderForm(roleTypes = ["Employee", "Employer", "Mentor"]) {
  const onDone = vi.fn();
  render(
    <MantineProvider>
      <Notifications />
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <RelationshipTypeForm roleTypes={roleTypes} onDone={onDone} />
      </QueryClientProvider>
    </MantineProvider>,
  );
  return onDone;
}

const define = () => userEvent.click(screen.getByRole("button", { name: "Define relationship type" }));

describe("RelationshipTypeForm", () => {
  it("defines a relationship type with its allowed pairs and requirements", async () => {
    let body: unknown;
    server.use(
      http.post("/api/rules/parse", () => HttpResponse.json({ name: "adult", terms: [] })),
      http.post("/api/relationship-types", async ({ request }) => {
        body = await request.json();
        return HttpResponse.json({ name: "Mentoring" }, { status: 201 });
      }),
    );
    const onDone = renderForm();
    await userEvent.type(screen.getByLabelText(/^Name/), "Mentoring");
    await userEvent.selectOptions(screen.getByLabelText("Client 1"), "Mentor");
    await userEvent.selectOptions(screen.getByLabelText("Supplier 1"), "Employee");
    await userEvent.click(screen.getByRole("button", { name: "Add pair" }));
    await userEvent.selectOptions(screen.getByLabelText("Client 2"), "Employer");
    await userEvent.selectOptions(screen.getByLabelText("Supplier 2"), "Employee");
    await userEvent.type(screen.getByLabelText("Requirements"), "adult: age >= 18");
    await define();

    await vi.waitFor(() => expect(onDone).toHaveBeenCalled());
    expect(body).toEqual({
      name: "Mentoring",
      allowed: [
        { client: "Mentor", supplier: "Employee" },
        { client: "Employer", supplier: "Employee" },
      ],
      requirements: { name: "adult", condition: "age >= 18" },
    });
  });

  it("asks for both role types of a pair", async () => {
    renderForm();
    await userEvent.type(screen.getByLabelText(/^Name/), "Mentoring");
    await define();
    expect(await screen.findAllByText("Choose a role type")).toHaveLength(2);
  });

  it("shows the server's reason for an unknown role type and keeps the form", async () => {
    server.use(
      http.post("/api/relationship-types", () =>
        HttpResponse.json({ title: "Not Found", detail: "no role type Ghost" }, { status: 404 }),
      ),
    );
    const onDone = renderForm(["Ghost", "Employee"]);
    await userEvent.type(screen.getByLabelText(/^Name/), "Haunting");
    await userEvent.selectOptions(screen.getByLabelText("Client 1"), "Ghost");
    await userEvent.selectOptions(screen.getByLabelText("Supplier 1"), "Employee");
    await define();

    expect(await screen.findByText("no role type Ghost")).toBeInTheDocument();
    expect(screen.getByLabelText(/^Name/)).toHaveValue("Haunting");
    expect(onDone).not.toHaveBeenCalled();
  });

  it("shows a syntax error in the requirements next to the field and defines nothing", async () => {
    const posted = vi.fn();
    server.use(
      http.post("/api/rules/parse", () =>
        HttpResponse.json({ title: "Bad Request", detail: "§12.16 expected an operand at column 7" }, { status: 400 }),
      ),
      http.post("/api/relationship-types", () => {
        posted();
        return HttpResponse.json({}, { status: 201 });
      }),
    );
    renderForm();
    await userEvent.type(screen.getByLabelText(/^Name/), "Mentoring");
    await userEvent.selectOptions(screen.getByLabelText("Client 1"), "Mentor");
    await userEvent.selectOptions(screen.getByLabelText("Supplier 1"), "Employee");
    await userEvent.type(screen.getByLabelText("Requirements"), "age >=");
    await define();

    expect(await screen.findByText(/expected an operand at column 7/)).toBeInTheDocument();
    expect(screen.getByLabelText("Requirements")).toHaveAttribute("aria-invalid", "true");
    expect(screen.getByLabelText("Requirements")).toHaveValue("age >=");
    expect(posted).not.toHaveBeenCalled();
  });
});
