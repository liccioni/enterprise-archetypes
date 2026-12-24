import { Anchor, Badge, Card, Skeleton, Table, Text, Title } from "@mantine/core";
import { useQueries, useQuery } from "@tanstack/react-query";
import { Link, useNavigate } from "react-router";
import { listCases } from "../api/cases";
import { partyRoles } from "../api/parties";
import { ProblemAlert } from "../components/ProblemAlert";
import { when } from "../lib/format";

/** The role types that raise customer service cases. */
const CUSTOMER_SIDE = ["Customer", "Customer agent"];

/** The customer service cases raised by any of the party's customer-side roles. */
export function CasesCard({ partyId }: { partyId: string }) {
  const navigate = useNavigate();
  // The same query as RolesCard's, so it is fetched once.
  const roles = useQuery({ queryKey: ["roles", partyId], queryFn: () => partyRoles(partyId) });
  const raisers = (roles.data ?? []).filter((role) => CUSTOMER_SIDE.includes(role.type));
  const cases = useQueries({
    queries: raisers.map((role) => ({
      queryKey: ["cases", { raisedBy: role.id }],
      queryFn: () => listCases(role.id),
    })),
  });
  const rows = cases.flatMap((q) => q.data ?? []);
  const error = roles.error ?? cases.find((q) => q.error)?.error;
  const pending = roles.isPending || cases.some((q) => q.isPending);

  return (
    <Card withBorder mb="md">
      <Title order={3} mb="sm">
        Cases
      </Title>
      <ProblemAlert error={error} />
      {pending && !error ? (
        <Skeleton height={60} />
      ) : rows.length === 0 ? (
        <Text c="dimmed">Raised no cases.</Text>
      ) : (
        <Table highlightOnHover>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>Title</Table.Th>
              <Table.Th>Raised as</Table.Th>
              <Table.Th>Managed by</Table.Th>
              <Table.Th>Status</Table.Th>
              <Table.Th>Opened</Table.Th>
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {rows.map((c) => (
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
                <Table.Td>{c.raisedBy.type}</Table.Td>
                <Table.Td>{c.caseManager.partyName}</Table.Td>
                <Table.Td>
                  <Badge color={c.open ? "green" : "gray"}>{c.open ? "Open" : "Closed"}</Badge>
                </Table.Td>
                <Table.Td>{when(c.start)}</Table.Td>
              </Table.Tr>
            ))}
          </Table.Tbody>
        </Table>
      )}
    </Card>
  );
}
