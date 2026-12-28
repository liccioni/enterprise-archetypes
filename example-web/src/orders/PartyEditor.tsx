import { Button, Card, Group, Select, TextInput, Title } from "@mantine/core";
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { sendOrderEvent } from "../api/orders";
import { listParties } from "../api/parties";
import type { NewOrderEvent, OrderView } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { words } from "../lib/format";
import { useOrderChange } from "./useOrderChange";

const ROLES = [
  "VENDOR",
  "SALES_AGENT",
  "PAYMENT_RECEIVER",
  "ORDER_INITIATOR",
  "PURCHASER",
  "ORDER_RECEIVER",
  "ORDER_LINE_RECEIVER",
];

type Labelled = { label: string; event: NewOrderEvent };

/** Roles every order must have (§9.12). */
const MANDATORY = new Set(["VENDOR", "PAYMENT_RECEIVER", "ORDER_INITIATOR", "PURCHASER"]);

/**
 * Whether the library would let the role's party go: an optional role the order has, or a line's receiver. The order
 * receiver stays, since lines rarely have receivers of their own and the library refuses an order nobody receives.
 */
function removable(order: OrderView, role: string | null, line: string | null): boolean {
  if (!role || MANDATORY.has(role) || role === "ORDER_RECEIVER") return false;
  if (role === "ORDER_LINE_RECEIVER") return line !== null;
  return role in order.parties;
}

/**
 * Amends who plays a role in an open order (§9.15): a party for the role, or none. A line receiver is set on one
 * line. The library keeps the order's rules, e.g. one party can't both buy and sell.
 */
export function PartyEditor({ order }: { order: OrderView }) {
  const [role, setRole] = useState<string | null>(null);
  const [party, setParty] = useState<string | null>(null);
  const [line, setLine] = useState<string | null>(null);
  const [reason, setReason] = useState("");
  const parties = useQuery({ queryKey: ["parties"], queryFn: () => listParties() });
  const change = useOrderChange(
    order.id,
    (action: Labelled) => sendOrderEvent(order.id, action.event),
    (action) => action.label,
  );
  if (order.status !== "OPEN") return null;

  const forLine = role === "ORDER_LINE_RECEIVER";
  const event = (withParty: boolean): NewOrderEvent => ({
    type: "AMEND_PARTY",
    role: role!,
    ...(withParty ? { party: party! } : {}),
    ...(forLine && line ? { line } : {}),
    ...(reason.trim() ? { reason: reason.trim() } : {}),
  });

  return (
    <Card withBorder mb="md">
      <Title order={3} mb="sm">
        Amend parties
      </Title>
      <Group align="end">
        <Select
          label="Role"
          data={ROLES.map((r) => ({ value: r, label: words(r) }))}
          value={role}
          onChange={setRole}
          w={200}
        />
        <Select
          label="Party"
          searchable
          data={(parties.data ?? []).map((p) => ({ value: p.id, label: p.name }))}
          value={party}
          onChange={setParty}
          w={220}
        />
        {forLine && (
          <Select
            label="Line"
            data={order.lines.map((l) => ({ value: l.id, label: `${l.id} · ${l.productType}` }))}
            value={line}
            onChange={setLine}
            w={160}
          />
        )}
        <TextInput label="Why" value={reason} onChange={(e) => setReason(e.currentTarget.value)} />
        <Button
          variant="default"
          disabled={!role || !party || (forLine && !line) || change.isPending}
          onClick={() => change.mutate({ label: `${words(role!)} set`, event: event(true) })}
        >
          Set party
        </Button>
        <Button
          variant="subtle"
          color="red"
          disabled={!removable(order, role, line) || change.isPending}
          onClick={() => change.mutate({ label: `${words(role!)} removed`, event: event(false) })}
        >
          Remove party
        </Button>
      </Group>
      <ProblemAlert error={change.error} />
    </Card>
  );
}
