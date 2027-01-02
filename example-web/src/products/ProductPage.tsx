import { Group, NumberInput, Skeleton, Stack, Table, Text, Title } from "@mantine/core";
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { useParams } from "react-router";
import { getProduct, quote } from "../api/products";
import type { PriceView } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { when } from "../lib/format";
import { formatMoney } from "../lib/money";
import { ruleSetText } from "./ruleSetText";
import { PageHeader } from "../layout/PageHeader";
import { InventoryCard } from "./InventoryCard";
import { MeasuredQuoteCard } from "./MeasuredQuoteCard";

function PriceTable({ prices, label }: { prices: PriceView[]; label: string }) {
  const measured = prices.some((p) => p.perUnit);
  return (
    <Table aria-label={label}>
      <Table.Thead>
        <Table.Tr>
          <Table.Th>Price</Table.Th>
          {measured && <Table.Th>Per unit</Table.Th>}
          <Table.Th>Valid from</Table.Th>
          <Table.Th>Valid to</Table.Th>
          <Table.Th>Applies when</Table.Th>
        </Table.Tr>
      </Table.Thead>
      <Table.Tbody>
        {prices.map((p, i) => (
          <Table.Tr key={i}>
            <Table.Td>{formatMoney(p.amount)}</Table.Td>
            {measured && <Table.Td>{p.perUnit ?? "—"}</Table.Td>}
            <Table.Td>{when(p.validFrom)}</Table.Td>
            <Table.Td>{when(p.validTo)}</Table.Td>
            <Table.Td>{p.preconditions ? ruleSetText(p.preconditions) : "for everyone"}</Table.Td>
          </Table.Tr>
        ))}
      </Table.Tbody>
    </Table>
  );
}

/** A quote for a quantity: the prices whose rules allow it, cheapest first. */
function Quote({ id }: { id: string }) {
  const [quantity, setQuantity] = useState<number | string>(12);
  const valid = typeof quantity === "number" && Number.isInteger(quantity) && quantity >= 1;
  const prices = useQuery({
    queryKey: ["quote", id, quantity],
    queryFn: () => quote(id, quantity as number),
    enabled: valid,
  });

  return (
    <Stack>
      <Group align="flex-start">
        <NumberInput
          label="Quantity"
          min={0}
          allowDecimal={false}
          allowNegative={false}
          value={quantity}
          onChange={setQuantity}
          error={valid ? undefined : "Enter a quantity of at least 1"}
        />
      </Group>
      {valid && <ProblemAlert error={prices.error} />}
      {valid && prices.data ? (
        prices.data.length === 0 ? (
          <Text c="dimmed">No price applies to {quantity}</Text>
        ) : (
          <>
            <Text>
              Cheapest for {quantity}: <strong>{formatMoney(prices.data[0]?.amount)}</strong> each
            </Text>
            <PriceTable prices={prices.data} label="Quote" />
          </>
        )
      ) : null}
    </Stack>
  );
}

/** A product type: its details, every price, and a quote for a quantity. */
export function ProductPage() {
  const { id = "" } = useParams();
  const product = useQuery({ queryKey: ["product", id], queryFn: () => getProduct(id) });

  if (product.error) return <ProblemAlert error={product.error} />;
  if (!product.data) return <Skeleton height={160} />;
  const p = product.data;
  return (
    <Stack>
      <PageHeader
        title={p.name}
        subtitle={
          <>
            <code>{p.id}</code> {p.description ? `· ${p.description}` : ""}
          </>
        }
      />
      {p.measure && (
        <Text>
          Sold by the {p.measure.preferred.name}
          {p.measure.possible.length > 0 && `, also in ${p.measure.possible.map((u) => u.symbol).join(", ")}`}
        </Text>
      )}
      <Title order={3}>Every price</Title>
      <PriceTable prices={p.prices} label="Prices" />
      <Title order={3}>Quote</Title>
      <Text c="dimmed" size="sm">
        The prices whose rules allow this quantity today, cheapest first.
      </Text>
      <Quote id={p.id} />
      {p.measure && <MeasuredQuoteCard productId={p.id} measure={p.measure} />}
      <InventoryCard productId={p.id} />
    </Stack>
  );
}
