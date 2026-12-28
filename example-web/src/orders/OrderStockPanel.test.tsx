import { MantineProvider } from "@mantine/core";
import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import type { OrderStockView } from "../api/types";
import { slotTime } from "../lib/format";
import { OrderStockPanel } from "./OrderStockPanel";

function renderPanel(stock: OrderStockView[]) {
  return render(
    <MantineProvider>
      <OrderStockPanel stock={stock} />
    </MantineProvider>,
  );
}

describe("OrderStockPanel", () => {
  it("shows the reserved serial numbers", () => {
    renderPanel([
      {
        product: "WIDGET-1",
        state: "RESERVED",
        serials: ["WIDGET-1-0001", "WIDGET-1-0002"],
        waitingPosition: null,
        slots: [],
      },
    ]);
    expect(screen.getByText("Reserved: WIDGET-1-0001, WIDGET-1-0002")).toBeInTheDocument();
  });

  it("shows the position on the waiting list", () => {
    renderPanel([{ product: "WIDGET-1", state: "WAITING", serials: [], waitingPosition: 2, slots: [] }]);
    expect(screen.getByText("On the waiting list (2nd)")).toBeInTheDocument();
  });

  it("says delivered and released", () => {
    renderPanel([
      { product: "WIDGET-1", state: "FULFILLED", serials: [], waitingPosition: null, slots: [] },
      { product: "GADGET-1", state: "CANCELLED", serials: [], waitingPosition: null, slots: [] },
    ]);
    expect(screen.getByText("Delivered")).toBeInTheDocument();
    expect(screen.getByText("Released")).toBeInTheDocument();
  });

  it("shows the booked slots of a service, and a slot's status once it isn't scheduled", () => {
    const first = { serial: "I-0001", scheduledStart: "2027-01-05T10:00:00Z", scheduledEnd: "2027-01-05T12:00:00Z" };
    const second = { serial: "I-0002", scheduledStart: "2027-01-06T14:00:00Z", scheduledEnd: "2027-01-06T16:00:00Z" };
    renderPanel([
      {
        product: "INSTALL-1",
        state: "RESERVED",
        serials: ["I-0001", "I-0002"],
        waitingPosition: null,
        slots: [
          { ...first, status: "SCHEDULED" },
          { ...second, status: "CANCELLED" },
        ],
      },
    ]);
    expect(
      screen.getByText(
        `Booked: ${slotTime(first.scheduledStart, first.scheduledEnd)}, ${slotTime(second.scheduledStart, second.scheduledEnd)} (cancelled)`,
      ),
    ).toBeInTheDocument();
  });

  it("renders nothing when no product is stock-tracked", () => {
    const { container } = renderPanel([]);
    expect(container.querySelector("[data-order-stock]")).toBeNull();
  });
});
