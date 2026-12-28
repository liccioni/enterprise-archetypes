import { MantineProvider } from "@mantine/core";
import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import type { OrderStockView } from "../api/types";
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
      { product: "WIDGET-1", state: "RESERVED", serials: ["WIDGET-1-0001", "WIDGET-1-0002"], waitingPosition: null },
    ]);
    expect(screen.getByText("Reserved: WIDGET-1-0001, WIDGET-1-0002")).toBeInTheDocument();
  });

  it("shows the position on the waiting list", () => {
    renderPanel([{ product: "WIDGET-1", state: "WAITING", serials: [], waitingPosition: 2 }]);
    expect(screen.getByText("On the waiting list (2nd)")).toBeInTheDocument();
  });

  it("says delivered and released", () => {
    renderPanel([
      { product: "WIDGET-1", state: "FULFILLED", serials: [], waitingPosition: null },
      { product: "GADGET-1", state: "CANCELLED", serials: [], waitingPosition: null },
    ]);
    expect(screen.getByText("Delivered")).toBeInTheDocument();
    expect(screen.getByText("Released")).toBeInTheDocument();
  });

  it("renders nothing when no product is stock-tracked", () => {
    const { container } = renderPanel([]);
    expect(container.querySelector("[data-order-stock]")).toBeNull();
  });
});
