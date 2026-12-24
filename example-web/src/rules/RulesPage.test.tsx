import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { describe, expect, it } from "vitest";
import type { PartyRow, ProductView, RoleTypeView, RuleEvaluation, RuleSetJson, SavedRuleSet } from "../api/types";
import { server } from "../test/server";
import { PlaygroundProvider } from "./PlaygroundProvider";
import { RulesPage } from "./RulesPage";

const weekdayMember: RuleSetJson = {
  name: "weekday member",
  rules: [
    {
      name: "member",
      terms: [
        { type: "proposition", name: "isMember" },
        { type: "proposition", name: "isWeekend" },
        { type: "operator", operator: "NOT" },
        { type: "operator", operator: "AND" },
      ],
    },
    {
      name: "early",
      terms: [
        { type: "variable", name: "orderDate" },
        { type: "date", value: "2027-01-01T00:00:00Z" },
        { type: "operator", operator: "LESS_THAN" },
      ],
    },
  ],
  ruleOverrides: [],
};
const tenOrMore: RuleSetJson = {
  name: "10 or more",
  rules: [
    {
      name: "tenOrMore",
      terms: [
        { type: "variable", name: "quantityOrdered" },
        { type: "number", value: "10" },
        { type: "operator", operator: "GREATER_THAN_OR_EQUAL_TO" },
      ],
    },
  ],
  ruleOverrides: [],
};
const adult: RuleSetJson = {
  name: "adult",
  rules: [
    {
      name: "adult",
      terms: [
        { type: "variable", name: "age" },
        { type: "number", value: "18" },
        { type: "operator", operator: "GREATER_THAN_OR_EQUAL_TO" },
      ],
    },
  ],
  ruleOverrides: [],
};
const widget: ProductView = {
  id: "WIDGET-1",
  name: "Widget",
  description: null,
  prices: [
    { amount: { amount: "9.99", currency: "GBP" }, validFrom: null, validTo: null, preconditions: null },
    { amount: { amount: "8.50", currency: "GBP" }, validFrom: null, validTo: null, preconditions: tenOrMore },
  ],
};
const employee: RoleTypeView = {
  name: "Employee",
  description: null,
  playedBy: ["PERSON"],
  requirements: adult,
  mandatory: [],
  optional: [],
};
const alice: PartyRow = {
  id: "p1",
  kind: "PERSON",
  name: "Alice Smith",
  description: null,
  addresses: [],
  roles: [],
};
const evaluation: RuleEvaluation = {
  result: true,
  rules: [
    {
      name: "member",
      value: true,
      override: null,
      steps: [
        { position: 1, value: true },
        { position: 2, value: false },
        { position: 3, value: true },
        { position: 4, value: true },
      ],
    },
    {
      name: "early",
      value: true,
      override: null,
      steps: [
        { position: 1, value: "2026-12-01T10:00:00Z" },
        { position: 2, value: "2027-01-01T00:00:00Z" },
        { position: 3, value: true },
      ],
    },
  ],
};

interface Seen {
  method: string;
  path: string;
  body: unknown;
}

