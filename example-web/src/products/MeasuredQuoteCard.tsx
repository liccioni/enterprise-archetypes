import { Button, Card, Group, Select, Stack, Text, TextInput, Title } from "@mantine/core";
import { useMutation } from "@tanstack/react-query";
import { useState } from "react";
import { measuredQuote } from "../api/products";
import type { MeasureView } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { formatMoney } from "../lib/money";

/**
 * A quote for a measured quantity (§7.24): an amount in any unit the product is sold in, converted to its preferred
 * unit along a stored conversion and priced per preferred unit.
 */
export function MeasuredQuoteCard({ productId, measure }: { productId: string; measure: MeasureView }) {
  const [amount, setAmount] = useState("");
  const [unit, setUnit] = useState<string | null>(measure.preferred.symbol);
  const units = [measure.preferred, ...measure.possible].map((u) => u.symbol);
  const run = useMutation({ mutationFn: () => measuredQuote(productId, amount.trim(), unit!) });
  const q = run.data;
  return (
    <Card withBorder component="section" aria-label="Quote by measure">
      <Title order={3} mb="sm">
        Quote by measure
      </Title>
      <Stack gap="xs">
        <Group align="end">
          <TextInput label="Amount" value={amount} onChange={(e) => setAmount(e.currentTarget.value)} w={120} />
          <Select label="Unit" data={units} value={unit} onChange={setUnit} w={120} />
          <Button variant="default" disabled={!amount.trim() || !unit || run.isPending} onClick={() => run.mutate()}>
            Quote
          </Button>
        </Group>
        {q && !run.isError && (
          <Text>
            {q.quantity.amount} {q.quantity.unit} = {q.inPreferred.amount} {q.inPreferred.unit}: {formatMoney(q.cost)}{" "}
            at {q.costPerUnit}
          </Text>
        )}
        <ProblemAlert error={run.error} />
      </Stack>
    </Card>
  );
}
