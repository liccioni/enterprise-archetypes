import { Anchor, Badge, Button, Modal, Skeleton, Table, Text } from "@mantine/core";
import { useDisclosure } from "@mantine/hooks";
import { IconPlus } from "@tabler/icons-react";
import { useQuery } from "@tanstack/react-query";
import { Link, useNavigate } from "react-router";
import { listOrders } from "../api/orders";
import { ProblemAlert } from "../components/ProblemAlert";
import { when, words } from "../lib/format";
import { formatMoney } from "../lib/money";
import { NewOrderForm } from "./NewOrderForm";
import { PageHeader } from "../layout/PageHeader";

/** The orders as a table, newest first as the server serves them, with a modal to place one. */
export function OrdersPage() {
  const navigate = useNavigate();
  const [opened, { open, close }] = useDisclosure(false);
  const orders = useQuery({ queryKey: ["orders"], queryFn: listOrders });

  return (
    <>
      <PageHeader
        title="Orders"
        actions={
          <Button leftSection={<IconPlus size={16} />} onClick={open}>
            New order
          </Button>
        }
      />
      <ProblemAlert error={orders.error} />
      {orders.isPending && !orders.error ? (
        <Skeleton height={120} />
      ) : orders.data?.length === 0 ? (
        <Text c="dimmed">No orders yet</Text>
      ) : (
        <Table highlightOnHover>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>Order</Table.Th>
              <Table.Th>Purchaser</Table.Th>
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
                <Table.Td>{o.purchaser?.name ?? "—"}</Table.Td>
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
      <Modal opened={opened} onClose={close} title="New order">
        <NewOrderForm onDone={close} />
      </Modal>
    </>
  );
}
