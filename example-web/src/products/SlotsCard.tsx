import { Anchor, Badge, Button, Card, Group, List, NumberInput, Table, Text, TextInput, Title } from "@mantine/core";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Link } from "react-router";
import { addSlots, listSlots, sendSlotEvent } from "../api/services";
import { getStock } from "../api/stock";
import type { NewSlotEvent, SlotView } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { slotTime, words } from "../lib/format";

/** A datetime-local value for tomorrow at 10:00 in the browser's zone. */
function tomorrowAtTen(): string {
  const d = new Date();
  d.setDate(d.getDate() + 1);
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T10:00`;
}

const num = (value: string | number) => (typeof value === "number" ? value : Number(value) || 0);

/** The steps Figure 7.25 allows from each status; reschedule is handled on its own. */
const STEPS: Record<SlotView["status"], ("Start" | "Complete" | "Cancel")[]> = {
  SCHEDULED: ["Start", "Cancel"],
  EXECUTING: ["Complete", "Cancel"],
  COMPLETED: [],
  CANCELLED: [],
};

const EVENTS = { Start: { type: "START" }, Complete: { type: "COMPLETE" }, Cancel: { type: "CANCEL" } } as const;

/** One slot: its time, status, booking and sale, and the steps it can take. */
function SlotRow({ slot, onEvent }: { slot: SlotView; onEvent: (event: NewSlotEvent) => void }) {
  const [moving, setMoving] = useState(false);
  const [start, setStart] = useState("");
  const length = new Date(slot.scheduledEnd).getTime() - new Date(slot.scheduledStart).getTime();
  const save = () => {
    const from = new Date(start);
    onEvent({ type: "RESCHEDULE", start: from.toISOString(), end: new Date(from.getTime() + length).toISOString() });
    setMoving(false);
  };
  return (
    <Table.Tr>
      <Table.Td>
        <code>{slot.serial}</code>
      </Table.Td>
      <Table.Td>{slotTime(slot.scheduledStart, slot.scheduledEnd)}</Table.Td>
      <Table.Td>
        <Badge variant="light">{words(slot.status)}</Badge>
      </Table.Td>
      <Table.Td>
        {slot.booking ? (
          <Anchor component={Link} to={`/orders/${slot.booking.orderId}`}>
            Booked
          </Anchor>
        ) : (
          "—"
        )}
      </Table.Td>
      <Table.Td>{slot.booking || slot.status !== "SCHEDULED" ? "—" : slot.onSale ? "On sale" : "Held back"}</Table.Td>
      <Table.Td>
        {moving ? (
          <Group gap="xs">
            <TextInput
              aria-label="New start"
              type="datetime-local"
              size="xs"
              value={start}
              onChange={(e) => setStart(e.currentTarget.value)}
            />
            <Button size="xs" onClick={save} disabled={!start}>
              Save
            </Button>
          </Group>
        ) : (
          <Group gap="xs">
            {slot.status === "SCHEDULED" && (
              <Button size="xs" variant="default" onClick={() => setMoving(true)}>
                Reschedule
              </Button>
            )}
            {STEPS[slot.status].map((step) => (
              <Button key={step} size="xs" variant="default" onClick={() => onEvent(EVENTS[step])}>
                {step}
              </Button>
            ))}
          </Group>
        )}
      </Table.Td>
    </Table.Tr>
  );
}

/** A service's slots (Phase 16b, §8.6–8.7): counts, what releases them, scheduling more, and each slot's steps. */
export function SlotsCard({ productId }: { productId: string }) {
  const queryClient = useQueryClient();
  const stock = useQuery({ queryKey: ["stock", productId], queryFn: () => getStock(productId) });
  const slots = useQuery({ queryKey: ["slots", productId], queryFn: () => listSlots(productId) });
  const [start, setStart] = useState(tomorrowAtTen);
  const [minutes, setMinutes] = useState(120);
  const [count, setCount] = useState(1);
  const [every, setEvery] = useState<number | "">("");
  const refresh = async () => {
    await queryClient.invalidateQueries({ queryKey: ["slots"] });
    await queryClient.invalidateQueries({ queryKey: ["stock"] });
    await queryClient.invalidateQueries({ queryKey: ["orders"] });
    await queryClient.invalidateQueries({ queryKey: ["order"] });
  };
  const add = useMutation({
    mutationFn: () =>
      addSlots(productId, {
        start: new Date(start).toISOString(),
        minutes,
        count,
        ...(every === "" ? {} : { everyMinutes: every }),
      }),
    onSuccess: refresh,
  });
  const step = useMutation({
    mutationFn: ({ serial, event }: { serial: string; event: NewSlotEvent }) => sendSlotEvent(productId, serial, event),
    onSuccess: refresh,
  });

  if (stock.error) return <ProblemAlert error={stock.error} />;
  const s = stock.data;
  if (!s) return null;

  return (
    <Card withBorder data-slots-card>
      <Title order={3} mb="sm">
        Slots
      </Title>
      <Text>
        On sale {s.available} · Held back {s.heldBack} · Booked {s.reserved}
      </Text>
      {s.releasedBy && (
        <Text size="sm" c="dimmed">
          Released by: {s.releasedBy}
        </Text>
      )}
      {s.waitingList.length > 0 && (
        <>
          <Text size="sm" fw={500} mt="sm">
            Waiting for a slot
          </Text>
          <List size="sm" aria-label="Waiting for a slot">
            {s.waitingList.map((w) => (
              <List.Item key={w.requestId}>
                {w.requester} wants {w.number} {w.number === 1 ? "slot" : "slots"}
              </List.Item>
            ))}
          </List>
        </>
      )}
      <Group mt="md" align="end">
        <TextInput
          label="First start"
          type="datetime-local"
          value={start}
          onChange={(e) => setStart(e.currentTarget.value)}
        />
        <NumberInput label="Minutes" min={1} max={1440} w={100} value={minutes} onChange={(v) => setMinutes(num(v))} />
        <NumberInput label="How many" min={1} max={200} w={100} value={count} onChange={(v) => setCount(num(v))} />
        <NumberInput
          label="Every (minutes)"
          min={1}
          w={130}
          value={every}
          onChange={(v) => setEvery(v === "" ? "" : num(v))}
        />
        <Button loading={add.isPending} disabled={!start} onClick={() => add.mutate()}>
          Add slots
        </Button>
      </Group>
      <ProblemAlert error={add.error ?? step.error} />
      <ProblemAlert error={slots.error} />
      {slots.data && slots.data.length > 0 && (
        <Table aria-label="Slots" mt="md">
          <Table.Thead>
            <Table.Tr>
              <Table.Th>Slot</Table.Th>
              <Table.Th>Time</Table.Th>
              <Table.Th>Status</Table.Th>
              <Table.Th>Booking</Table.Th>
              <Table.Th>Sale</Table.Th>
              <Table.Th />
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {slots.data.map((slot) => (
              <SlotRow key={slot.serial} slot={slot} onEvent={(event) => step.mutate({ serial: slot.serial, event })} />
            ))}
          </Table.Tbody>
        </Table>
      )}
    </Card>
  );
}
