import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { orderFixture, renderWithOrder } from "../test/orders";
import { LineEditor } from "./LineEditor";

describe("LineEditor", () => {
  it("changes a line's quantity, keeping its product and taxes", async () => {
    const { posted } = renderWithOrder(<LineEditor order={orderFixture()} />);
    const row = screen.getByText("1 · widget").closest("tr")!;
    const quantity = within(row).getByLabelText("Quantity of line 1");
    await userEvent.clear(quantity);
    await userEvent.type(quantity, "5");
    await userEvent.click(within(row).getByRole("button", { name: "Change" }));
    await waitFor(() =>
      expect(posted[0].body).toEqual({
        type: "AMEND_LINE",
        target: "1",
        newLine: { productType: "widget", quantity: 5, taxes: [{ type: "VAT", rate: "17.5" }] },
      }),
    );
  });

  it("removes a line", async () => {
    const two = orderFixture();
    two.lines = [...two.lines, { ...two.lines[0], id: "2", productType: "gadget" }];
    const { posted } = renderWithOrder(<LineEditor order={two} />);
    const row = screen.getByText("1 · widget").closest("tr")!;
    await userEvent.click(within(row).getByRole("button", { name: "Remove" }));
    await waitFor(() => expect(posted[0].body).toEqual({ type: "AMEND_LINE", target: "1" }));
  });

  it("can't remove the only line (§9.12)", () => {
    renderWithOrder(<LineEditor order={orderFixture()} />);
    expect(screen.getByRole("button", { name: "Remove" })).toBeDisabled();
  });

  it("adds a line", async () => {
    const { posted } = renderWithOrder(<LineEditor order={orderFixture()} />);
    await userEvent.type(screen.getByLabelText("Product"), "gadget");
    await userEvent.clear(screen.getByLabelText("Quantity"));
    await userEvent.type(screen.getByLabelText("Quantity"), "2");
    await userEvent.clear(screen.getByLabelText("VAT %"));
    await userEvent.type(screen.getByLabelText("VAT %"), "20");
    await userEvent.click(screen.getByRole("button", { name: "Add line" }));
    await waitFor(() =>
      expect(posted[0].body).toEqual({
        type: "AMEND_LINE",
        newLine: { productType: "gadget", quantity: 2, taxes: [{ type: "VAT", rate: "20" }] },
      }),
    );
  });

  it("is hidden unless the order is open", () => {
    renderWithOrder(<LineEditor order={orderFixture({ status: "INITIALIZING" })} />);
    expect(screen.queryByRole("button")).not.toBeInTheDocument();
  });
});
