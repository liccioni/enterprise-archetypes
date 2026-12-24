import { MantineProvider } from "@mantine/core";
import { Notifications } from "@mantine/notifications";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter, Route, Routes } from "react-router";
import { describe, expect, it } from "vitest";
import type { ActionView, CaseView, CommunicationView, RoleRef } from "../api/types";
import { server } from "../test/server";
import { CasePage } from "./CasePage";

const role = (id: string, type: string, partyName: string): RoleRef => ({ id, type, partyId: `p-${id}`, partyName });
const bob = role("r-bob", "Customer", "Bob Barker");
const alice = role("r-alice", "Customer service representative", "Alice Adams");
const carol = role("r-carol", "Customer service representative", "Carol Clark");
const roles: Record<string, RoleRef[]> = {
  Customer: [bob],
  "Customer agent": [],
  "Customer service representative": [alice, carol],
};

const message = (
  id: string,
  content: string,
  supplier: RoleRef,
  client: RoleRef,
  more: Partial<CommunicationView> = {},
): CommunicationView => ({
  id,
  supplier,
  client,
  participants: [],
  from: `${supplier.id}@example.org`,
  to: `${client.id}@example.org`,
  dateSent: null,
  dateReceived: "2026-01-02T10:00:00Z",
  initiatedByCustomerSide: true,
  content,
  outcome: null,
  previous: null,
  routing: null,
  actions: [],
  ...more,
});

const refund: ActionView = {
  description: "Refund the shipping",
  reason: "It was late",
  status: "OPEN",
  start: "2026-01-02T11:00:00Z",
  end: "2026-01-03T09:00:00Z",
  initiator: { partyId: "p-r-alice", partyName: "Alice Adams", when: "2026-01-02T11:00:00Z", reason: "Policy" },
  approvers: [{ partyId: "p-dan", partyName: "Dan Boss", when: "2026-01-02T12:00:00Z", reason: null }],
  possibleOutcomes: [
    { description: "Refund paid", reason: null },
    { description: "Refund refused", reason: null },
  ],
  actualOutcomes: [
    { description: "Refund approved", reason: null },
    { description: "Customer told", reason: "by phone" },
  ],
};

const kase: CaseView = {
  id: "c1",
  title: "Late widgets",
  briefDescription: "The widgets came late",
  priority: "high",
  raisedBy: bob,
  caseManager: alice,
  open: true,
  start: "2026-01-02T10:00:00Z",
  end: null,
  threads: [
    {
      topicName: "delivery",
      briefDescription: "When they arrive",
      open: true,
      start: "2026-01-02T10:00:00Z",
      end: null,
      terminator: null,
      communications: [
        message("m1", "Where are my widgets?", bob, alice, { participants: [carol] }),
        message("m2", "They ship on Friday", alice, bob, {
          previous: "m1",
          dateSent: "2026-01-02T10:30:00Z",
          dateReceived: null,
          initiatedByCustomerSide: false,
          actions: [refund],
        }),
        message("m3", "Over to you, Carol", alice, carol, {
          previous: "m1",
          routing: { reason: "Needs a specialist", isEscalation: true },
        }),
      ],
    },
    {
      topicName: "billing",
      briefDescription: "The invoice",
      open: true,
      start: "2026-01-03T10:00:00Z",
      end: null,
      terminator: null,
      communications: [message("b1", "I was charged twice", bob, alice)],
    },
    {
      topicName: "returns",
      briefDescription: "Sending one back",
      open: false,
      start: "2026-01-03T10:00:00Z",
      end: "2026-01-03T12:00:00Z",
      terminator: {
        partyId: "p-r-bob",
        partyName: "Bob Barker",
        when: "2026-01-03T12:00:00Z",
        reason: "Sorted by phone",
      },
      communications: [message("t1", "Can I return one?", bob, alice)],
    },
  ],
};

type Reply = (body: unknown) => Response | undefined;

