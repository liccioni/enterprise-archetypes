import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { orderFixture, renderWithOrder } from "../test/orders";
import { HistoryCard } from "./HistoryCard";

const order = orderFixture({
  history: [
    { index: 0, type: "Open", summary: "Opened", identifier: null, lines: [], unassessed: [] },
    {
      index: 1,
      type: "Despatch",
      summary: "Despatched 2 items (D-1)",
      identifier: "D-1",
      lines: ["1"],
      unassessed: [],
    },
    {
      index: 2,
      type: "Receipt",
      summary: "Received 2 items (R-1)",
      identifier: "R-1",
      lines: ["1"],
      unassessed: ["1"],
    },
    {
      index: 3,
      type: "AmendOrderLine",
      summary: "Line 1 changed to 5 × widget",
      identifier: null,
      lines: ["1"],
      unassessed: [],
    },
    { index: 4, type: "Cancel", summary: "Cancelled: changed my mind", identifier: null, lines: ["1"], unassessed: [] },
    { index: 5, type: "AmendOrderLine", summary: "Line 2 removed", identifier: null, lines: ["2"], unassessed: [] },
  ],
});

const row = (summary: string) => screen.getByText(summary).closest("tr")!;

describe("HistoryCard", () => {
  it("lists the trail in order", () => {
    renderWithOrder(<HistoryCard order={order} />);
    const summaries = screen
      .getAllByRole("row")
      .slice(1)
      .map((r) => within(r).getAllByRole("cell")[1].textContent);
    expect(summaries).toEqual([
      "Opened",
      "Despatched 2 items (D-1)",
      "Received 2 items (R-1)",
      "Line 1 changed to 5 × widget",
      "Cancelled: changed my mind",
      "Line 2 removed",
    ]);
  });

  it("offers each correction only where it applies", () => {
    renderWithOrder(<HistoryCard order={order} />);
    expect(within(row("Opened")).queryAllByRole("button")).toHaveLength(0);
    expect(
      within(row("Despatched 2 items (D-1)"))
        .getAllByRole("button")
        .map((b) => b.textContent),
    ).toEqual(["Reject items"]);
    expect(
      within(row("Received 2 items (R-1)"))
        .getAllByRole("button")
        .map((b) => b.textContent),
    ).toEqual(["Reject items", "Mark assessed"]);
    expect(within(row("Line 1 changed to 5 × widget")).getByRole("button")).toHaveTextContent("Return items");
    expect(within(row("Cancelled: changed my mind")).getByRole("button")).toHaveTextContent("Return items");
  });

  it("rejects items on a despatch", async () => {
    const { posted } = renderWithOrder(<HistoryCard order={order} />);
    await userEvent.click(within(row("Despatched 2 items (D-1)")).getByRole("button", { name: "Reject items" }));
    await userEvent.clear(screen.getByLabelText("How many"));
    await userEvent.type(screen.getByLabelText("How many"), "2");
    await userEvent.type(screen.getByLabelText("Reason"), "dented");
    await userEvent.click(screen.getByRole("button", { name: "Record" }));
    await waitFor(() =>
      expect(posted).toEqual([{ path: "rejections", body: { event: "D-1", line: "1", count: 2, reason: "dented" } }]),
    );
  });

  it("marks a delivery line assessed", async () => {
    const { posted } = renderWithOrder(<HistoryCard order={order} />);
    await userEvent.click(within(row("Received 2 items (R-1)")).getByRole("button", { name: "Mark assessed" }));
    await userEvent.click(screen.getByRole("button", { name: "Record" }));
    await waitFor(() => expect(posted).toEqual([{ path: "assessments", body: { event: "R-1", line: "1" } }]));
  });

  it("returns items after a cancellation, one entry per item", async () => {
    const { posted } = renderWithOrder(<HistoryCard order={order} />);
    await userEvent.click(within(row("Cancelled: changed my mind")).getByRole("button", { name: "Return items" }));
    await userEvent.clear(screen.getByLabelText("How many"));
    await userEvent.type(screen.getByLabelText("How many"), "2");
    await userEvent.click(screen.getByRole("button", { name: "Record" }));
    await waitFor(() =>
      expect(posted).toEqual([{ path: "returns", body: { event: 4, items: [{ line: "1" }, { line: "1" }] } }]),
    );
  });

  it("names the event's own lines, even one removed since", async () => {
    const { posted } = renderWithOrder(<HistoryCard order={order} />);
    await userEvent.click(within(row("Line 2 removed")).getByRole("button", { name: "Return items" }));
    await userEvent.click(screen.getByRole("button", { name: "Record" }));
    await waitFor(() => expect(posted).toEqual([{ path: "returns", body: { event: 5, items: [{ line: "2" }] } }]));
  });

  it("closes the form once recorded, so it can't be sent twice", async () => {
    renderWithOrder(<HistoryCard order={order} />);
    await userEvent.click(within(row("Despatched 2 items (D-1)")).getByRole("button", { name: "Reject items" }));
    await userEvent.click(screen.getByRole("button", { name: "Record" }));
    await waitFor(() => expect(screen.queryByRole("button", { name: "Record" })).not.toBeInTheDocument());
  });

  it("stops offering Mark assessed once every line of the delivery is assessed", () => {
    renderWithOrder(
      <HistoryCard
        order={orderFixture({
          history: [
            {
              index: 0,
              type: "Receipt",
              summary: "Received 2 items (R-1), assessed",
              identifier: "R-1",
              lines: ["1"],
              unassessed: [],
            },
          ],
        })}
      />,
    );
    expect(
      within(row("Received 2 items (R-1), assessed")).queryByRole("button", { name: "Mark assessed" }),
    ).not.toBeInTheDocument();
  });
});
