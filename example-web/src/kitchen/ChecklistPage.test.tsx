import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter, Route, Routes } from "react-router";
import { describe, expect, it } from "vitest";
import { server } from "../test/server";
import type { ChecklistView, RunView, SiteView } from "./api";
import { ChecklistPage } from "./ChecklistPage";

const v = (name: string) => ({ type: "variable", name });
const p = (name: string) => ({ type: "proposition", name });
const n = (value: string) => ({ type: "number", value });
const op = (operator: string) => ({ type: "operator", operator });
const ruleSet = (name: string, terms: unknown[]) => ({ name, rules: [{ name, terms }], ruleOverrides: [] });

const checklist: ChecklistView = {
  id: "c-open",
  site: "s1",
  name: "Opening checks",
  windowStart: "07:00:00",
  windowEnd: "09:00:00",
  roleType: "Opening chef",
  createdOn: "2026-12-29",
  checks: [
    {
      id: "k1",
      position: 1,
      label: "Fridge at or below 5C",
      responsibility: "Check fridge",
      rule: ruleSet("fridge cold", [v("fridgeTemp"), n("5"), op("LESS_THAN_OR_EQUAL_TO")]),
    },
    {
      id: "k2",
      position: 2,
      label: "Freezer at or below -18C",
      responsibility: "Check freezer",
      rule: ruleSet("freezer cold", [v("freezerTemp"), n("-18"), op("LESS_THAN_OR_EQUAL_TO")]),
    },
    {
      id: "k3",
      position: 3,
      label: "Hand-wash stocked, freezer not warm",
      responsibility: "Check hygiene",
      rule: ruleSet("hygiene", [p("handWashStocked"), v("freezerTemp"), n("0"), op("LESS_THAN"), op("AND")]),
    },
  ],
};

const site: SiteView = {
  id: "s1",
  party: "p-cafe",
  name: "Harbour Café",
  business: "p-biz",
  businessName: "Harbour Kitchens Ltd",
  timeZone: "Europe/London",
  staff: [
    { party: "p-jo", name: "Jo Reed", roles: ["Kitchen staff", "Opening chef"] },
    { party: "p-morgan", name: "Morgan Lee", roles: ["Kitchen manager"] },
  ],
  checklists: [checklist],
};

const run = (over: Partial<RunView> = {}): RunView => ({
  id: "r1",
  checklist: "c-open",
  businessDate: "2027-01-04",
  recordedBy: "p-jo",
  recordedByName: "Jo Reed",
  recordedAt: "2027-01-04T07:20:00Z",
  late: false,
  readings: { fridgeTemp: 3, freezerTemp: -20, handWashStocked: true },
  signedOffBy: null,
  signedOffByName: null,
  signedOffAt: null,
  checks: [
    {
      check: "k1",
      position: 1,
      label: "Fridge at or below 5C",
      responsibility: "Check fridge",
      passed: true,
      explanation: {
        result: true,
        rules: [
          {
            name: "fridge cold",
            value: true,
            override: null,
            steps: [
              { position: 1, value: "3" },
              { position: 2, value: "5" },
              { position: 3, value: true },
            ],
          },
        ],
      },
    },
  ],
  ...over,
});

