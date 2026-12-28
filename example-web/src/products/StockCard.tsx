import { Alert, Button, Card, Group, NumberInput, Table, Text, Title } from "@mantine/core";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { addStock, getStock } from "../api/stock";
import { ProblemAlert } from "../components/ProblemAlert";
import { when } from "../lib/format";

/** A stock-tracked product's stock: counts, the restock warning, the instances and the waiting list (Phase 16). */
export function StockCard({ productId }: { productId: string }) {
  const queryClient = useQueryClient();
  const stock = useQuery({ queryKey: ["stock", productId], queryFn: () => getStock(productId) });
  const [count, setCount] = useState<number>(5);
  const add = useMutation({
    mutationFn: () => addStock(productId, count),
    onSuccess: async (updated) => {
      queryClient.setQueryData(["stock", productId], updated);
      await queryClient.invalidateQueries({ queryKey: ["stock"] });
    },
  });

  if (stock.error) return <ProblemAlert error={stock.error} />;
  const s = stock.data;
  if (!s?.tracked) return null;

  return (
    <Card withBorder data-stock-card>
      <Title order={3} mb="sm">
        Stock
      </Title>
      <Text>
        Available {s.available} · Reserved {s.reserved} · On order {s.onOrder}
      </Text>
      {s.needsRestock && (
        <Alert color="orange" mt="sm">
          Needs restock: available + on order is below the reorder level
          {s.reorderLevel !== null && ` (${s.reorderLevel})`}
        </Alert>
      )}
      <Group mt="md" align="end">
        <NumberInput
          label="How many"
          min={1}
          max={1000}
          w={120}
          value={count}
          onChange={(value) => setCount(typeof value === "number" ? value : Number(value) || 0)}
        />
        <Button loading={add.isPending} onClick={() => add.mutate()}>
          Add stock
        </Button>
      </Group>
      <ProblemAlert error={add.error} />
      {s.waitingList.length > 0 && (
        <>
          <Title order={4} mt="md" mb="xs">
            Waiting list
          </Title>
          <Table aria-label="Waiting list">
            <Table.Thead>
              <Table.Tr>
                <Table.Th>Requester</Table.Th>
                <Table.Th ta="right">Wanted</Table.Th>
                <Table.Th>Since</Table.Th>
              </Table.Tr>
            </Table.Thead>
            <Table.Tbody>
              {s.waitingList.map((w) => (
                <Table.Tr key={w.requestId}>
                  <Table.Td>{w.requester}</Table.Td>
                  <Table.Td ta="right">{w.number}</Table.Td>
                  <Table.Td>{when(w.received)}</Table.Td>
                </Table.Tr>
              ))}
            </Table.Tbody>
          </Table>
        </>
      )}
      {s.instances.length > 0 && (
        <Text size="sm" c="dimmed" mt="md">
          In stock:{" "}
          {s.instances.map((i, n) => (
            <span key={i.serial}>
              {n > 0 && ", "}
              <code>{i.serial}</code>
              {i.status === "RESERVED" && " (reserved)"}
            </span>
          ))}
        </Text>
      )}
    </Card>
  );
}
