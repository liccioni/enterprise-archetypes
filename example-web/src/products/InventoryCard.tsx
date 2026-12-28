import { Button, Card, Checkbox, Group, Select, Text, Title } from "@mantine/core";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { listCapacityManagers, trackService } from "../api/services";
import { getStock } from "../api/stock";
import { ProblemAlert } from "../components/ProblemAlert";
import { SlotsCard } from "./SlotsCard";
import { StockCard } from "./StockCard";

const UNPAID = { name: "unpaid", condition: "NOT paid" };
const NONE = "";

/** Starts tracking a product as a service (Phase 16b): its capacity manager and whether bookings may be cancelled. */
function TrackServiceForm({ productId }: { productId: string }) {
  const queryClient = useQueryClient();
  const managers = useQuery({ queryKey: ["capacity-managers"], queryFn: listCapacityManagers });
  const [chosen, setChosen] = useState<string | null>(null);
  const [unpaidOnly, setUnpaidOnly] = useState(false);
  const manager = chosen ?? managers.data?.[0]?.name ?? NONE;
  const track = useMutation({
    mutationFn: () =>
      trackService(productId, { capacityManager: manager || null, cancellation: unpaidOnly ? UNPAID : null }),
    onSuccess: async (updated) => {
      queryClient.setQueryData(["stock", productId], updated);
      await queryClient.invalidateQueries({ queryKey: ["stock"] });
    },
  });
  const options = [
    ...(managers.data ?? []).map((m) => ({ value: m.name, label: `${m.name} · ${m.description}` })),
    { value: NONE, label: "None · every slot is on sale" },
  ];
  return (
    <Card withBorder data-track-card>
      <Title order={3} mb="sm">
        Stock
      </Title>
      <Text c="dimmed" size="sm">
        Not tracked yet.
      </Text>
      <Group mt="md" align="end">
        <Select
          label="Capacity manager"
          data={options}
          value={manager}
          onChange={(value) => setChosen(value ?? NONE)}
          allowDeselect={false}
          w={380}
        />
        <Button loading={track.isPending} onClick={() => track.mutate()}>
          Track as a service
        </Button>
      </Group>
      <Checkbox
        mt="sm"
        label="Bookings can be cancelled only while unpaid"
        checked={unpaidOnly}
        onChange={(e) => setUnpaidOnly(e.currentTarget.checked)}
      />
      <ProblemAlert error={managers.error ?? track.error} />
    </Card>
  );
}

/** A product's inventory: its stock if goods, its slots if a service, or the offer to track it as a service. */
export function InventoryCard({ productId }: { productId: string }) {
  const stock = useQuery({ queryKey: ["stock", productId], queryFn: () => getStock(productId) });
  if (stock.error) return <ProblemAlert error={stock.error} />;
  if (!stock.data) return null;
  if (stock.data.kind === "SERVICE") return <SlotsCard productId={productId} />;
  if (stock.data.tracked) return <StockCard productId={productId} />;
  return <TrackServiceForm productId={productId} />;
}
