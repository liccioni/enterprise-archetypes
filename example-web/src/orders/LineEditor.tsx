import { Button, Card, Group, NumberInput, Table, TextInput, Title } from "@mantine/core";
import { useState } from "react";
import { sendOrderEvent } from "../api/orders";
import type { LineView, NewOrderEvent, OrderView } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { useOrderChange } from "./useOrderChange";

type Labelled = { label: string; event: NewOrderEvent };

function LineRow(props: { line: LineView; only: boolean; onSend: (a: Labelled) => void; pending: boolean }) {
  const { line, only, onSend, pending } = props;
  const [quantity, setQuantity] = useState<string | number>(line.numberOrdered);
  return (
    <Table.Tr>
      <Table.Td>
        {line.id} · {line.productType}
      </Table.Td>
      <Table.Td>
        <NumberInput
          aria-label={`Quantity of line ${line.id}`}
          min={1}
          value={quantity}
          onChange={setQuantity}
          w={100}
        />
      </Table.Td>
      <Table.Td>
        <Group gap="xs" justify="end">
          <Button
            size="xs"
            variant="default"
            disabled={pending || Number(quantity) === line.numberOrdered}
            onClick={() =>
              onSend({
                label: `Line ${line.id} changed`,
                event: {
                  type: "AMEND_LINE",
                  target: line.id,
                  newLine: { productType: line.productType, quantity: Number(quantity), taxes: line.taxes },
                },
              })
            }
          >
            Change
          </Button>
          <Button
            size="xs"
            variant="subtle"
            color="red"
            disabled={pending || only}
            title={only ? "An order needs at least one line" : undefined}
            onClick={() => onSend({ label: `Line ${line.id} removed`, event: { type: "AMEND_LINE", target: line.id } })}
          >
            Remove
          </Button>
        </Group>
      </Table.Td>
    </Table.Tr>
  );
}

/**
 * Amends an open order's lines (§9.14): a new quantity for a line, keeping its product and taxes; removing it; or
 * adding one. A line of a stock-tracked product can't be amended while the order holds its stock; the API says so.
 */
export function LineEditor({ order }: { order: OrderView }) {
  const [product, setProduct] = useState("");
  const [quantity, setQuantity] = useState<string | number>(1);
  const [vat, setVat] = useState("20");
  const change = useOrderChange(
    order.id,
    (action: Labelled) => sendOrderEvent(order.id, action.event),
    (action) => action.label,
  );
  if (order.status !== "OPEN") return null;

  return (
    <Card withBorder mb="md">
      <Title order={3} mb="sm">
        Amend lines
      </Title>
      <Table>
        <Table.Tbody>
          {order.lines.map((line) => (
            <LineRow
              key={`${line.id}-${line.numberOrdered}`}
              line={line}
              only={order.lines.length === 1}
              onSend={change.mutate}
              pending={change.isPending}
            />
          ))}
        </Table.Tbody>
      </Table>
      <Group mt="md" align="end">
        <TextInput label="Product" value={product} onChange={(e) => setProduct(e.currentTarget.value)} />
        <NumberInput label="Quantity" min={1} value={quantity} onChange={setQuantity} w={100} />
        <TextInput label="VAT %" value={vat} onChange={(e) => setVat(e.currentTarget.value)} w={80} />
        <Button
          variant="default"
          disabled={!product.trim() || change.isPending}
          onClick={() =>
            change.mutate({
              label: "Line added",
              event: {
                type: "AMEND_LINE",
                newLine: {
                  productType: product.trim(),
                  quantity: Number(quantity),
                  taxes: vat.trim() ? [{ type: "VAT", rate: vat.trim() }] : [],
                },
              },
            })
          }
        >
          Add line
        </Button>
      </Group>
      <ProblemAlert error={change.error} />
    </Card>
  );
}
