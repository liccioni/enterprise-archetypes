import { Anchor, Badge, Button, Card, Code, Group, Skeleton, Stack, Table, Text, Title } from "@mantine/core";
import { notifications } from "@mantine/notifications";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useParams } from "react-router";
import { ApiError } from "../api/client";
import { getOrder, sendOrderEvent } from "../api/orders";
import { ProblemAlert } from "../components/ProblemAlert";
import { when, words } from "../lib/format";
import { balanceDue, formatMinor, formatMoney } from "../lib/money";
import { actionsFor, type OrderAction } from "./lifecycle";
import { HistoryCard } from "./HistoryCard";
import { LineEditor } from "./LineEditor";
import { MoneyActions } from "./MoneyActions";
import { OrderStockPanel } from "./OrderStockPanel";
import { PartyEditor } from "./PartyEditor";
import { TermsEditor } from "./TermsEditor";
import { PageHeader } from "../layout/PageHeader";

/**
 * One order: its parties and lines, the totals, the events it can take now, the editors and money actions the library
 * allows for its status, and its history with the corrections each event takes.
 */
export function OrderPage() {
  const { id = "" } = useParams();
  const queryClient = useQueryClient();
  const order = useQuery({ queryKey: ["order", id], queryFn: () => getOrder(id) });
  const act = useMutation({
    mutationFn: (action: OrderAction) => sendOrderEvent(id, action.event),
    onSuccess: async (updated, action) => {
      queryClient.setQueryData(["order", id], updated);
      await queryClient.invalidateQueries({ queryKey: ["orders"] });
      await queryClient.invalidateQueries({ queryKey: ["stock"] });
      notifications.show({ message: action.label, color: "green" });
    },
  });

  if (order.error instanceof ApiError && order.error.status === 404) return <Text c="dimmed">No order {id}</Text>;
  if (order.error) return <ProblemAlert error={order.error} />;
  if (!order.data) return <Skeleton height={160} />;
  const o = order.data;
  const due = balanceDue(o);
  const actions = actionsFor(o);

  return (
    <>
      <PageHeader
        title={`${o.kind === "SALES" ? "Sales" : "Purchase"} order`}
        badges={<Badge>{words(o.status)}</Badge>}
      />
      <Card withBorder mb="md">
        <Text>
          <Text span fw={500}>
            Identifier{" "}
          </Text>
          <Code>{o.id}</Code>
        </Text>
        <Text>
          <Text span fw={500}>
            Created{" "}
          </Text>
          {when(o.dateCreated)}
        </Text>
        <Text>
          <Text span fw={500}>
            Sales channel{" "}
          </Text>
          {o.salesChannel || "—"}
        </Text>
        {Object.entries(o.parties).map(([role, party]) => (
          <Text key={role}>
            <Text span fw={500}>
              {words(role)}
            </Text>{" "}
            {party.id ? (
              <Anchor component={Link} to={`/parties/${party.id}`}>
                {party.name}
              </Anchor>
            ) : (
              party.name
            )}
          </Text>
        ))}
        {o.orderReceiver && (
          <Text>
            <Text span fw={500}>
              {words("ORDER_RECEIVER")}
            </Text>{" "}
            {o.orderReceiver.id ? (
              <Anchor component={Link} to={`/parties/${o.orderReceiver.id}`}>
                {o.orderReceiver.name}
              </Anchor>
            ) : (
              o.orderReceiver.name
            )}
          </Text>
        )}
      </Card>
      <Card withBorder mb="md">
        <Title order={3} mb="sm">
          Lines
        </Title>
        <Table>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>Product</Table.Th>
              <Table.Th>Description</Table.Th>
              <Table.Th ta="right">Ordered</Table.Th>
              <Table.Th ta="right">Outstanding</Table.Th>
              <Table.Th ta="right">Unit price</Table.Th>
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {o.lines.map((line) => (
              <Table.Tr key={line.id}>
                <Table.Td>
                  <Anchor component={Link} to={`/products/${line.productType}`}>
                    {line.productType}
                  </Anchor>
                </Table.Td>
                <Table.Td>{line.description || "—"}</Table.Td>
                <Table.Td ta="right">{line.numberOrdered}</Table.Td>
                <Table.Td ta="right">{line.numberOutstanding}</Table.Td>
                <Table.Td ta="right">{formatMoney(line.unitPrice)}</Table.Td>
              </Table.Tr>
            ))}
          </Table.Tbody>
        </Table>
        <Group mt="md" gap="xl">
          <Text>
            <Text span fw={500}>
              Total
            </Text>
            <Text span ml="xs">
              {formatMoney(o.total)}
            </Text>
          </Text>
          <Text>
            <Text span fw={500}>
              Discounted
            </Text>
            <Text span ml="xs">
              {formatMoney(o.discountedTotal)}
            </Text>
          </Text>
          <Text>
            <Text span fw={500}>
              Invoiced
            </Text>
            <Text span ml="xs">
              {formatMoney(o.amountInvoiced)}
            </Text>
          </Text>
          <Text>
            <Text span fw={500}>
              Paid
            </Text>
            <Text span ml="xs">
              {formatMoney(o.amountPaid)}
            </Text>
          </Text>
          <Text>
            <Text span fw={500}>
              Balance
            </Text>
            <Text span ml="xs">
              {due ? formatMinor(due) : "—"}
            </Text>
          </Text>
        </Group>
        <Text size="sm" c="dimmed" mt="xs">
          Totals are with tax, rounded to the currency&apos;s minor unit; the balance is the discounted total less what
          was paid. Exact amounts from the API: total <Code>{o.total?.amount ?? "—"}</Code>, discounted{" "}
          <Code>{o.discountedTotal?.amount ?? "—"}</Code>, balance <Code>{o.balance?.amount ?? "—"}</Code>.
        </Text>
      </Card>
      <OrderStockPanel stock={o.stock} />
      <Card withBorder mb="md">
        <Title order={3} mb="sm">
          Next steps
        </Title>
        {actions.length === 0 ? (
          <Text c="dimmed">This order is {words(o.status)}; it takes no more events.</Text>
        ) : (
          <Group align="start">
            {actions.map((action) => (
              <Stack key={action.label} gap={4} align="center">
                <Button
                  variant={action.primary ? "filled" : "default"}
                  loading={act.isPending && act.variables === action}
                  disabled={act.isPending || action.disabledReason !== undefined}
                  onClick={() => act.mutate(action)}
                >
                  {action.label}
                </Button>
                {action.disabledReason && (
                  <Text size="xs" c="dimmed">
                    {action.disabledReason}
                  </Text>
                )}
              </Stack>
            ))}
          </Group>
        )}
        <ProblemAlert error={act.error} />
      </Card>
      <MoneyActions key={`money-${o.history.length}`} order={o} />
      <LineEditor key={`lines-${o.history.length}`} order={o} />
      <PartyEditor key={`parties-${o.history.length}`} order={o} />
      <TermsEditor key={`terms-${o.history.length}`} order={o} />
      <HistoryCard key={`history-${o.history.length}`} order={o} />
    </>
  );
}
