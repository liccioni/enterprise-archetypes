import { Anchor, Button, Card, Group, Modal, NativeSelect, Skeleton, Stack, Table, Text, Title } from "@mantine/core";
import { useDisclosure } from "@mantine/hooks";
import { notifications } from "@mantine/notifications";
import { IconPlus } from "@tabler/icons-react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Link } from "react-router";
import { listParties, partyRoles } from "../api/parties";
import type { RoleView } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import {
  formRelationship,
  listRelationshipTypes,
  partyRelationships,
  type PartyRelationshipView,
  type RelationshipTypeView,
} from "../roles/api";

const choose = { value: "", label: "Choose…" };
const roleOptions = (roles: RoleView[] | undefined) => [
  choose,
  ...(roles ?? []).map((role) => ({ value: role.id, label: `${role.type} (${role.id.slice(0, 8)})` })),
];

/**
 * Which of two roles is the client: this party's, if the type allows its role type as client of theirs, else theirs
 * if the type allows it the other way round. A pair the type allows neither way is sent as is, for the server to
 * refuse with its reason.
 */
function sides(type: RelationshipTypeView | undefined, mine: RoleView, theirs: RoleView) {
  const allows = (client: RoleView, supplier: RoleView) =>
    (type?.allowed ?? []).some((pair) => pair.client === client.type && pair.supplier === supplier.type);
  return !allows(mine, theirs) && allows(theirs, mine)
    ? { client: theirs, supplier: mine }
    : { client: mine, supplier: theirs };
}

/** Forms a relationship between one of this party's roles and one of another party's, of a relationship type. */
function FormRelationshipForm({ partyId, onDone }: { partyId: string; onDone: () => void }) {
  const queryClient = useQueryClient();
  const ownRoles = useQuery({ queryKey: ["roles", partyId], queryFn: () => partyRoles(partyId) });
  const types = useQuery({ queryKey: ["relationship-types"], queryFn: listRelationshipTypes });
  const parties = useQuery({ queryKey: ["parties"], queryFn: () => listParties() });
  const [mineId, setMineId] = useState("");
  const [typeName, setTypeName] = useState("");
  const [otherId, setOtherId] = useState("");
  const [theirsId, setTheirsId] = useState("");
  const theirRoles = useQuery({
    queryKey: ["roles", otherId],
    queryFn: () => partyRoles(otherId),
    enabled: otherId !== "",
  });

  const mine = ownRoles.data?.find((role) => role.id === mineId);
  const theirs = theirRoles.data?.find((role) => role.id === theirsId);
  const type = types.data?.find((t) => t.name === typeName);
  const pair = mine && theirs ? sides(type, mine, theirs) : undefined;

  const create = useMutation({
    mutationFn: (chosen: { client: RoleView; supplier: RoleView }) =>
      formRelationship({ client: chosen.client.id, supplier: chosen.supplier.id, type: typeName }),
    onSuccess: async () => {
      await Promise.all(
        [partyId, otherId].flatMap((id) => [
          queryClient.invalidateQueries({ queryKey: ["relationships", id] }),
          queryClient.invalidateQueries({ queryKey: ["roles", id] }),
        ]),
      );
      notifications.show({ message: `${typeName} formed`, color: "green" });
      onDone();
    },
  });

  return (
    <form
      onSubmit={(e) => {
        e.preventDefault();
        if (pair) create.mutate(pair);
      }}
    >
      <Stack>
        <NativeSelect
          label="This party's role"
          data={roleOptions(ownRoles.data)}
          value={mineId}
          onChange={(e) => setMineId(e.currentTarget.value)}
        />
        <NativeSelect
          label="Relationship type"
          data={[choose, ...(types.data ?? []).map((t) => t.name)]}
          value={typeName}
          onChange={(e) => setTypeName(e.currentTarget.value)}
        />
        <NativeSelect
          label="The other party"
          data={[choose, ...(parties.data ?? []).map((p) => ({ value: p.id, label: p.name }))]}
          value={otherId}
          onChange={(e) => {
            setOtherId(e.currentTarget.value);
            setTheirsId("");
          }}
        />
        <NativeSelect
          label="Their role"
          data={roleOptions(theirRoles.data)}
          value={theirsId}
          disabled={otherId === ""}
          onChange={(e) => setTheirsId(e.currentTarget.value)}
        />
        {pair && (
          <Text size="sm" c="dimmed">
            {pair.client.type} is the client, {pair.supplier.type} the supplier.
          </Text>
        )}
        <ProblemAlert error={create.error ?? ownRoles.error ?? types.error ?? parties.error ?? theirRoles.error} />
        <Group justify="flex-end">
          <Button type="submit" loading={create.isPending} disabled={!pair || typeName === ""}>
            Form relationship
          </Button>
        </Group>
      </Stack>
    </form>
  );
}

/** This party's side of a relationship, and the other side; for one between two of its own roles, the client is its. */
function ends(relationship: PartyRelationshipView, partyId: string) {
  return relationship.client.party === partyId
    ? { mine: relationship.client, as: "client", other: relationship.supplier }
    : { mine: relationship.supplier, as: "supplier", other: relationship.client };
}

/** The relationships the party's roles are in (§5.3), each linking to the other party, and a form to form another. */
export function RelationshipsCard({ partyId }: { partyId: string }) {
  const relationships = useQuery({ queryKey: ["relationships", partyId], queryFn: () => partyRelationships(partyId) });
  const [opened, { open, close }] = useDisclosure(false);

  return (
    <Card withBorder mb="md">
      <Group justify="space-between" mb="sm">
        <Title order={3}>Relationships</Title>
        <Button size="xs" leftSection={<IconPlus size={14} />} onClick={open}>
          Form a relationship
        </Button>
      </Group>
      <ProblemAlert error={relationships.error} />
      {relationships.isPending && !relationships.error ? (
        <Skeleton height={60} />
      ) : relationships.data?.length === 0 ? (
        <Text c="dimmed">In no relationships.</Text>
      ) : (
        <Table>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>Relationship</Table.Th>
              <Table.Th>As</Table.Th>
              <Table.Th>With</Table.Th>
              <Table.Th>Their role</Table.Th>
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {relationships.data?.map((relationship) => {
              const { mine, as, other } = ends(relationship, partyId);
              return (
                <Table.Tr key={relationship.id}>
                  <Table.Td>{relationship.type}</Table.Td>
                  <Table.Td>
                    {mine.roleType} ({as})
                  </Table.Td>
                  <Table.Td>
                    <Anchor component={Link} to={`/parties/${other.party}`}>
                      {other.partyName ?? other.party}
                    </Anchor>
                  </Table.Td>
                  <Table.Td>{other.roleType}</Table.Td>
                </Table.Tr>
              );
            })}
          </Table.Tbody>
        </Table>
      )}
      <Modal opened={opened} onClose={close} title="Form a relationship">
        <FormRelationshipForm partyId={partyId} onDone={close} />
      </Modal>
    </Card>
  );
}
