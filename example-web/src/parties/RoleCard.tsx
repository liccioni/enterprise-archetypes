import { Button, Card, Code, Group, NativeSelect, Table, Text, TextInput, Title } from "@mantine/core";
import { useMutation, useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { assess, getParty, getRoleType, giveResponsibility } from "../api/parties";
import type { AssignedResponsibilityView, RoleView } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { when } from "../lib/format";
import { parseFacts } from "./facts";

export function period(assigned: { validFrom: string | null; validTo: string | null }): string {
  if (!assigned.validFrom && !assigned.validTo) return "always";
  return `${assigned.validFrom ? when(assigned.validFrom) : "…"} to ${assigned.validTo ? when(assigned.validTo) : "…"}`;
}

/** The name of the party that signed, falling back to its identifier until (or unless) it loads. */
function PartyName({ id }: { id: string }) {
  const party = useQuery({ queryKey: ["party", id], queryFn: () => getParty(id) });
  return <>{party.data?.name ?? id}</>;
}

function ResponsibilityRow({ role, assigned }: { role: RoleView; assigned: AssignedResponsibilityView }) {
  const [outcome, setOutcome] = useState("");
  const check = useMutation({ mutationFn: () => assess(role.id, assigned.name, parseFacts(outcome)) });
  return (
    <Table.Tr>
      <Table.Td>
        {assigned.name}
        {assigned.description && (
          <Text size="sm" c="dimmed">
            {assigned.description}
          </Text>
        )}
      </Table.Td>
      <Table.Td>{assigned.mandatory ? "comes with the role" : "given"}</Table.Td>
      <Table.Td>{period(assigned)}</Table.Td>
      <Table.Td>
        {assigned.signedBy ? (
          <>
            <PartyName id={assigned.signedBy} />
            {assigned.reason ? ` (${assigned.reason})` : ""}
          </>
        ) : (
          "—"
        )}
      </Table.Td>
      <Table.Td>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            check.mutate();
          }}
        >
          <Group gap="xs" wrap="nowrap">
            <TextInput
              aria-label={`Outcome for ${assigned.name}`}
              placeholder="e.g. reviewsDone=4"
              value={outcome}
              onChange={(e) => setOutcome(e.currentTarget.value)}
            />
            <Button type="submit" variant="default" loading={check.isPending}>
              Assess
            </Button>
            {check.data && (
              <Text c={check.data.satisfied ? "green" : "red"} fw={500}>
                {check.data.satisfied ? "Satisfied" : "Not satisfied"}
              </Text>
            )}
          </Group>
          <ProblemAlert error={check.error} />
        </form>
      </Table.Td>
    </Table.Tr>
  );
}

/** One role the party plays: its responsibilities (each assessable against an outcome), relationships and a form to give another. */
export function RoleCard({ role, onChanged }: { role: RoleView; onChanged: () => void }) {
  const type = useQuery({ queryKey: ["role-type", role.type], queryFn: () => getRoleType(role.type) });
  const held = new Set(role.responsibilities.map((r) => r.name));
  const open = (type.data?.optional ?? []).filter((r) => !held.has(r.name));
  const [chosen, setChosen] = useState<string | undefined>(undefined);
  const name = chosen && open.some((r) => r.name === chosen) ? chosen : open[0]?.name;
  const give = useMutation({
    mutationFn: (responsibility: string) => giveResponsibility(role.id, responsibility),
    onSuccess: () => {
      setChosen(undefined);
      onChanged();
    },
  });

  return (
    <Card withBorder mb="md">
      <Group gap="xs" mb="xs">
        <Title order={4}>{role.type}</Title>
        <Code>{role.id}</Code>
      </Group>
      {role.responsibilities.length === 0 ? (
        <Text c="dimmed">No responsibilities.</Text>
      ) : (
        <Table>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>Responsibility</Table.Th>
              <Table.Th>How</Table.Th>
              <Table.Th>Applies</Table.Th>
              <Table.Th>Signed by</Table.Th>
              <Table.Th>Assess against an outcome</Table.Th>
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {role.responsibilities.map((assigned) => (
              <ResponsibilityRow key={assigned.name} role={role} assigned={assigned} />
            ))}
          </Table.Tbody>
        </Table>
      )}
      {role.relationships.length > 0 && (
        <Text c="dimmed" size="sm" mt="xs">
          In:{" "}
          {role.relationships.map((r) => `${r.type} (as ${r.supplier === role.id ? "supplier" : "client"})`).join(", ")}
        </Text>
      )}
      {open.length > 0 && name !== undefined && (
        <form
          onSubmit={(e) => {
            e.preventDefault();
            give.mutate(name);
          }}
        >
          <Group mt="sm" align="flex-end">
            <NativeSelect
              label="Give the responsibility"
              aria-label={`Optional responsibility for ${role.type}`}
              data={open.map((r) => r.name)}
              value={name}
              onChange={(e) => setChosen(e.currentTarget.value)}
            />
            <Button type="submit" variant="default" loading={give.isPending}>
              Give
            </Button>
          </Group>
        </form>
      )}
      <ProblemAlert error={give.error ?? type.error} />
    </Card>
  );
}
