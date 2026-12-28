import type { NewOrderEvent, OrderView } from "../api/types";
import { balanceDue, decimal, formatMinor } from "../lib/money";

export type OrderAction = {
  label: string;
  event: NewOrderEvent;
  primary?: boolean;
  /** Why the action can't be taken yet; shown under a disabled button. */
  disabledReason?: string;
};

/**
 * The events an order can be sent now (the legacy page's rules). An action that could not apply is left out rather than
 * disabled, except Despatch while stock is awaited (Phase 16). A purchase order is received rather than despatched,
 * all outstanding lines at once. The library leaves judging an order complete to whoever closes it, so Close is
 * offered only once nothing is outstanding and nothing is due.
 */
export function actionsFor(order: OrderView): OrderAction[] {
  if (order.status === "INITIALIZING") return [{ label: "Open the order", event: { type: "OPEN" }, primary: true }];
  if (order.status !== "OPEN") return [];

  const outstanding = order.lines.filter((line) => line.numberOutstanding > 0);
  const due = balanceDue(order);
  const actions: OrderAction[] = [];
  if (outstanding.length > 0 && order.kind === "PURCHASE") {
    actions.push({ label: "Receive", event: { type: "RECEIPT" }, primary: true });
  } else if (outstanding.length > 0) {
    const waiting = order.stock.some((s) => s.state === "WAITING");
    const count = outstanding.reduce((n, line) => n + line.numberOutstanding, 0);
    actions.push({
      label: `Despatch ${count} outstanding`,
      event: {
        type: "DESPATCH",
        despatchIdentifier: `D-${Date.now()}`,
        lines: outstanding.map((line) => ({ line: line.id, quantity: line.numberOutstanding })),
      },
      disabledReason: waiting ? "Waiting for stock" : undefined,
    });
  }
  if (due !== null && due.units > 0n) {
    actions.push({
      label: `Take payment of ${formatMinor(due)}`,
      event: { type: "ACCEPT_PAYMENT", amount: decimal(due), currency: due.currency },
    });
  }
  if (outstanding.length === 0 && due !== null && due.units <= 0n) {
    actions.push({ label: "Close the order", event: { type: "CLOSE" }, primary: true });
  }
  actions.push({ label: "Cancel the order", event: { type: "CANCEL", reason: "cancelled from the back office" } });
  return actions;
}
