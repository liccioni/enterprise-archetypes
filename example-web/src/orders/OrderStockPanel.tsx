import { Card, Table, Title } from "@mantine/core";
import type { OrderStockView } from "../api/types";

function ordinal(n: number): string {
  const tens = n % 100;
  if (tens >= 11 && tens <= 13) return `${n}th`;
  return `${n}${["th", "st", "nd", "rd"][n % 10] ?? "th"}`;
}

function describe(stock: OrderStockView): string {
  switch (stock.state) {
    case "RESERVED":
      return `Reserved: ${stock.serials.join(", ")}`;
    case "WAITING":
      return `On the waiting list (${ordinal(stock.waitingPosition ?? 0)})`;
    case "FULFILLED":
      return "Delivered";
    case "CANCELLED":
      return "Released";
  }
}

/** What became of each stock-tracked product on a sales order (Phase 16); nothing when none is tracked. */
export function OrderStockPanel({ stock }: { stock: OrderStockView[] }) {
  if (stock.length === 0) return null;
  return (
    <Card withBorder mb="md" data-order-stock>
      <Title order={3} mb="sm">
        Stock
      </Title>
      <Table>
        <Table.Tbody>
          {stock.map((s) => (
            <Table.Tr key={s.product}>
              <Table.Td>
                <code>{s.product}</code>
              </Table.Td>
              <Table.Td>{describe(s)}</Table.Td>
            </Table.Tr>
          ))}
        </Table.Tbody>
      </Table>
    </Card>
  );
}
