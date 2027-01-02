import { Anchor, Badge, Button, Card, Code, Group, Modal, Skeleton, Table, Text, Title } from "@mantine/core";
import { useDisclosure } from "@mantine/hooks";
import { IconPlus } from "@tabler/icons-react";
import { useQuery } from "@tanstack/react-query";
import { Link, useNavigate, useParams } from "react-router";
import { ApiError } from "../api/client";
import { getParty, partyOrders } from "../api/parties";
import { ProblemAlert } from "../components/ProblemAlert";
import { when, words } from "../lib/format";
import { formatMoney } from "../lib/money";
import { NewOrderForm } from "../orders/NewOrderForm";
import { AddressesCard } from "./AddressesCard";
import { CasesCard } from "./CasesCard";
import { RelationshipsCard } from "./RelationshipsCard";
import { RolesCard } from "./RolesCard";
import { PageHeader } from "../layout/PageHeader";

/** One party: who it is, its addresses, its roles and responsibilities, its relationships, its cases, and its orders. */
export function PartyPage() {
  const { id = "" } = useParams();
  const navigate = useNavigate();
  const [opened, { open, close }] = useDisclosure(false);
  const party = useQuery({ queryKey: ["party", id], queryFn: () => getParty(id) });
  const orders = useQuery({ queryKey: ["orders", { partyId: id }], queryFn: () => partyOrders(id) });

  if (party.error instanceof ApiError && party.error.status === 404) return <Text c="dimmed">No party {id}</Text>;
  if (party.error) return <ProblemAlert error={party.error} />;
  if (!party.data) return <Skeleton height={160} />;
  const p = party.data;

  return (
    <>
      <PageHeader title={p.name} badges={<Badge>{words(p.kind)}</Badge>} />
      <Card withBorder mb="md">
        <Text>
          <Text span fw={500}>
            Identifier{" "}
          </Text>
          <Code>{p.id}</Code>
        </Text>
        <Text>
          <Text span fw={500}>
            Description{" "}
          </Text>
          {p.description || "—"}
        </Text>
        <Title order={3} mt="md" mb="xs">
          Registered identifiers
        </Title>
        {p.registeredIdentifiers.length === 0 ? (
          <Text c="dimmed">None.</Text>
        ) : (
          <Table>
            <Table.Thead>
              <Table.Tr>
                <Table.Th>Identifier</Table.Th>
                <Table.Th>Type</Table.Th>
                <Table.Th>Issued by</Table.Th>
              </Table.Tr>
            </Table.Thead>
            <Table.Tbody>
              {p.registeredIdentifiers.map((r, i) => (
                <Table.Tr key={i}>
                  <Table.Td>{r.identifier}</Table.Td>
                  <Table.Td>{r.type || "—"}</Table.Td>
                  <Table.Td>{r.registrationAuthority}</Table.Td>
                </Table.Tr>
              ))}
            </Table.Tbody>
          </Table>
        )}
      </Card>
      <AddressesCard party={p} />
      <RolesCard partyId={p.id} />
      <RelationshipsCard partyId={p.id} />
      <CasesCard partyId={p.id} />
      <Card withBorder>
        <Group justify="space-between" mb="sm">
          <Title order={3}>Orders</Title>
          <Button size="xs" leftSection={<IconPlus size={14} />} onClick={open}>
            New order
          </Button>
        </Group>
        <ProblemAlert error={orders.error} />
        {orders.isPending && !orders.error ? (
          <Skeleton height={60} />
        ) : orders.data?.length === 0 ? (
          <Text c="dimmed">No orders with this party.</Text>
        ) : (
          <Table highlightOnHover>
            <Table.Thead>
              <Table.Tr>
                <Table.Th>Order</Table.Th>
                <Table.Th>Status</Table.Th>
                <Table.Th>Created</Table.Th>
                <Table.Th ta="right">Total after discounts</Table.Th>
              </Table.Tr>
            </Table.Thead>
            <Table.Tbody>
              {orders.data?.map((o) => (
                <Table.Tr
                  key={o.id}
                  style={{ cursor: "pointer" }}
                  onClick={(e) => {
                    if ((e.target as HTMLElement).closest("a")) return;
                    void navigate(`/orders/${o.id}`);
                  }}
                >
                  <Table.Td>
                    <Anchor component={Link} to={`/orders/${o.id}`}>
                      {o.id.slice(0, 8)}…
                    </Anchor>
                  </Table.Td>
                  <Table.Td>
                    <Badge variant="light">{words(o.status)}</Badge>
                  </Table.Td>
                  <Table.Td>{when(o.dateCreated)}</Table.Td>
                  <Table.Td ta="right">{formatMoney(o.discountedTotal)}</Table.Td>
                </Table.Tr>
              ))}
            </Table.Tbody>
          </Table>
        )}
      </Card>
      <Modal opened={opened} onClose={close} title="New order">
        <NewOrderForm customerId={p.id} onDone={close} />
      </Modal>
    </>
  );
}
