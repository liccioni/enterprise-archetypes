import { Anchor, Badge, Button, Group, Modal, SegmentedControl, Skeleton, Table, Text } from "@mantine/core";
import { useDisclosure } from "@mantine/hooks";
import { IconPlus } from "@tabler/icons-react";
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Link, useNavigate } from "react-router";
import { listCases } from "../api/cases";
import { ProblemAlert } from "../components/ProblemAlert";
import { when } from "../lib/format";
import { NewCaseForm } from "./NewCaseForm";
import { PageHeader } from "../layout/PageHeader";

/** The customer service cases as a table, open ones by default, with a modal to open another. */
export function CasesPage() {
  const navigate = useNavigate();
  const [opened, { open, close }] = useDisclosure(false);
  const [status, setStatus] = useState("OPEN");
  const cases = useQuery({ queryKey: ["cases"], queryFn: () => listCases() });

  const shown = (cases.data ?? []).filter((c) => status === "ALL" || (status === "OPEN") === c.open);

  return (
    <>
      <PageHeader
        title="Customer service cases"
        actions={
          <Button leftSection={<IconPlus size={16} />} onClick={open}>
            New case
          </Button>
        }
      />
      <Group mb="md">
        <SegmentedControl
          aria-label="Status"
          value={status}
          onChange={setStatus}
          data={[
            { value: "OPEN", label: "Open" },
            { value: "CLOSED", label: "Closed" },
            { value: "ALL", label: "All" },
          ]}
        />
      </Group>
      <ProblemAlert error={cases.error} />
      {cases.isPending && !cases.error ? (
        <Skeleton height={120} />
      ) : cases.error ? null : cases.data?.length === 0 ? (
        <Text c="dimmed">No cases yet</Text>
      ) : shown.length === 0 ? (
        <Text c="dimmed">No cases match</Text>
      ) : (
        <Table highlightOnHover>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>Title</Table.Th>
              <Table.Th>Raised by</Table.Th>
              <Table.Th>Managed by</Table.Th>
              <Table.Th>Priority</Table.Th>
              <Table.Th>Status</Table.Th>
              <Table.Th>Opened</Table.Th>
              <Table.Th>Threads</Table.Th>
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {shown.map((c) => (
              <Table.Tr
                key={c.id}
                style={{ cursor: "pointer" }}
                onClick={(e) => {
                  if ((e.target as HTMLElement).closest("a")) return;
                  void navigate(`/cases/${c.id}`);
                }}
              >
                <Table.Td>
                  <Anchor component={Link} to={`/cases/${c.id}`}>
                    {c.title}
                  </Anchor>
                </Table.Td>
                <Table.Td>{c.raisedBy.partyName}</Table.Td>
                <Table.Td>{c.caseManager.partyName}</Table.Td>
                <Table.Td>{c.priority}</Table.Td>
                <Table.Td>
                  <Badge color={c.open ? "green" : "gray"}>{c.open ? "Open" : "Closed"}</Badge>
                </Table.Td>
                <Table.Td>{when(c.start)}</Table.Td>
                <Table.Td>{c.threads}</Table.Td>
              </Table.Tr>
            ))}
          </Table.Tbody>
        </Table>
      )}
      <Modal opened={opened} onClose={close} title="New case">
        <NewCaseForm onDone={close} />
      </Modal>
    </>
  );
}
