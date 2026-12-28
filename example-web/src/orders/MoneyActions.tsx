import { Button, Card, Group, SegmentedControl, Stack, Text, TextInput, Title } from "@mantine/core";
import { useState } from "react";
import { sendOrderEvent } from "../api/orders";
import type { DiscountView, NewDiscount, NewOrderEvent, OrderView } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { formatMoney, minorUnits } from "../lib/money";
import { emptyPaidBy, methodOf, PaidBy, type PaidByValue } from "./PaidBy";
import { useOrderChange } from "./useOrderChange";

type Labelled = { label: string; event: NewOrderEvent };

/** How a discount in force reads, e.g. "10% off (loyal customer)". */
export function discountText(discount: DiscountView): string {
  const off = discount.kind === "PERCENTAGE" ? `${discount.percentage}%` : formatMoney(discount.amount);
  return `${off} off${discount.reason ? ` (${discount.reason})` : ""}`;
}

/** A discount in force as the API takes it back, to withdraw it. */
function asNew(discount: DiscountView): NewDiscount {
  const reason = discount.reason ? { reason: discount.reason } : {};
  return discount.kind === "PERCENTAGE"
    ? { kind: "PERCENTAGE", percentage: discount.percentage!, ...reason }
    : { kind: "MONETARY", amount: discount.amount!.amount, currency: discount.amount!.currency, ...reason };
}

/** An amount field, how it was paid, and its button, sending an event of one type with that amount. */
function AmountAction(props: {
  label: string;
  button: string;
  paidBy: string;
  type: NewOrderEvent["type"];
  currency: string;
  onSend: (action: Labelled) => void;
  pending: boolean;
}) {
  const [amount, setAmount] = useState("");
  const [paidBy, setPaidBy] = useState<PaidByValue>(emptyPaidBy);
  const method = methodOf(paidBy);
  return (
    <Stack gap="xs">
      <Group align="end">
        <TextInput label={props.label} value={amount} onChange={(e) => setAmount(e.currentTarget.value)} w={140} />
        <Button
          variant="default"
          disabled={!amount.trim() || method === null || props.pending}
          onClick={() =>
            props.onSend({
              label: props.button,
              event: {
                type: props.type,
                amount: amount.trim(),
                currency: props.currency,
                ...(method ? { method } : {}),
              },
            })
          }
        >
          {props.button}
        </Button>
      </Group>
      <PaidBy label={props.paidBy} value={paidBy} onChange={setPaidBy} />
    </Stack>
  );
}

/**
 * The money events (§9.17, §9.20) past taking payment: discounts, invoices, and payments and refunds on whichever side
 * the order is. Only what the library allows is offered: everything while the order is open, and once it is cancelled
 * only the refund; a refund only once something was paid, and a discount only with its reason.
 */
export function MoneyActions({ order }: { order: OrderView }) {
  const [kind, setKind] = useState<"PERCENTAGE" | "MONETARY">("PERCENTAGE");
  const [value, setValue] = useState("");
  const [reason, setReason] = useState("");
  const [invoice, setInvoice] = useState("");
  const [due, setDue] = useState("");
  const change = useOrderChange(
    order.id,
    (action: Labelled) => sendOrderEvent(order.id, action.event),
    (action) => action.label,
  );
  const open = order.status === "OPEN";
  if (!open && order.status !== "CANCELLED") return null;
  const currency = order.total?.currency ?? "GBP";
  const sales = order.kind === "SALES";
  const paid = order.amountPaid !== null && minorUnits(order.amountPaid).units > 0n;
  const why = { reason: reason.trim() };
  const discount: NewDiscount =
    kind === "PERCENTAGE"
      ? { kind, percentage: value.trim(), ...why }
      : { kind, amount: value.trim(), currency, ...why };

  return (
    <Card withBorder mb="md">
      <Title order={3} mb="sm">
        Money
      </Title>
      <Stack>
        {open && (
          <>
            {order.discounts.length > 0 && (
              <Group>
                <Text>{order.discounts.map(discountText).join(", ")}</Text>
                <Button
                  variant="subtle"
                  color="red"
                  onClick={() =>
                    change.mutate({
                      label: "Discounts withdrawn",
                      event: { type: "DISCOUNT", add: false, discounts: order.discounts.map(asNew) },
                    })
                  }
                >
                  Withdraw discounts
                </Button>
              </Group>
            )}
            <Group align="end">
              <SegmentedControl
                value={kind}
                onChange={(v) => setKind(v as typeof kind)}
                data={[
                  { value: "PERCENTAGE", label: "Percent" },
                  { value: "MONETARY", label: "Amount" },
                ]}
              />
              <TextInput label="Discount" value={value} onChange={(e) => setValue(e.currentTarget.value)} w={120} />
              <TextInput
                label="Discount reason"
                required
                value={reason}
                onChange={(e) => setReason(e.currentTarget.value)}
              />
              <Button
                variant="default"
                disabled={!value.trim() || !reason.trim() || change.isPending}
                onClick={() =>
                  change.mutate({ label: "Discount given", event: { type: "DISCOUNT", discounts: [discount] } })
                }
              >
                Give discount
              </Button>
            </Group>
            <Group align="end">
              <TextInput
                label="Invoice amount"
                value={invoice}
                onChange={(e) => setInvoice(e.currentTarget.value)}
                w={140}
              />
              <TextInput label="Due" type="date" value={due} onChange={(e) => setDue(e.currentTarget.value)} />
              <Button
                variant="default"
                disabled={!invoice.trim() || change.isPending}
                onClick={() =>
                  change.mutate({
                    label: "Invoiced",
                    event: { type: "INVOICE", amount: invoice.trim(), currency, ...(due ? { due } : {}) },
                  })
                }
              >
                Invoice
              </Button>
            </Group>
            {!sales && (
              <AmountAction
                label="Payment amount"
                button="Pay"
                paidBy="Paid by"
                type="MAKE_PAYMENT"
                currency={currency}
                onSend={change.mutate}
                pending={change.isPending}
              />
            )}
          </>
        )}
        {paid && (
          <AmountAction
            label="Refund amount"
            button={sales ? "Refund" : "Accept refund"}
            paidBy="Refunded by"
            type={sales ? "MAKE_REFUND" : "ACCEPT_REFUND"}
            currency={currency}
            onSend={change.mutate}
            pending={change.isPending}
          />
        )}
      </Stack>
      <ProblemAlert error={change.error} />
    </Card>
  );
}
