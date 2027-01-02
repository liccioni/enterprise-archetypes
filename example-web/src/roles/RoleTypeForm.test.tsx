import { MantineProvider } from "@mantine/core";
import { Notifications } from "@mantine/notifications";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { describe, expect, it, vi } from "vitest";
import { server } from "../test/server";
import { RoleTypeForm } from "./RoleTypeForm";

/** Parses any condition with a comparison; anything else is a syntax error at column 5. */
const parser = http.post("/api/rules/parse", async ({ request }) => {
  const rule = (await request.json()) as { name: string; condition: string };
  return /[<>=]/.test(rule.condition)
    ? HttpResponse.json({ name: rule.name, terms: [] })
    : HttpResponse.json(
        { title: "Bad Request", detail: "§12.16 expected a comparison at column 5 but found 18", column: 5 },
        { status: 400 },
      );
});

function renderForm() {
  const onDone = vi.fn();
  render(
    <MantineProvider>
      <Notifications />
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <RoleTypeForm onDone={onDone} />
      </QueryClientProvider>
    </MantineProvider>,
  );
  return onDone;
}

const define = () => userEvent.click(screen.getByRole("button", { name: "Define role type" }));

describe("RoleTypeForm", () => {
  it("defines a role type with its rules and its mandatory and optional responsibilities", async () => {
    let body: unknown;
    server.use(
      parser,
      http.post("/api/role-types", async ({ request }) => {
        body = await request.json();
        return HttpResponse.json({ name: "Reviewer" }, { status: 201 });
      }),
    );
    const onDone = renderForm();
    await userEvent.type(screen.getByLabelText(/^Name/), "Reviewer");
    await userEvent.type(screen.getAllByLabelText("Description")[0]!, "Reviews work");
    await userEvent.click(screen.getByLabelText("An organization"));
    await userEvent.type(screen.getAllByLabelText("Requirements")[0]!, "adult: age >= 18");

    await userEvent.click(screen.getByRole("button", { name: "Add responsibility" }));
    await userEvent.type(screen.getByLabelText(/^Responsibility/), "Review");
    await userEvent.type(screen.getByLabelText("Conditions of satisfaction"), "enough reviews: reviewsDone >= 3");
    await userEvent.click(screen.getByRole("button", { name: "Add responsibility" }));
    await userEvent.type(screen.getAllByLabelText(/^Responsibility/)[1]!, "Mentor");
    await userEvent.type(screen.getAllByLabelText("Requirements")[2]!, "seniority >= 3");
    await userEvent.click(screen.getAllByLabelText("Mandatory")[1]!);
    await define();

    await vi.waitFor(() => expect(onDone).toHaveBeenCalled());
    expect(body).toEqual({
      name: "Reviewer",
      description: "Reviews work",
      playedBy: ["PERSON", "ORGANIZATION"],
      requirements: { name: "adult", condition: "age >= 18" },
      mandatory: [{ name: "Review", conditions: { name: "enough reviews", condition: "reviewsDone >= 3" } }],
      optional: [{ name: "Mentor", requirements: { name: "requirements", condition: "seniority >= 3" } }],
    });
    expect(await screen.findByText("Defined Reviewer")).toBeInTheDocument();
  });

  it("shows a rule's syntax error next to its field, keeps the form and defines nothing", async () => {
    const posted = vi.fn();
    server.use(
      parser,
      http.post("/api/role-types", () => {
        posted();
        return HttpResponse.json({}, { status: 201 });
      }),
    );
    const onDone = renderForm();
    await userEvent.type(screen.getByLabelText(/^Name/), "Reviewer");
    await userEvent.type(screen.getAllByLabelText("Requirements")[0]!, "adult: age 18");
    await define();

    const requirements = screen.getAllByLabelText("Requirements")[0]!;
    expect(await screen.findByText(/expected a comparison at column 5/)).toBeInTheDocument();
    expect(requirements).toHaveAttribute("aria-invalid", "true");
    expect(requirements).toHaveValue("adult: age 18");
    expect(screen.getByLabelText(/^Name/)).toHaveValue("Reviewer");
    expect(posted).not.toHaveBeenCalled();
    expect(onDone).not.toHaveBeenCalled();
  });

  it("shows why the server refused it and keeps the form", async () => {
    server.use(
      parser,
      http.post("/api/role-types", () =>
        HttpResponse.json({ title: "Conflict", detail: "role type Employee is already defined" }, { status: 409 }),
      ),
    );
    const onDone = renderForm();
    await userEvent.type(screen.getByLabelText(/^Name/), "Employee");
    await define();

    expect(await screen.findByText("role type Employee is already defined")).toBeInTheDocument();
    expect(screen.getByLabelText(/^Name/)).toHaveValue("Employee");
    expect(onDone).not.toHaveBeenCalled();
  });

  it("asks for a name and who may play it before sending anything", async () => {
    renderForm();
    await userEvent.click(screen.getByLabelText("A person"));
    await define();
    expect(await screen.findByText("Enter the name")).toBeInTheDocument();
    expect(screen.getByText("Choose who may play it")).toBeInTheDocument();
  });
});
