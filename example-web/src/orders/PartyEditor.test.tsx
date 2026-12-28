import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { orderFixture, renderWithOrder } from "../test/orders";
import { PartyEditor } from "./PartyEditor";

async function choose(label: string, option: string) {
  const input = screen.getByRole("combobox", { name: label });
  await userEvent.click(input);
  // Each select keeps its own listbox in the page, so look in the one this input controls.
  const listbox = await waitFor(() => {
    const id = input.getAttribute("aria-controls");
    const found = id ? document.getElementById(id) : null;
    if (!found) throw new Error("listbox not open");
    return found;
  });
  await userEvent.click(await within(listbox).findByText(option));
}

describe("PartyEditor", () => {
  it("sets the party of a role", async () => {
    const { posted } = renderWithOrder(<PartyEditor order={orderFixture()} />);
    await choose("Role", "sales agent");
    await choose("Party", "Carol Smith");
    await userEvent.type(screen.getByLabelText("Why"), "new agent");
    await userEvent.click(screen.getByRole("button", { name: "Set party" }));
    await waitFor(() =>
      expect(posted[0].body).toEqual({ type: "AMEND_PARTY", role: "SALES_AGENT", party: "p2", reason: "new agent" }),
    );
  });

  it("sets a line's receiver and removes a role's party", async () => {
    const { posted } = renderWithOrder(<PartyEditor order={orderFixture()} />);
    await choose("Role", "order line receiver");
    await choose("Party", "Carol Smith");
    await choose("Line", "1 · widget");
    await userEvent.click(screen.getByRole("button", { name: "Set party" }));
    await userEvent.click(screen.getByRole("button", { name: "Remove party" }));
    await waitFor(() =>
      expect(posted.map((p) => p.body)).toEqual([
        { type: "AMEND_PARTY", role: "ORDER_LINE_RECEIVER", party: "p2", line: "1" },
        { type: "AMEND_PARTY", role: "ORDER_LINE_RECEIVER", line: "1" },
      ]),
    );
  });

  it("is hidden unless the order is open", () => {
    renderWithOrder(<PartyEditor order={orderFixture({ status: "CLOSED" })} />);
    expect(screen.queryByRole("button")).not.toBeInTheDocument();
  });

  it("offers Remove only for an optional role the order has", async () => {
    renderWithOrder(
      <PartyEditor
        order={orderFixture({ parties: { ...orderFixture().parties, SALES_AGENT: { id: "p2", name: "Carol" } } })}
      />,
    );
    const remove = screen.getByRole("button", { name: "Remove party" });
    await choose("Role", "purchaser");
    expect(remove).toBeDisabled(); // mandatory (§9.12)
    await choose("Role", "order receiver");
    expect(remove).toBeDisabled(); // the lines would have no receiver
    await choose("Role", "sales agent");
    expect(remove).toBeEnabled();
  });

  it("can't remove a role the order doesn't have", async () => {
    renderWithOrder(<PartyEditor order={orderFixture()} />);
    await choose("Role", "sales agent");
    expect(screen.getByRole("button", { name: "Remove party" })).toBeDisabled();
  });
});
