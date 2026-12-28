import { SegmentedControl, SimpleGrid, Stack, TextInput } from "@mantine/core";
import type { NewPaymentMethod } from "../api/types";

/** What the payment form holds: which method, and the text of each of its fields. */
export interface PaidByValue {
  type: "NONE" | "CASH" | "CHEQUE" | "CARD";
  fields: Record<string, string>;
}

export const emptyPaidBy: PaidByValue = { type: "NONE", fields: {} };

const CHEQUE: [string, string][] = [
  ["chequeNumber", "Cheque number"],
  ["accountName", "Account name"],
  ["accountNumber", "Account number"],
  ["bankName", "Bank"],
  ["bankAddress", "Bank address"],
  ["bankIdentificationNumber", "Sort code"],
  ["payee", "Payee"],
];

const CARD: [string, string][] = [
  ["association", "Card network"],
  ["last4", "Last four digits"],
  ["nameOnCard", "Name on card"],
  ["expiry", "Expiry (YYYY-MM)"],
  ["billingAddress", "Billing address"],
];

/**
 * The method the form describes: undefined when none is recorded, null while a chosen method's details are incomplete
 * (so the payment can't be sent yet).
 */
export function methodOf({ type, fields }: PaidByValue): NewPaymentMethod | undefined | null {
  if (type === "NONE") return undefined;
  if (type === "CASH") return { type };
  const names = type === "CHEQUE" ? CHEQUE : CARD;
  const filled = Object.fromEntries(names.map(([name]) => [name, (fields[name] ?? "").trim()]));
  if (Object.values(filled).some((value) => !value)) return null;
  if (type === "CARD" && !/^\d{4}$/.test(filled.last4)) return null;
  if (type === "CARD" && !/^\d{4}-\d{2}$/.test(filled.expiry)) return null;
  return { type, ...filled } as NewPaymentMethod;
}

/**
 * How a payment was made (§11.10): not recorded, cash, a cheque with its details, or a card by its network, its last
 * four digits (never the whole number), the name on it, its expiry month and billing address.
 */
export function PaidBy(props: { label: string; value: PaidByValue; onChange: (value: PaidByValue) => void }) {
  const { value, onChange } = props;
  const fields = value.type === "CHEQUE" ? CHEQUE : value.type === "CARD" ? CARD : [];
  const set = (name: string, text: string) => {
    const kept = name === "last4" ? text.replace(/\D/g, "").slice(0, 4) : text;
    onChange({ ...value, fields: { ...value.fields, [name]: kept } });
  };
  return (
    <Stack gap="xs" role="group" aria-label={props.label}>
      <SegmentedControl
        value={value.type}
        onChange={(type) => onChange({ type: type as PaidByValue["type"], fields: {} })}
        data={[
          { value: "NONE", label: "Not recorded" },
          { value: "CASH", label: "Cash" },
          { value: "CHEQUE", label: "Cheque" },
          { value: "CARD", label: "Card" },
        ]}
      />
      {fields.length > 0 && (
        <SimpleGrid cols={{ base: 1, sm: 2 }}>
          {fields.map(([name, label]) => (
            <TextInput
              key={name}
              label={label}
              value={value.fields[name] ?? ""}
              onChange={(e) => set(name, e.currentTarget.value)}
              inputMode={name === "last4" ? "numeric" : undefined}
            />
          ))}
        </SimpleGrid>
      )}
    </Stack>
  );
}