function renderPage(evaluate: () => Response = () => HttpResponse.json(evaluation)) {
  const seen: Seen[] = [];
  let saved: SavedRuleSet[] = [
    { id: "s1", name: "weekday member", savedAt: "2026-12-23T00:00:00Z" },
    { id: "s2", name: "volume discount", savedAt: "2026-12-23T00:00:00Z" },
  ];
  const record = async (request: Request) => {
    const body: unknown = request.method === "GET" || request.method === "DELETE" ? null : await request.json();
    seen.push({ method: request.method, path: new URL(request.url).pathname, body });
    return body as Record<string, unknown>;
  };
  server.use(
    http.get("/api/rule-sets", () => HttpResponse.json(saved)),
    http.get("/api/rule-sets/s1", () =>
      HttpResponse.json({ id: "s1", name: "weekday member", savedAt: "2026-12-23T00:00:00Z", ruleSet: weekdayMember }),
    ),
    http.post("/api/rule-sets", async ({ request }) => {
      const body = (await record(request)) as { ruleSet: RuleSetJson };
      if (saved.some((s) => s.name === body.ruleSet.name)) {
        return HttpResponse.json(
          { title: "Conflict", detail: `a rule set named "${body.ruleSet.name}" already exists` },
          { status: 409 },
        );
      }
      const stored = { id: "s3", name: body.ruleSet.name, savedAt: "2026-12-24T00:00:00Z", ruleSet: body.ruleSet };
      saved = [...saved, stored];
      return HttpResponse.json(stored, { status: 201 });
    }),
    http.put("/api/rule-sets/:id", async ({ request, params }) => {
      const body = (await record(request)) as { ruleSet: RuleSetJson };
      return HttpResponse.json({ id: params.id, name: body.ruleSet.name, savedAt: "x", ruleSet: body.ruleSet });
    }),
    http.delete("/api/rule-sets/:id", async ({ request, params }) => {
      await record(request);
      saved = saved.filter((s) => s.id !== params.id);
      return new HttpResponse(null, { status: 204 });
    }),
    http.post("/api/rules/parse", async ({ request }) => {
      const body = (await record(request)) as { name: string; condition: string };
      if (body.condition.includes("#")) {
        return HttpResponse.json(
          { title: "Bad Request", detail: '§12.16 unexpected character U+0023 "#" at column 3', column: 3 },
          { status: 400 },
        );
      }
      return HttpResponse.json({
        name: body.name,
        terms: [
          { type: "proposition", name: "isMember" },
          { type: "proposition", name: "isWeekend" },
          { type: "operator", operator: "OR" },
        ],
      });
    }),
    http.post("/api/rules/evaluate", async ({ request }) => {
      await record(request);
      return evaluate();
    }),
    http.get("/api/products/WIDGET-1", () => HttpResponse.json(widget)),
    http.get("/api/role-types/Employee", () => HttpResponse.json(employee)),
    http.get("/api/parties", () => HttpResponse.json([alice])),
  );
  render(
    <MantineProvider env="test">
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <PlaygroundProvider>
          <RulesPage />
        </PlaygroundProvider>
      </QueryClientProvider>
    </MantineProvider>,
  );
  return seen;
}

const card = (name: string) => screen.findByRole("region", { name: `Rule ${name}` });
const textOf = (region: HTMLElement) => within(region).getByRole<HTMLInputElement>("textbox", { name: "Rule as text" });

async function choose(label: string, option: string) {
  const input = screen.getByRole("combobox", { name: label });
  await userEvent.click(input);
  const listbox = await waitFor(() => {
    const id = input.getAttribute("aria-controls");
    const found = id ? document.getElementById(id) : null;
    if (!found) throw new Error("listbox not open");
    return found;
  });
  await userEvent.click(await within(listbox).findByText(option));
}

async function blockMenu(region: HTMLElement, block: string, item: string) {
  const group = within(region).getByRole("group", { name: `Block ${block}` });
  await userEvent.click(within(group).getAllByRole("button", { name: "Change this block" })[0]!);
  await userEvent.click(await screen.findByRole("menuitem", { name: item }));
}

async function fillFacts() {
  await userEvent.click(await screen.findByRole("checkbox", { name: "isMember" }));
  fireEvent.change(screen.getByLabelText("orderDate"), { target: { value: "2026-12-01T10:00" } });
}

