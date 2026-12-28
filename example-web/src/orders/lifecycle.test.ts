import { describe, expect, it } from "vitest";
import type { OrderView } from "../api/types";
import { orderFixture } from "../test/orders";
import { actionsFor } from "./lifecycle";

const gbp = (amount: string) => ({ amount, currency: "GBP" });

function order(over: Partial<OrderView> = {}): OrderView {
  return {
    ...orderFixture(),
    id: "o1",
    kind: "SALES",
    status: "OPEN",
    dateCreated: "2026-01-02T03:04:05Z",
    salesChannel: null,
    parties: {},
    lines: [
      {
        id: "L1",
        productType: "widget",
        description: null,
        numberOrdered: 10,
        numberOutstanding: 10,
        unitPrice: gbp("2"),
        taxes: [],
      },
      {
        id: "L2",
        productType: "gadget",
        description: null,
        numberOrdered: 5,
        numberOutstanding: 2,
        unitPrice: gbp("3"),
        taxes: [],
      },
      {
        id: "L3",
        productType: "done",
        description: null,
        numberOrdered: 1,
        numberOutstanding: 0,
        unitPrice: gbp("1"),
        taxes: [],
      },
    ],
    total: gbp("31.725"),
    discountedTotal: gbp("31.725"),
    amountPaid: gbp("0"),
    balance: gbp("31.725"),
    stock: [],
    ...over,
  };
}

const labels = (o: OrderView) => actionsFor(o).map((a) => a.label);

describe("actionsFor", () => {
  it("offers only opening to an order still opening", () => {
    const actions = actionsFor(order({ status: "INITIALIZING" }));
    expect(actions).toEqual([{ label: "Open the order", event: { type: "OPEN" }, primary: true }]);
  });

  it("offers despatch, payment and cancel to an open order with work left", () => {
    expect(labels(order())).toEqual(["Despatch 12 outstanding", "Take payment of £31.73", "Cancel the order"]);
    const [despatch, payment, cancel] = actionsFor(order());
    expect(despatch?.event).toMatchObject({
      type: "DESPATCH",
      lines: [
        { line: "L1", quantity: 10 },
        { line: "L2", quantity: 2 },
      ],
    });
    expect(despatch?.event.despatchIdentifier).toMatch(/^D-\d+$/);
    expect(payment?.event).toEqual({ type: "ACCEPT_PAYMENT", amount: "31.73", currency: "GBP" });
    expect(cancel?.event).toEqual({ type: "CANCEL", reason: "cancelled from the back office" });
  });

  it("has no despatch when nothing is outstanding", () => {
    const lines = order().lines.map((l) => ({ ...l, numberOutstanding: 0 }));
    expect(labels(order({ lines }))).not.toContain("Despatch 0 outstanding");
    expect(labels(order({ lines })).some((l) => l.startsWith("Despatch"))).toBe(false);
  });

  it("has no payment when nothing is due, or it cannot be worked out", () => {
    expect(labels(order({ amountPaid: gbp("31.725") })).some((l) => l.startsWith("Take payment"))).toBe(false);
    expect(labels(order({ amountPaid: null })).some((l) => l.startsWith("Take payment"))).toBe(false);
  });

  it("offers close only once everything is despatched and paid", () => {
    expect(labels(order())).not.toContain("Close the order");
    const lines = order().lines.map((l) => ({ ...l, numberOutstanding: 0 }));
    const done = order({ lines, amountPaid: gbp("31.725") });
    expect(labels(done)).toEqual(["Close the order", "Cancel the order"]);
    expect(actionsFor(done)[0]?.event).toEqual({ type: "CLOSE" });
  });

  it("offers nothing to an order that has ended", () => {
    expect(actionsFor(order({ status: "CLOSED" }))).toEqual([]);
    expect(actionsFor(order({ status: "CANCELLED" }))).toEqual([]);
  });

  it("disables despatch while every outstanding product waits for stock", () => {
    const waiting = order({
      stock: [
        { product: "widget", state: "WAITING", serials: [], waitingPosition: 2, slots: [] },
        { product: "gadget", state: "WAITING", serials: [], waitingPosition: 1, slots: [] },
      ],
    });
    const despatch = actionsFor(waiting).find((a) => a.event.type === "DESPATCH");
    expect(despatch?.disabledReason).toBe("Waiting for stock");
  });

  it("despatches the lines that aren't waiting while another product waits for stock", () => {
    const waiting = order({
      stock: [{ product: "widget", state: "WAITING", serials: [], waitingPosition: 2, slots: [] }],
    });
    const despatch = actionsFor(waiting).find((a) => a.event.type === "DESPATCH");
    expect(despatch?.label).toBe("Despatch 2 outstanding");
    expect(despatch?.disabledReason).toBeUndefined();
    expect(despatch?.event).toMatchObject({ lines: [{ line: "L2", quantity: 2 }] });
  });

  it("offers Receive, not Despatch, on an open purchase order", () => {
    const actions = actionsFor(order({ kind: "PURCHASE" }));
    expect(actions.map((a) => a.label)).toContain("Receive");
    expect(actions.find((a) => a.label === "Receive")?.event).toEqual({ type: "RECEIPT" });
    expect(actions.some((a) => a.event.type === "DESPATCH")).toBe(false);
  });

  it("pays, rather than takes payment, on a purchase order", () => {
    const payment = actionsFor(order({ kind: "PURCHASE" })).find((a) => a.label.startsWith("Pay "));
    expect(payment?.event.type).toBe("MAKE_PAYMENT");
  });

  it("asks for the discounted balance", () => {
    const actions = actionsFor(order({ discountedTotal: gbp("20"), amountPaid: gbp("5") }));
    expect(actions.find((a) => a.label.startsWith("Take payment"))?.label).toBe("Take payment of £15.00");
  });
});
