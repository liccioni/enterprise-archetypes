import { Anchor, Button, Group, Modal, SegmentedControl, Skeleton, Table, Text, TextInput } from "@mantine/core";
import { useDisclosure } from "@mantine/hooks";
import { IconPlus, IconSearch } from "@tabler/icons-react";
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Link, useNavigate } from "react-router";
import { listParties } from "../api/parties";
import { ProblemAlert } from "../components/ProblemAlert";
import { words } from "../lib/format";
import { AddPartyForm } from "./AddPartyForm";
import { PageHeader } from "../layout/PageHeader";

/** The parties as a table, searchable and filterable by kind, with a modal to add one. */
export function PartiesPage() {
  const navigate = useNavigate();
  const [opened, { open, close }] = useDisclosure(false);
  const [search, setSearch] = useState("");
  const [kind, setKind] = useState("ALL");
  const parties = useQuery({ queryKey: ["parties"], queryFn: () => listParties() });

  const needle = search.trim().toLowerCase();
  const shown = (parties.data ?? []).filter(
    (p) => (kind === "ALL" || p.kind === kind) && (needle === "" || p.name.toLowerCase().includes(needle)),
  );

  return (
    <>
      <PageHeader
        title="Parties"
        actions={
          <Button leftSection={<IconPlus size={16} />} onClick={open}>
            Add party
          </Button>
        }
      />
      <Group mb="md">
        <TextInput
          placeholder="Search parties"
          aria-label="Search parties"
          leftSection={<IconSearch size={16} />}
          value={search}
          onChange={(e) => setSearch(e.currentTarget.value)}
        />
        <SegmentedControl
          value={kind}
          onChange={setKind}
          data={[
            { value: "ALL", label: "All" },
            { value: "PERSON", label: "Person" },
            { value: "ORGANIZATION", label: "Organization" },
          ]}
        />
      </Group>
      <ProblemAlert error={parties.error} />
      {parties.isPending && !parties.error ? (
        <Skeleton height={120} />
      ) : parties.data?.length === 0 ? (
        <Text c="dimmed">No parties yet</Text>
      ) : shown.length === 0 ? (
        <Text c="dimmed">No parties match</Text>
      ) : (
        <Table highlightOnHover>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>Name</Table.Th>
              <Table.Th>Kind</Table.Th>
              <Table.Th>Address</Table.Th>
              <Table.Th>Roles</Table.Th>
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {shown.map((p) => (
              <Table.Tr
                key={p.id}
                style={{ cursor: "pointer" }}
                onClick={(e) => {
                  if ((e.target as HTMLElement).closest("a")) return;
                  void navigate(`/parties/${p.id}`);
                }}
              >
                <Table.Td>
                  <Anchor component={Link} to={`/parties/${p.id}`}>
                    {p.name}
                  </Anchor>
                </Table.Td>
                <Table.Td>{words(p.kind)}</Table.Td>
                <Table.Td>{p.addresses[0]?.text ?? "—"}</Table.Td>
                <Table.Td>{p.roles.length > 0 ? p.roles.join(", ") : "—"}</Table.Td>
              </Table.Tr>
            ))}
          </Table.Tbody>
        </Table>
      )}
      <Modal opened={opened} onClose={close} title="Add party">
        <AddPartyForm onDone={close} />
      </Modal>
    </>
  );
}