function given({ runs = [] as RunView[] } = {}) {
  const posted: { path: string; body: unknown }[] = [];
  server.use(
    http.get("/api/kitchen/checklists/:id", () => HttpResponse.json(checklist)),
    http.get("/api/kitchen/sites/:id", () => HttpResponse.json(site)),
    http.get("/api/kitchen/checklists/:id/runs", () => HttpResponse.json(runs)),
  );
  render(
    <MantineProvider>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter initialEntries={["/kitchen/checklists/c-open"]}>
          <Routes>
            <Route path="kitchen/checklists/:id" element={<ChecklistPage />} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
  return posted;
}

async function fillTheForm() {
  const form = await screen.findByRole("form", { name: "Record today's run" });
  await userEvent.selectOptions(within(form).getByLabelText("Recorded by"), "p-jo");
  await userEvent.type(within(form).getByRole("spinbutton", { name: "fridgeTemp" }), "3");
  await userEvent.type(within(form).getByRole("spinbutton", { name: "freezerTemp" }), "-12");
  await userEvent.click(within(form).getByRole("checkbox", { name: "handWashStocked" }));
  return form;
}

describe("ChecklistPage", () => {
  it("shows each check with its rule", async () => {
    given();
    const checks = await screen.findByRole("region", { name: "Checks" });
    const freezer = within(checks).getByRole("row", { name: /Freezer at or below -18C/ });
    expect(freezer).toHaveTextContent("freezerTemp <= -18");
    expect(within(checks).getByRole("row", { name: /Hand-wash/ })).toHaveTextContent(
      "handWashStocked AND freezerTemp < 0",
    );
  });

  it("buildsAnInputPerReading", async () => {
    given();
    const form = await screen.findByRole("form", { name: "Record today's run" });
    const picker = within(form).getByLabelText("Recorded by");
    expect(within(picker).getByRole("option", { name: "Jo Reed" })).toHaveValue("p-jo");
    expect(within(picker).getByRole("option", { name: "Morgan Lee" })).toHaveValue("p-morgan");
    // freezerTemp is in two rules but gets one input; the proposition gets a checkbox.
    expect(
      within(form)
        .getAllByRole("spinbutton")
        .map((input) => input.getAttribute("name")),
    ).toEqual(["fridgeTemp", "freezerTemp"]);
    expect(
      within(form)
        .getAllByRole("checkbox")
        .map((input) => input.getAttribute("name")),
    ).toEqual(["handWashStocked"]);
  });

  it("showsWhichChecksFailedAfterSaving", async () => {
    const posted = given();
    const saved = run({
      id: "r-today",
      businessDate: "2027-01-05",
      late: true,
      readings: { fridgeTemp: 3, freezerTemp: -12, handWashStocked: true },
      checks: [
        run().checks[0]!,
        {
          check: "k2",
          position: 2,
          label: "Freezer at or below -18C",
          responsibility: "Check freezer",
          passed: false,
          explanation: {
            result: false,
            rules: [
              {
                name: "freezer cold",
                value: false,
                override: null,
                steps: [
                  { position: 1, value: "-12" },
                  { position: 2, value: "-18" },
                  { position: 3, value: false },
                ],
              },
            ],
          },
        },
      ],
    });
    server.use(
      http.post("/api/kitchen/checklists/:id/runs", async ({ request }) => {
        posted.push({ path: new URL(request.url).pathname, body: await request.json() });
        return HttpResponse.json(saved, { status: 201 });
      }),
    );
    const form = await fillTheForm();
    await userEvent.click(within(form).getByRole("button", { name: "Save run" }));

    const result = await screen.findByRole("region", { name: "Run of 5 Jan 2027" });
    expect(posted).toEqual([
      {
        path: "/api/kitchen/checklists/c-open/runs",
        body: { recordedBy: "p-jo", readings: { fridgeTemp: 3, freezerTemp: -12, handWashStocked: true } },
      },
    ]);
    expect(within(result).getByText("late")).toBeInTheDocument();
    const freezer = within(result).getByRole("listitem", { name: "Freezer at or below -18C" });
    expect(freezer).toHaveTextContent("failed");
    expect(freezer).toHaveTextContent("freezerTemp = -12");
    expect(freezer).toHaveTextContent("freezerTemp <= -18 = false");
    expect(within(result).getByRole("listitem", { name: "Fridge at or below 5C" })).toHaveTextContent("passed");
  });

  it("showsAConflictWhenTodaysRunExists", async () => {
    given();
    server.use(
      http.post("/api/kitchen/checklists/:id/runs", () =>
        HttpResponse.json({ detail: "checklist c-open already has a run on 2027-01-05" }, { status: 409 }),
      ),
    );
    const form = await fillTheForm();
    await userEvent.click(within(form).getByRole("button", { name: "Save run" }));
    expect(await within(form).findByRole("alert")).toHaveTextContent(
      "checklist c-open already has a run on 2027-01-05",
    );
  });

  it("lists past runs and signs one off", async () => {
    given({ runs: [run()] });
    let signer: unknown;
    server.use(
      http.post("/api/kitchen/runs/:id/sign-off", async ({ request }) => {
        signer = await request.json();
        return HttpResponse.json(
          run({ signedOffBy: "p-morgan", signedOffByName: "Morgan Lee", signedOffAt: "2027-01-04T10:00:00Z" }),
        );
      }),
    );
    const past = await screen.findByRole("region", { name: "Past runs" });
    const row = await within(past).findByRole("row", { name: /4 Jan 2027/ });
    expect(row).toHaveTextContent("all passed");
    await userEvent.click(within(row).getByRole("button", { name: "Show" }));
    const result = await screen.findByRole("region", { name: "Run of 4 Jan 2027" });
    await userEvent.selectOptions(within(result).getByLabelText("Signer"), "p-morgan");
    await userEvent.click(within(result).getByRole("button", { name: "Sign off" }));
    expect(await within(result).findByText(/Signed off by Morgan Lee/)).toBeInTheDocument();
    expect(signer).toEqual({ party: "p-morgan" });
  });

  it("showsTheRequirementWhenSignOffIsRefused", async () => {
    given({ runs: [run()] });
    server.use(
      http.post("/api/kitchen/runs/:id/sign-off", () =>
        HttpResponse.json(
          {
            detail: "p-jo doesn't meet the requirements to Sign off the log: food safety trained (foodSafetyLevel)",
            explanation: { result: false, rules: [] },
          },
          { status: 400 },
        ),
      ),
    );
    const past = await screen.findByRole("region", { name: "Past runs" });
    await userEvent.click(within(await within(past).findByRole("row", { name: /4 Jan 2027/ })).getByRole("button"));
    const result = await screen.findByRole("region", { name: "Run of 4 Jan 2027" });
    await userEvent.selectOptions(within(result).getByLabelText("Signer"), "p-jo");
    await userEvent.click(within(result).getByRole("button", { name: "Sign off" }));
    expect(await within(result).findByRole("alert")).toHaveTextContent(
      "doesn't meet the requirements to Sign off the log: food safety trained (foodSafetyLevel)",
    );
  });
});
