import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { gbp, orderFixture, renderWithOrder } from "../test/orders";
import { MoneyActions } from "./MoneyActions";

describe("MoneyActions", () => {
  it("gives a percentage discount", async () => {
    const { posted } = renderWithOrder(<MoneyActions order={orderFixture()} />);
    await userEvent.type(screen.getByLabelText("Discount"), "10");
    await userEvent.type(screen.getByLabelText(/Discount reason/), "loyal customer");
    await userEvent.click(screen.getByRole("button", { name: "Give discount" }));
    await waitFor(() =>
      expect(posted).toEqual([
        {
          path: "events",
          body: { type: "DISCOUNT", discounts: [{ kind: "PERCENTAGE", percentage: "10", reason: "loyal customer" }] },
        },
      ]),
    );
  });

  it("gives an amount off", async () => {
    const { posted } = renderWithOrder(<MoneyActions order={orderFixture()} />);
    await userEvent.click(screen.getByRole("radio", { name: "Amount" }));
    await userEvent.type(screen.getByLabelText("Discount"), "5");
    await userEvent.type(screen.getByLabelText(/Discount reason/), "damaged box");
    await userEvent.click(screen.getByRole("button", { name: "Give discount" }));
    await waitFor(() =>
      expect(posted[0].body).toEqual({
        type: "DISCOUNT",
        discounts: [{ kind: "MONETARY", amount: "5", currency: "GBP", reason: "damaged box" }],
      }),
    );
  });

  it("withdraws the discounts in force", async () => {
    const order = orderFixture({
      discounts: [{ kind: "PERCENTAGE", percentage: "10", amount: null, reason: "loyal customer" }],
    });
    const { posted } = renderWithOrder(<MoneyActions order={order} />);
    expect(screen.getByText("10% off (loyal customer)")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Withdraw discounts" }));
    await waitFor(() =>
      expect(posted[0].body).toEqual({
        type: "DISCOUNT",
        add: false,
        discounts: [{ kind: "PERCENTAGE", percentage: "10", reason: "loyal customer" }],
      }),
    );
  });

  it("invoices an amount, due on a date", async () => {
    const { posted } = renderWithOrder(<MoneyActions order={orderFixture()} />);
    await userEvent.type(screen.getByLabelText("Invoice amount"), "12");
    await userEvent.type(screen.getByLabelText("Due"), "2027-01-31");
    await userEvent.click(screen.getByRole("button", { name: "Invoice" }));
    await waitFor(() =>
      expect(posted[0].body).toEqual({ type: "INVOICE", amount: "12", currency: "GBP", due: "2027-01-31" }),
    );
  });

  it("refunds on a sales order", async () => {
    const { posted } = renderWithOrder(<MoneyActions order={orderFixture({ amountPaid: gbp("10") })} />);
    expect(screen.queryByRole("button", { name: "Pay" })).not.toBeInTheDocument();
    await userEvent.type(screen.getByLabelText("Refund amount"), "4");
    await userEvent.click(screen.getByRole("button", { name: "Refund" }));
    await waitFor(() => expect(posted[0].body).toEqual({ type: "MAKE_REFUND", amount: "4", currency: "GBP" }));
  });

  it("pays and accepts refunds on a purchase order", async () => {
    const { posted } = renderWithOrder(
      <MoneyActions order={orderFixture({ kind: "PURCHASE", amountPaid: gbp("30") })} />,
    );
    expect(screen.queryByRole("button", { name: "Refund" })).not.toBeInTheDocument();
    await userEvent.type(screen.getByLabelText("Payment amount"), "30");
    await userEvent.click(screen.getByRole("button", { name: "Pay" }));
    await userEvent.type(screen.getByLabelText("Refund amount"), "5");
    await userEvent.click(screen.getByRole("button", { name: "Accept refund" }));
    await waitFor(() =>
      expect(posted.map((p) => p.body)).toEqual([
        { type: "MAKE_PAYMENT", amount: "30", currency: "GBP" },
        { type: "ACCEPT_REFUND", amount: "5", currency: "GBP" },
      ]),
    );
  });

  it("offers only refunds once the order is cancelled", () => {
    renderWithOrder(<MoneyActions order={orderFixture({ status: "CANCELLED", amountPaid: gbp("10") })} />);
    expect(screen.getByRole("button", { name: "Refund" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Give discount" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Invoice" })).not.toBeInTheDocument();
  });

  it("shows nothing for an order that takes no money events", () => {
    renderWithOrder(<MoneyActions order={orderFixture({ status: "CLOSED" })} />);
    expect(screen.queryByRole("button")).not.toBeInTheDocument();
  });

  it("needs a reason for a discount", async () => {
    renderWithOrder(<MoneyActions order={orderFixture()} />);
    await userEvent.type(screen.getByLabelText("Discount"), "10");
    expect(screen.getByRole("button", { name: "Give discount" })).toBeDisabled();
  });

  it("offers a refund only once something is paid", () => {
    renderWithOrder(<MoneyActions order={orderFixture()} />);
    expect(screen.queryByRole("button", { name: "Refund" })).not.toBeInTheDocument();
  });

  it("records a card on a payment and a cheque on a refund", async () => {
    const { posted } = renderWithOrder(
      <MoneyActions order={orderFixture({ kind: "PURCHASE", amountPaid: gbp("30") })} />,
    );
    await userEvent.type(screen.getByLabelText("Payment amount"), "30");
    const paidBy = within(screen.getByRole("group", { name: "Paid by" }));
    await userEvent.click(paidBy.getByText("Card"));
    expect(screen.getByRole("button", { name: "Pay" })).toBeDisabled();
    await userEvent.type(paidBy.getByLabelText("Card network"), "Visa");
    await userEvent.type(paidBy.getByLabelText("Last four digits"), "4242");
    await userEvent.type(paidBy.getByLabelText("Name on card"), "ACME LTD");
    await userEvent.type(paidBy.getByLabelText("Expiry (YYYY-MM)"), "2029-08");
    await userEvent.type(paidBy.getByLabelText("Billing address"), "1 High Street");
    await userEvent.click(screen.getByRole("button", { name: "Pay" }));
    await userEvent.type(screen.getByLabelText("Refund amount"), "5");
    await userEvent.click(within(screen.getByRole("group", { name: "Refunded by" })).getByText("Cash"));
    await userEvent.click(screen.getByRole("button", { name: "Accept refund" }));
    await waitFor(() =>
      expect(posted.map((p) => p.body)).toEqual([
        {
          type: "MAKE_PAYMENT",
          amount: "30",
          currency: "GBP",
          method: {
            type: "CARD",
            association: "Visa",
            last4: "4242",
            nameOnCard: "ACME LTD",
            expiry: "2029-08",
            billingAddress: "1 High Street",
          },
        },
        { type: "ACCEPT_REFUND", amount: "5", currency: "GBP", method: { type: "CASH" } },
      ]),
    );
  });
});