describe("RulesPage", () => {
  it("opens weekday member with its blocks and text in step", async () => {
    renderPage();
    const member = await card("member");
    expect(textOf(member)).toHaveValue("isMember AND NOT isWeekend");
    expect(within(member).getByRole("group", { name: "Block AND" })).toBeInTheDocument();
    expect(within(member).getByRole("group", { name: "Block NOT" })).toBeInTheDocument();
    const names = within(member)
      .getAllByRole<HTMLInputElement>("textbox", { name: "proposition" })
      .map((input) => input.value);
    expect(names).toEqual(["isMember", "isWeekend"]);
    expect(textOf(await card("early"))).toHaveValue("orderDate < @2027-01-01T00:00:00Z");
    expect(screen.getByRole("textbox", { name: "Rule set name" })).toHaveValue("weekday member");
  });

  it("rewrites the text when a leaf is edited", async () => {
    renderPage();
    const member = await card("member");
    const weekend = within(member).getAllByRole("textbox", { name: "proposition" })[1]!;
    await userEvent.clear(weekend);
    await userEvent.type(weekend, "isHoliday{Enter}");
    expect(textOf(member)).toHaveValue("isMember AND NOT isHoliday");
    expect(screen.getByRole("checkbox", { name: "isHoliday" })).toBeInTheDocument();
  });

  it("changes, removes and refills blocks from their menus", async () => {
    renderPage();
    const member = await card("member");
    await blockMenu(member, "NOT", "Remove");
    expect(within(member).getByRole("group", { name: "Block ?" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Evaluate" })).toBeDisabled();
    expect(screen.getByText("Fill every ? block to evaluate.")).toBeInTheDocument();
    await blockMenu(member, "?", "proposition");
    expect(textOf(member)).toHaveValue("isMember AND isTrue");
    await blockMenu(member, "AND", "OR");
    expect(textOf(member)).toHaveValue("isMember OR isTrue");
    await blockMenu(member, "OR", "Wrap in NOT");
    expect(textOf(member)).toHaveValue("NOT (isMember OR isTrue)");
    expect(screen.getByRole("button", { name: "Evaluate" })).toBeEnabled();
  });

  it("applies text through the parser", async () => {
    const seen = renderPage();
    const member = await card("member");
    await userEvent.clear(textOf(member));
    await userEvent.type(textOf(member), "isMember OR isWeekend");
    await userEvent.click(within(member).getByRole("button", { name: "Apply text" }));
    expect(await within(member).findByRole("group", { name: "Block OR" })).toBeInTheDocument();
    expect(seen.find((s) => s.path === "/api/rules/parse")?.body).toEqual({
      name: "member",
      condition: "isMember OR isWeekend",
    });
  });

  it("shows a syntax error at its column and keeps the blocks", async () => {
    renderPage();
    const member = await card("member");
    await userEvent.clear(textOf(member));
    await userEvent.type(textOf(member), "a # b");
    await userEvent.click(within(member).getByRole("button", { name: "Apply text" }));
    expect(await within(member).findByText('§12.16 unexpected character U+0023 "#" at column 3')).toBeInTheDocument();
    await waitFor(() => expect(textOf(member).selectionStart).toBe(2));
    expect(textOf(member)).toHaveValue("a # b");
    expect(within(member).getByRole("group", { name: "Block AND" })).toBeInTheDocument();
  });

  it("evaluates with the facts and labels every block", async () => {
    const seen = renderPage();
    const member = await card("member");
    await fillFacts();
    await userEvent.click(screen.getByRole("button", { name: "Evaluate" }));
    expect(await screen.findByText('Rule set "weekday member" is true')).toBeInTheDocument();
    expect(within(member).getAllByText("true")).toHaveLength(3);
    expect(within(member).getAllByText("false")).toHaveLength(1);
    expect(within(member).getByText("This rule is true")).toBeInTheDocument();
    const request = seen.find((s) => s.path === "/api/rules/evaluate")?.body as {
      ruleSet: RuleSetJson;
      context: { elements: unknown[]; ruleOverrides: unknown[] };
    };
    expect(request.ruleSet.rules.map((r) => r.terms)).toEqual(weekdayMember.rules.map((r) => r.terms));
    expect(request.context.elements).toEqual([
      { type: "date", name: "orderDate", value: new Date("2026-12-01T10:00").toISOString() },
      { type: "proposition", name: "isMember", value: true },
      { type: "proposition", name: "isWeekend", value: false },
    ]);
    expect(request.context.ruleOverrides).toEqual([]);
  });

  it("clears the labels on any edit", async () => {
    renderPage();
    const member = await card("member");
    await fillFacts();
    await userEvent.click(screen.getByRole("button", { name: "Evaluate" }));
    await screen.findByText('Rule set "weekday member" is true');
    await blockMenu(member, "AND", "OR");
    expect(screen.queryByText('Rule set "weekday member" is true')).not.toBeInTheDocument();
    expect(within(member).queryByText("true")).not.toBeInTheDocument();
  });

  it("names the missing fact of a 422", async () => {
    renderPage(() =>
      HttpResponse.json(
        { title: "Unprocessable", detail: "no fact named isWeekend", fact: "isWeekend" },
        { status: 422 },
      ),
    );
    await card("member");
    await fillFacts();
    await userEvent.click(screen.getByRole("button", { name: "Evaluate" }));
    expect(await screen.findByText(/needs the fact isWeekend/)).toBeInTheDocument();
  });

  it("shows an evaluation problem next to the Evaluate button", async () => {
    renderPage(() =>
      HttpResponse.json(
        { title: "Unprocessable", detail: "no fact named isWeekend", fact: "isWeekend" },
        { status: 422 },
      ),
    );
    await card("member");
    await fillFacts();
    const evaluate = screen.getByRole("button", { name: "Evaluate" });
    await userEvent.click(evaluate);
    const alert = await screen.findByRole("alert");
    expect(evaluate.compareDocumentPosition(alert) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
  });

  it("shows a bad date from the server and keeps the blocks", async () => {
    renderPage(() =>
      HttpResponse.json({ title: "Bad Request", detail: "can't read the date 2027-01-01" }, { status: 400 }),
    );
    const early = await card("early");
    await fillFacts();
    await userEvent.click(screen.getByRole("button", { name: "Evaluate" }));
    expect(await screen.findByText("can't read the date 2027-01-01")).toBeInTheDocument();
    expect(within(early).getByRole("group", { name: "Block <" })).toBeInTheDocument();
  });

  it("keeps an override with its rule when renamed and shows it overridden", async () => {
    const seen = renderPage(() =>
      HttpResponse.json({
        result: true,
        rules: [
          { name: "member2", value: true, override: { why: "loyal", raisedBy: "p1" }, steps: null },
          evaluation.rules[1],
        ],
      }),
    );
    const member = await card("member");
    await screen.findByRole("option", { name: "Alice Smith" });
    await userEvent.type(screen.getByRole("textbox", { name: "Why" }), "loyal");
    await userEvent.click(screen.getByRole("button", { name: "Add override" }));
    expect(screen.getByText("member is true — loyal (raised by Alice Smith)")).toBeInTheDocument();

    const name = within(member).getByRole("textbox", { name: "Rule name" });
    await userEvent.clear(name);
    await userEvent.type(name, "member2");
    await userEvent.tab();
    expect(screen.getByText("member2 is true — loyal (raised by Alice Smith)")).toBeInTheDocument();

    await fillFacts();
    await userEvent.click(screen.getByRole("button", { name: "Evaluate" }));
    const renamed = await card("member2");
    expect(await within(renamed).findByText("Overridden: true — loyal (raised by Alice Smith)")).toBeInTheDocument();
    expect(within(renamed).queryByText("false")).not.toBeInTheDocument();
    const request = seen.find((s) => s.path === "/api/rules/evaluate")?.body as { ruleSet: RuleSetJson };
    expect(
      request.ruleSet.ruleOverrides.map((o) => [o.ruleName, o.override, o.why, o.raisedBy.partyIdentifier]),
    ).toEqual([["member2", true, "loyal", "p1"]]);

    await userEvent.click(within(renamed).getByRole("button", { name: "Remove rule" }));
    expect(screen.queryByText(/member2 is true/)).not.toBeInTheDocument();
  });

  it("asks for a reason before adding an override", async () => {
    renderPage();
    await card("member");
    await userEvent.click(screen.getByRole("button", { name: "Add override" }));
    expect(screen.getByText("An override needs a reason and who raised it.")).toBeInTheDocument();
  });

  it("saves an opened set with PUT", async () => {
    const seen = renderPage();
    await card("member");
    await userEvent.click(screen.getByRole("button", { name: "Save" }));
    const status = await screen.findByText('Saved "weekday member".');
    expect(screen.getByRole("button", { name: "Evaluate" }).compareDocumentPosition(status)).toBe(
      Node.DOCUMENT_POSITION_PRECEDING,
    );
    const put = seen.find((s) => s.method === "PUT");
    expect(put?.path).toBe("/api/rule-sets/s1");
    expect((put?.body as { ruleSet: RuleSetJson }).ruleSet).toEqual(weekdayMember);
  });

  it("opens a copy of the price rules of WIDGET-1 and saves it as new", async () => {
    const seen = renderPage();
    await card("member");
    await choose("Open", "10 or more");
    const rule = await card("tenOrMore");
    expect(textOf(rule)).toHaveValue("quantityOrdered >= 10");
    expect(screen.getByText('Opened a copy of "10 or more"; saving it saves a new rule set.')).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Delete" })).not.toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(await screen.findByText('Saved "10 or more".')).toBeInTheDocument();
    const post = seen.find((s) => s.method === "POST" && s.path === "/api/rule-sets");
    expect((post?.body as { ruleSet: RuleSetJson }).ruleSet).toEqual(tenOrMore);
    expect(screen.getByRole("button", { name: "Delete" })).toBeInTheDocument();
  });

  it("opens a copy of the Employee role's rules", async () => {
    renderPage();
    await card("member");
    await choose("Open", "adult");
    expect(textOf(await card("adult"))).toHaveValue("age >= 18");
  });

  it("shows a taken name's 409", async () => {
    renderPage();
    await card("member");
    await choose("Open", "10 or more");
    await card("tenOrMore");
    const name = screen.getByRole("textbox", { name: "Rule set name" });
    await userEvent.clear(name);
    await userEvent.type(name, "volume discount");
    await userEvent.click(screen.getByRole("button", { name: "Save" }));
    expect(await screen.findByText('a rule set named "volume discount" already exists')).toBeInTheDocument();
  });

  it("deletes the opened set and drops it from the open list", async () => {
    const seen = renderPage();
    await card("member");
    await userEvent.click(screen.getByRole("button", { name: "Delete" }));
    expect(await screen.findByText('Deleted "weekday member".')).toBeInTheDocument();
    expect(seen.find((s) => s.method === "DELETE")?.path).toBe("/api/rule-sets/s1");
    expect(screen.queryByRole("button", { name: "Delete" })).not.toBeInTheDocument();
    await userEvent.click(screen.getByRole("combobox", { name: "Open" }));
    await screen.findByText("volume discount");
    expect(screen.queryByRole("option", { name: "weekday member" })).not.toBeInTheDocument();
  });

  it("starts a new set with one empty rule, and adds rules", async () => {
    renderPage();
    await card("member");
    await userEvent.click(screen.getByRole("button", { name: "New" }));
    expect(await card("rule1")).toBeInTheDocument();
    expect(screen.getByRole("textbox", { name: "Rule set name" })).toHaveValue("my rules");
    expect(screen.getByText("The rules name no facts yet.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Evaluate" })).toBeDisabled();
    await userEvent.click(screen.getByRole("button", { name: "Add rule" }));
    expect(await card("rule2")).toBeInTheDocument();
  });
});
