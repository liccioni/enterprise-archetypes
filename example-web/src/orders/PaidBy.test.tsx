import { MantineProvider } from "@mantine/core";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useState } from "react";
import { describe, expect, it } from "vitest";
import { emptyPaidBy, methodOf, PaidBy, type PaidByValue } from "./PaidBy";

const seen: { value: PaidByValue } = { value: emptyPaidBy };

function Harness() {
  const [value, setValue] = useState<PaidByValue>(emptyPaidBy);
  const change = (next: PaidByValue) => {
    seen.value = next;
    setValue(next);
  };
  return <PaidBy label="Paid by" value={value} onChange={change} />;
}

function renderPaidBy() {
  seen.value = emptyPaidBy;
  render(
    <MantineProvider env="test">
      <Harness />
    </MantineProvider>,
  );
  return within(screen.getByRole("group", { name: "Paid by" }));
}

describe("PaidBy", () => {
  it("records nothing until a method is chosen", () => {
    renderPaidBy();
    expect(methodOf(seen.value)).toBeUndefined();
  });

  it("takes cash with no details", async () => {
    const group = renderPaidBy();
    await userEvent.click(group.getByText("Cash"));
    expect(methodOf(seen.value)).toEqual({ type: "CASH" });
  });

  it("takes a card by its last four digits only", async () => {
    const group = renderPaidBy();
    await userEvent.click(group.getByText("Card"));
    expect(methodOf(seen.value)).toBeNull(); // incomplete
    await userEvent.type(group.getByLabelText("Card network"), "Visa");
    await userEvent.type(group.getByLabelText("Last four digits"), "424242");
    expect(group.getByLabelText("Last four digits")).toHaveValue("4242");
    await userEvent.type(group.getByLabelText("Name on card"), "B JONES");
    await userEvent.type(group.getByLabelText("Expiry (YYYY-MM)"), "2029-08");
    await userEvent.type(group.getByLabelText("Billing address"), "2 Mill Road");
    expect(methodOf(seen.value)).toEqual({
      type: "CARD",
      association: "Visa",
      last4: "4242",
      nameOnCard: "B JONES",
      expiry: "2029-08",
      billingAddress: "2 Mill Road",
    });
  });

  it("refuses last digits that aren't four digits", async () => {
    const group = renderPaidBy();
    await userEvent.click(group.getByText("Card"));
    await userEvent.type(group.getByLabelText("Card network"), "Visa");
    await userEvent.type(group.getByLabelText("Last four digits"), "42a");
    await userEvent.type(group.getByLabelText("Name on card"), "B JONES");
    await userEvent.type(group.getByLabelText("Expiry (YYYY-MM)"), "2029-08");
    await userEvent.type(group.getByLabelText("Billing address"), "2 Mill Road");
    expect(group.getByLabelText("Last four digits")).toHaveValue("42");
    expect(methodOf(seen.value)).toBeNull();
  });

  it("takes a cheque with its details", async () => {
    const group = renderPaidBy();
    await userEvent.click(group.getByText("Cheque"));
    const fields: [string, string][] = [
      ["Cheque number", "000123"],
      ["Account name", "B Jones"],
      ["Account number", "12345678"],
      ["Bank", "Northern Bank"],
      ["Bank address", "1 High Street"],
      ["Sort code", "40-12-34"],
      ["Payee", "Acme Ltd"],
    ];
    for (const [label, value] of fields) {
      expect(methodOf(seen.value)).toBeNull();
      await userEvent.type(group.getByLabelText(label), value);
    }
    expect(methodOf(seen.value)).toEqual({
      type: "CHEQUE",
      chequeNumber: "000123",
      accountName: "B Jones",
      accountNumber: "12345678",
      bankName: "Northern Bank",
      bankAddress: "1 High Street",
      bankIdentificationNumber: "40-12-34",
      payee: "Acme Ltd",
    });
  });

  it("goes back to not recorded", async () => {
    const group = renderPaidBy();
    await userEvent.click(group.getByText("Cash"));
    await userEvent.click(group.getByText("Not recorded"));
    expect(methodOf(seen.value)).toBeUndefined();
  });
});