function renderPage(id = "c1", reply?: Reply) {
  const posted: { path: string; body: unknown }[] = [];
  const record = async (request: Request, next: CaseView) => {
    const body: unknown = await request.text().then((t) => (t ? JSON.parse(t) : undefined));
    posted.push({ path: new URL(request.url).pathname, body });
    return reply?.(body) ?? HttpResponse.json(next);
  };
  server.use(
    http.get("/api/cases/c1", () => HttpResponse.json(kase)),
    http.get("/api/cases/missing", () => HttpResponse.json({ title: "Not found" }, { status: 404 })),
    http.get("/api/roles", ({ request }) => HttpResponse.json(roles[new URL(request.url).searchParams.get("type")!])),
    http.post("/api/cases/c1/threads/:topic/communications", ({ request }) => record(request, kase)),
    http.post("/api/cases/c1/threads", ({ request }) => record(request, kase)),
    http.post("/api/cases/c1/communications/:comm/actions", ({ request }) => record(request, kase)),
    http.post("/api/cases/c1/communications/:comm/actions/:index/outcomes", ({ request }) => record(request, kase)),
    http.post("/api/cases/c1/threads/:topic/end", ({ request }) =>
      record(request, {
        ...kase,
        threads: kase.threads.map((t) => (t.topicName === "delivery" ? { ...t, open: false } : t)),
      }),
    ),
    http.post("/api/cases/c1/close", ({ request }) =>
      record(request, { ...kase, open: false, end: "2026-01-04T10:00:00Z" }),
    ),
  );
  render(
    <MantineProvider>
      <Notifications />
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter initialEntries={[`/cases/${id}`]}>
          <Routes>
            <Route path="cases/:id" element={<CasePage />} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
  return posted;
}

/** The communication showing `content`, with its replies nested inside. */
const node = (content: string) => screen.getByText(content).closest("article")! as HTMLElement;
/** A button of the communication itself, not of a reply nested in it. */
const own = (content: string, name: string) => within(node(content)).getAllByRole("button", { name })[0]!;
const thread = (topic: string) => screen.getByRole("region", { name: topic });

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

describe("CasePage", () => {
  it("shows the case's title, status, priority, who raised and manages it, and when it opened", async () => {
    renderPage();
    expect(await screen.findByRole("heading", { name: "Late widgets" })).toBeInTheDocument();
    expect(screen.getByText("Open")).toBeInTheDocument();
    expect(screen.getByText("high priority")).toBeInTheDocument();
    expect(screen.getByText("The widgets came late")).toBeInTheDocument();
    expect(screen.getByText("Raised by").parentElement).toHaveTextContent("Bob Barker");
    expect(screen.getByRole("link", { name: "Bob Barker" })).toHaveAttribute("href", "/parties/p-r-bob");
    expect(screen.getByText("Managed by").parentElement).toHaveTextContent(
      "Alice Adams (Customer service representative)",
    );
    expect(screen.getByText("Opened").parentElement).toHaveTextContent(new Date(kase.start).toLocaleString());
  });

  it("shows each thread with its topic and its replies nested under what they answer", async () => {
    renderPage();
    await screen.findByText("Where are my widgets?");
    expect(within(thread("delivery")).getByText("When they arrive")).toBeInTheDocument();
    expect(within(thread("billing")).getByText("I was charged twice")).toBeInTheDocument();
    expect(within(thread("billing")).queryByText("Where are my widgets?")).not.toBeInTheDocument();
    expect(within(node("Where are my widgets?")).getByText("They ship on Friday")).toBeInTheDocument();
    expect(within(node("They ship on Friday")).queryByText("Over to you, Carol")).not.toBeInTheDocument();
    expect(within(node("Where are my widgets?")).getByText("Over to you, Carol")).toBeInTheDocument();
  });

  it("shows each communication's addresses, role types, participants and which side started it", async () => {
    renderPage();
    const first = await waitFor(() => node("Where are my widgets?"));
    const details = within(first).getByText(/r-bob@example\.org → r-alice@example\.org/);
    expect(details).toHaveTextContent("Customer to Customer service representative");
    expect(details).toHaveTextContent("with Carol Clark");
    expect(details).toHaveTextContent("started by the customer side");
    expect(
      within(node("They ship on Friday")).getByText(/r-alice@example\.org → r-bob@example\.org/),
    ).toHaveTextContent("started by a representative");
  });

  it("shows when an action ran, who started and approved it, and its possible outcomes", async () => {
    renderPage();
    const action = (await screen.findByText("Refund the shipping")).closest("[data-action]")! as HTMLElement;
    expect(within(action).getByText(/Possible outcomes: Refund paid, Refund refused/)).toBeInTheDocument();
    expect(within(action).getByText(/Started by Alice Adams/)).toHaveTextContent(
      `Started by Alice Adams ${new Date("2026-01-02T11:00:00Z").toLocaleString()} (Policy)`,
    );
    expect(within(action).getByText(/Approved by/)).toHaveTextContent("Dan Boss");
    expect(within(action).getByText(/^From /)).toHaveTextContent(
      `From ${new Date("2026-01-02T11:00:00Z").toLocaleString()} to ${new Date("2026-01-03T09:00:00Z").toLocaleString()}`,
    );
  });

  it("gives why an ended thread was ended", async () => {
    renderPage();
    await screen.findByText("Can I return one?");
    expect(within(thread("returns")).getByText(/by Bob Barker/)).toHaveTextContent("Sorted by phone");
  });

  it("marks an escalation and gives its reason", async () => {
    renderPage();
    const routing = await waitFor(() => node("Over to you, Carol"));
    expect(within(routing).getByText("Escalated")).toBeInTheDocument();
    expect(within(routing).getByText(/Needs a specialist/)).toBeInTheDocument();
  });

  it("shows an action's status and its outcomes", async () => {
    renderPage();
    const action = (await screen.findByText("Refund the shipping")).closest("[data-action]")! as HTMLElement;
    expect(within(action).getByText("open")).toBeInTheDocument();
    expect(within(action).getByText(/Refund approved/)).toBeInTheDocument();
    expect(within(action).getByText(/Customer told/)).toBeInTheDocument();
  });

  it("replies the other way round, to the communication answered", async () => {
    const posted = renderPage();
    await screen.findByText("They ship on Friday");
    await userEvent.click(own("They ship on Friday", "Reply"));
    await waitFor(() => expect(screen.getByRole("combobox", { name: "From" })).toHaveValue("Bob Barker — Customer"));
    expect(screen.getByRole("combobox", { name: "To" })).toHaveValue("Alice Adams — Customer service representative");
    await userEvent.type(screen.getByLabelText("Content"), "Thanks");
    await userEvent.click(screen.getByRole("button", { name: "Send reply" }));
    await waitFor(() =>
      expect(posted).toEqual([
        {
          path: "/api/cases/c1/threads/delivery/communications",
          body: { supplier: "r-bob", client: "r-alice", channel: "PHONE", content: "Thanks", previous: "m2" },
        },
      ]),
    );
    await waitFor(() => expect(screen.queryByRole("button", { name: "Send reply" })).not.toBeInTheDocument());
  });

  it("replies to a routing from whoever it went to, to the customer", async () => {
    renderPage();
    await screen.findByText("Over to you, Carol");
    await userEvent.click(own("Over to you, Carol", "Reply"));
    await waitFor(() =>
      expect(screen.getByRole("combobox", { name: "From" })).toHaveValue(
        "Carol Clark — Customer service representative",
      ),
    );
    expect(screen.getByRole("combobox", { name: "To" })).toHaveValue("Bob Barker — Customer");
  });

  it("routes a communication on, as an escalation when switched on", async () => {
    const posted = renderPage();
    await screen.findByText("Where are my widgets?");
    await userEvent.click(own("Where are my widgets?", "Route"));
    await waitFor(() =>
      expect(screen.getByRole("combobox", { name: "From" })).toHaveValue(
        "Alice Adams — Customer service representative",
      ),
    );
    await choose("To", "Carol Clark — Customer service representative");
    await userEvent.type(screen.getByLabelText("Content"), "Please take this");
    await userEvent.type(screen.getByLabelText("Reason"), "Billing expert");
    await userEvent.click(screen.getByRole("switch", { name: "Escalation" }));
    await userEvent.click(screen.getByRole("button", { name: "Send routing" }));
    await waitFor(() =>
      expect(posted).toEqual([
        {
          path: "/api/cases/c1/threads/delivery/communications",
          body: {
            supplier: "r-alice",
            client: "r-carol",
            channel: "PHONE",
            content: "Please take this",
            previous: "m1",
            routing: { reason: "Billing expert", isEscalation: true },
          },
        },
      ]),
    );
  });

  it("routes only between representatives, from whoever of the message is one", async () => {
    renderPage();
    await screen.findByText("Where are my widgets?");
    await userEvent.click(own("Where are my widgets?", "Route"));
    await waitFor(() =>
      expect(screen.getByRole("combobox", { name: "From" })).toHaveValue(
        "Alice Adams — Customer service representative",
      ),
    );
    expect(screen.getByRole("combobox", { name: "To" })).toHaveValue("");
    for (const label of ["From", "To"]) {
      const listbox = await openList(label);
      expect(await within(listbox).findByText("Carol Clark — Customer service representative")).toBeInTheDocument();
      expect(within(listbox).queryByText(/Bob Barker/)).not.toBeInTheDocument();
    }
  });

  it("routes a message a representative sent from that representative", async () => {
    renderPage();
    await screen.findByText("They ship on Friday");
    await userEvent.click(own("They ship on Friday", "Route"));
    await waitFor(() =>
      expect(screen.getByRole("combobox", { name: "From" })).toHaveValue(
        "Alice Adams — Customer service representative",
      ),
    );
  });

  it("refuses a thread topic with a slash, semicolon or backslash", async () => {
    const posted = renderPage();
    await userEvent.click(await screen.findByRole("button", { name: "New thread" }));
    await waitFor(() => expect(screen.getByRole("combobox", { name: "From" })).toHaveValue("Bob Barker — Customer"));
    await userEvent.type(screen.getByLabelText("Topic"), "a/b");
    expect(await screen.findByText("A topic can't contain / ; or \\")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Start thread" }));
    expect(posted).toEqual([]);
  });

  it("asks for a routing's reason as you type", async () => {
    renderPage();
    await screen.findByText("Where are my widgets?");
    await userEvent.click(own("Where are my widgets?", "Route"));
    await userEvent.type(screen.getByLabelText("Reason"), "x");
    await userEvent.clear(screen.getByLabelText("Reason"));
    expect(await screen.findByText("Say why it is routed")).toBeInTheDocument();
  });

  it("adds an action to a communication", async () => {
    const posted = renderPage();
    await screen.findByText("I was charged twice");
    await userEvent.click(own("I was charged twice", "Add action"));
    await userEvent.type(screen.getByLabelText("Description"), "Refund the duplicate");
    await userEvent.type(screen.getByLabelText("Reason"), "Charged twice");
    await userEvent.click(screen.getByRole("button", { name: "Save action" }));
    await waitFor(() =>
      expect(posted).toEqual([
        {
          path: "/api/cases/c1/communications/b1/actions",
          body: { description: "Refund the duplicate", reason: "Charged twice" },
        },
      ]),
    );
  });

  it("records an action's outcome", async () => {
    const posted = renderPage();
    await screen.findByText("Refund the shipping");
    await userEvent.click(screen.getByRole("button", { name: "Record outcome" }));
    await userEvent.type(screen.getByLabelText("Outcome"), "Refund paid");
    await userEvent.click(screen.getByRole("button", { name: "Save outcome" }));
    await waitFor(() =>
      expect(posted).toEqual([
        { path: "/api/cases/c1/communications/m2/actions/0/outcomes", body: { description: "Refund paid" } },
      ]),
    );
  });

  it("starts a new thread from the customer to the case manager", async () => {
    const posted = renderPage();
    await userEvent.click(await screen.findByRole("button", { name: "New thread" }));
    await waitFor(() => expect(screen.getByRole("combobox", { name: "From" })).toHaveValue("Bob Barker — Customer"));
    await userEvent.type(screen.getByLabelText("Topic"), "returns");
    await userEvent.type(screen.getByLabelText("Topic description"), "Sending one back");
    await userEvent.type(screen.getByLabelText("Content"), "How do I return one?");
    await userEvent.click(screen.getByRole("button", { name: "Start thread" }));
    await waitFor(() =>
      expect(posted).toEqual([
        {
          path: "/api/cases/c1/threads",
          body: {
            topicName: "returns",
            briefDescription: "Sending one back",
            first: { supplier: "r-bob", client: "r-alice", channel: "PHONE", content: "How do I return one?" },
          },
        },
      ]),
    );
  });

  it("ends a thread and then offers no more changes to it", async () => {
    const posted = renderPage();
    await screen.findByText("Where are my widgets?");
    await userEvent.click(within(thread("delivery")).getByRole("button", { name: "End thread" }));
    await waitFor(() => expect(posted).toEqual([{ path: "/api/cases/c1/threads/delivery/end", body: {} }]));
    await waitFor(() =>
      expect(within(thread("delivery")).queryByRole("button", { name: "End thread" })).not.toBeInTheDocument(),
    );
    expect(within(thread("delivery")).getByText("Ended")).toBeInTheDocument();
    expect(within(thread("delivery")).queryByRole("button", { name: "Reply" })).not.toBeInTheDocument();
    expect(within(thread("billing")).getByRole("button", { name: "End thread" })).toBeInTheDocument();
  });

  it("closes the case and then offers no more changes", async () => {
    const posted = renderPage();
    await userEvent.click(await screen.findByRole("button", { name: "Close case" }));
    await waitFor(() => expect(posted).toEqual([{ path: "/api/cases/c1/close", body: undefined }]));
    expect(await screen.findByText("Closed")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Close case" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "New thread" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "End thread" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Reply" })).not.toBeInTheDocument();
  });

  it("shows a refusal's detail and leaves the page as it was", async () => {
    renderPage("c1", () =>
      HttpResponse.json({ title: "Conflict", detail: "The case has open threads" }, { status: 409 }),
    );
    await userEvent.click(await screen.findByRole("button", { name: "Close case" }));
    expect(await screen.findByText("The case has open threads")).toBeInTheDocument();
    expect(screen.getByText("Open")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Close case" })).toBeInTheDocument();
  });

  it("says when there is no such case", async () => {
    renderPage("missing");
    expect(await screen.findByText("No case missing")).toBeInTheDocument();
  });
});
