import { MantineProvider } from "@mantine/core";
import { Notifications } from "@mantine/notifications";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter, Route, Routes, useLocation } from "react-router";
import { describe, expect, it, vi } from "vitest";
import type { CaseView } from "../api/types";
import { server } from "../test/server";
import { NewCaseForm } from "./NewCaseForm";

function Where() {
  return <p data-testid="where">{useLocation().pathname}</p>;
}

const role = (id: string, type: string, partyName: string) => ({ id, type, partyId: `p-${id}`, partyName });
const roles: Record<string, ReturnType<typeof role>[]> = {
  Customer: [role("r-bob", "Customer", "Bob Barker")],
  "Customer agent": [role("r-agent", "Customer agent", "Acme Agents")],
  "Customer service representative": [role("r-alice", "Customer service representative", "Alice Adams")],
};

function renderForm(post?: () => Response) {
  const posted: unknown[] = [];
  const onDone = vi.fn();
  server.use(
    http.get("/api/roles", ({ request }) => HttpResponse.json(roles[new URL(request.url).searchParams.get("type")!])),
    http.post("/api/cases", async ({ request }) => {
      posted.push(await request.json());
      return post?.() ?? HttpResponse.json({ id: "new-case-1" } as CaseView, { status: 201 });
    }),
  );
  render(
    <MantineProvider>
      <Notifications />
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter initialEntries={["/cases"]}>
          <Where />
          <Routes>
            <Route path="*" element={<NewCaseForm onDone={onDone} />} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
  return { posted, onDone };
}

async function openList(label: string) {
  const input = screen.getByRole("combobox", { name: label });
  await userEvent.click(input);
  return waitFor(() => {
    const id = input.getAttribute("aria-controls");
    const found = id ? document.getElementById(id) : null;
    if (!found) throw new Error("listbox not open");
    return found;
  });
}

async function choose(label: string, option: string) {
  const listbox = await openList(label);
  await userEvent.click(await within(listbox).findByText(option));
}

async function fillIn() {
  await userEvent.type(screen.getByLabelText("Title"), "Late widgets");
  await userEvent.type(screen.getByLabelText("Brief description"), "They came late");
  await choose("Raised by", "Bob Barker — Customer");
  await choose("Case manager", "Alice Adams — Customer service representative");
  await userEvent.type(screen.getByLabelText("Topic"), "delivery");
  await userEvent.type(screen.getByLabelText("Topic description"), "When they arrived");
  await userEvent.type(screen.getByLabelText("Content"), "Where are my widgets?");
}

describe("NewCaseForm", () => {
  it("offers customers and customer agents as raisers and representatives as managers", async () => {
    renderForm();
    const raisers = await openList("Raised by");
    expect(await within(raisers).findByText("Bob Barker — Customer")).toBeInTheDocument();
    expect(within(raisers).getByText("Acme Agents — Customer agent")).toBeInTheDocument();
    expect(within(raisers).queryByText(/Alice Adams/)).not.toBeInTheDocument();
    const managers = await openList("Case manager");
    expect(await within(managers).findByText("Alice Adams — Customer service representative")).toBeInTheDocument();
    expect(within(managers).queryByText(/Bob Barker/)).not.toBeInTheDocument();
  });

  it("starts the first message from the raiser to the case manager", async () => {
    renderForm();
    await choose("Raised by", "Bob Barker — Customer");
    await choose("Case manager", "Alice Adams — Customer service representative");
    expect(screen.getByRole("combobox", { name: "From" })).toHaveValue("Bob Barker — Customer");
    expect(screen.getByRole("combobox", { name: "To" })).toHaveValue("Alice Adams — Customer service representative");
  });

  it("asks for the required fields as you type, and refuses a message to its own sender", async () => {
    renderForm();
    await userEvent.type(screen.getByLabelText("Title"), "x");
    await userEvent.clear(screen.getByLabelText("Title"));
    expect(await screen.findByText("Enter a title")).toBeInTheDocument();
    await userEvent.type(screen.getByLabelText("Content"), "x");
    await userEvent.clear(screen.getByLabelText("Content"));
    expect(await screen.findByText("Enter what was said")).toBeInTheDocument();
    await choose("Raised by", "Bob Barker — Customer");
    await choose("To", "Bob Barker — Customer");
    expect(await screen.findByText("It must go to someone else")).toBeInTheDocument();
  });

  it.each(["a/b", "a;b", "a\\b"])("refuses the topic %s", async (topic) => {
    const { posted } = renderForm();
    await fillIn();
    await userEvent.clear(screen.getByLabelText("Topic"));
    await userEvent.type(screen.getByLabelText("Topic"), topic);
    expect(await screen.findByText("A topic can't contain / ; or \\")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Open case" }));
    expect(posted).toEqual([]);
  });

  it("posts the new case and opens it", async () => {
    const { posted, onDone } = renderForm();
    await fillIn();
    await userEvent.click(screen.getByText("Email"));
    await userEvent.click(screen.getByRole("button", { name: "Open case" }));
    await waitFor(() => expect(screen.getByTestId("where")).toHaveTextContent("/cases/new-case-1"));
    expect(onDone).toHaveBeenCalled();
    expect(posted).toEqual([
      {
        title: "Late widgets",
        briefDescription: "They came late",
        raisedBy: "r-bob",
        caseManager: "r-alice",
        priority: "normal",
        topicName: "delivery",
        topicDescription: "When they arrived",
        first: { supplier: "r-bob", client: "r-alice", channel: "EMAIL", content: "Where are my widgets?" },
      },
    ]);
  });

  it("shows the server's problem when it refuses the case", async () => {
    const { onDone } = renderForm(() =>
      HttpResponse.json({ title: "Conflict", detail: "The case manager is not a representative" }, { status: 409 }),
    );
    await fillIn();
    await userEvent.click(screen.getByRole("button", { name: "Open case" }));
    expect(await screen.findByText("The case manager is not a representative")).toBeInTheDocument();
    expect(onDone).not.toHaveBeenCalled();
  });
});
