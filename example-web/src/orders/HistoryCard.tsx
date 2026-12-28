import { Button, Card, Group, NumberInput, Select, Table, Text, TextInput, Title } from "@mantine/core";
import { useState } from "react";
import { sendAssessment, sendRejection, sendReturn } from "../api/orders";
import type { HistoryEntry, OrderView } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { useOrderChange } from "./useOrderChange";

type Kind = "reject" | "assess" | "return";
type Correction = { kind: Kind; entry: HistoryEntry };
type Request = Correction & { line: string; count: number; reason: string };

const LABELS: Record<Kind, string> = { reject: "Reject items", assess: "Mark assessed", return: "Return items" };

/** The corrections an event takes after the fact: rejections on a despatch or delivery, and so on. */
function correctionsFor(entry: HistoryEntry): Kind[] {
  if (entry.lines.length === 0) return [];
  if (entry.type === "Despatch") return ["reject"];
  if (entry.type === "Receipt") return entry.unassessed.length > 0 ? ["reject", "assess"] : ["reject"];
  if (entry.type === "Cancel" || entry.type === "AmendOrderLine") return ["return"];
  return [];
}

/** The lines a correction can name: an assessment only those not yet assessed. */
const linesFor = ({ kind, entry }: Correction) => (kind === "assess" ? entry.unassessed : entry.lines);

function send(orderId: string, { kind, entry, line, count, reason }: Request) {
  const why = reason.trim() || undefined;
  if (kind === "reject") return sendRejection(orderId, { event: entry.identifier!, line, count, reason: why });
  if (kind === "assess") return sendAssessment(orderId, { event: entry.identifier!, line });
  return sendReturn(orderId, {
    event: entry.index,
    items: Array.from({ length: count }, () => (why ? { line, reason: why } : { line })),
  });
}

/**
 * The order's audit trail (§9.10) in plain English, oldest first, with the corrections the library records against an
 * event already in it: items rejected from a despatch or delivery, a delivery checked, items returned after a
 * cancellation or a line amendment.
 */
export function HistoryCard({ order }: { order: OrderView }) {
  const [open, setOpen] = useState<Correction | null>(null);
  const [line, setLine] = useState<string | null>(null);
  const [count, setCount] = useState<string | number>(1);
  const [reason, setReason] = useState("");
  const start = (correction: Correction) => {
    setOpen(correction);
    setLine(linesFor(correction)[0] ?? null);
    setCount(1);
    setReason("");
  };
  const product = (id: string) => order.lines.find((l) => l.id === id)?.productType;
  const change = useOrderChange(
    order.id,
    (request: Request) => send(order.id, request),
    (request) => `${LABELS[request.kind]}: recorded`,
  );

  return (
    <Card withBorder mb="md">
      <Title order={3} mb="sm">
        History
      </Title>
      <Table>
        <Table.Thead>
          <Table.Tr>
            <Table.Th w={40}>#</Table.Th>
            <Table.Th>What happened</Table.Th>
            <Table.Th />
          </Table.Tr>
        </Table.Thead>
        <Table.Tbody>
          {order.history.map((entry) => (
            <Table.Tr key={entry.index}>
              <Table.Td>{entry.index + 1}</Table.Td>
              <Table.Td>{entry.summary}</Table.Td>
              <Table.Td>
                <Group gap="xs" justify="end">
                  {correctionsFor(entry).map((kind) => (
                    <Button key={kind} size="xs" variant="default" onClick={() => start({ kind, entry })}>
                      {LABELS[kind]}
                    </Button>
                  ))}
                </Group>
              </Table.Td>
            </Table.Tr>
          ))}
        </Table.Tbody>
      </Table>
      {open && (
        <Group mt="md" align="end">
          <Text fw={500}>
            {LABELS[open.kind]} — {open.entry.summary}
          </Text>
          <Select
            label="Line"
            data={linesFor(open).map((id) => ({ value: id, label: product(id) ? `${id} · ${product(id)}` : id }))}
            value={line}
            onChange={setLine}
            allowDeselect={false}
            w={160}
          />
          {open.kind !== "assess" && <NumberInput label="How many" min={1} value={count} onChange={setCount} w={100} />}
          {open.kind !== "assess" && (
            <TextInput label="Reason" value={reason} onChange={(e) => setReason(e.currentTarget.value)} />
          )}
          <Button
            loading={change.isPending}
            disabled={!line}
            onClick={() =>
              change.mutate({ ...open, line: line!, count: Number(count), reason }, { onSuccess: () => setOpen(null) })
            }
          >
            Record
          </Button>
          <Button variant="subtle" onClick={() => setOpen(null)}>
            Close
          </Button>
        </Group>
      )}
      <ProblemAlert error={change.error} />
    </Card>
  );
}
