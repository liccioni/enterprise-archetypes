import { Anchor, Badge, Card, SimpleGrid, Skeleton, Table, Text, Title } from "@mantine/core";
import { useQueries, useQuery, type UseQueryResult } from "@tanstack/react-query";
import { Link } from "react-router";
import { listCases } from "../api/cases";
import { listOrders } from "../api/orders";
import { listParties } from "../api/parties";
import { listProducts } from "../api/products";
import { getStock } from "../api/stock";
import { listRuleSets } from "../api/rules";
import { ProblemAlert } from "../components/ProblemAlert";
import { PageHeader } from "../layout/PageHeader";

const OPEN_ORDER = new Set(["OPEN", "INITIALIZING"]);
const RECENT = 5;

/** One count; each tile has its own query, so a failed list shows a dash there and nowhere else, even over data
 * another page cached (Rules caches [] when its lists fail). */
function Tile<T>({ label, query, count }: { label: string; query: UseQueryResult<T[]>; count: (rows: T[]) => number }) {
  return (
    <Card withBorder padding="md" data-tile={label}>
      <Text c="dimmed" size="sm">
        {label}
      </Text>
      {query.isPending ? (
        <Skeleton height={28} width={40} mt={4} />
      ) : (
        <Text fz={26} fw={600} lh={1.3}>
          {query.data && !query.isError ? count(query.data) : "–"}
        </Text>
      )}
    </Card>
  );
}

/** The products that need restocking: one stock request per listed product (the demo lists one). */
function useRestockIds(): string[] {
  const products = useQuery({ queryKey: ["products"], queryFn: listProducts });
  const stocks = useQueries({
    queries: (products.data ?? []).map((p) => ({ queryKey: ["stock", p.id], queryFn: () => getStock(p.id) })),
  });
  return (products.data ?? [])
    .filter((_, n) => stocks[n]?.data?.tracked && stocks[n]?.data?.needsRestock)
    .map((p) => p.id);
}

/** The home screen: how many of each thing the shop holds, and the newest customer service cases. */
export function OverviewPage() {
  const parties = useQuery({ queryKey: ["parties"], queryFn: () => listParties() });
  const orders = useQuery({ queryKey: ["orders"], queryFn: listOrders });
  const cases = useQuery({ queryKey: ["cases"], queryFn: () => listCases() });
  const ruleSets = useQuery({ queryKey: ["rule-sets"], queryFn: listRuleSets });
  const restockIds = useRestockIds();
  const restock = restockIds.length;

  const recent = [...(cases.data ?? [])].sort((a, b) => b.start.localeCompare(a.start)).slice(0, RECENT);

  return (
    <>
      <PageHeader title="Overview" subtitle="What's happening in the shop" />
      <SimpleGrid cols={{ base: 2, sm: restock > 0 ? 5 : 4 }} mb="lg">
        <Tile label="Parties" query={parties} count={(rows) => rows.length} />
        <Tile
          label="Open orders"
          query={orders}
          count={(rows) => rows.filter((o) => OPEN_ORDER.has(o.status)).length}
        />
        <Tile label="Open cases" query={cases} count={(rows) => rows.filter((c) => c.open).length} />
        <Tile label="Rule sets" query={ruleSets} count={(rows) => rows.length} />
        {restock > 0 && (
          <Card withBorder padding="md" data-tile="Needs restock">
            <Anchor
              component={Link}
              to={restock === 1 ? `/products/${restockIds[0]}` : "/products"}
              c="orange"
              size="sm"
            >
              Needs restock
            </Anchor>
            <Text fz={26} fw={600} lh={1.3}>
              {restock}
            </Text>
          </Card>
        )}
      </SimpleGrid>
      <Card withBorder padding="md">
        <Title order={4} mb="sm">
          Recent cases
        </Title>
        <ProblemAlert error={cases.error} />
        {cases.isPending ? (
          <Skeleton height={80} />
        ) : cases.data?.length === 0 ? (
          <Text c="dimmed">No cases yet.</Text>
        ) : (
          cases.data && (
            <Table aria-label="Recent cases" highlightOnHover>
              <Table.Thead>
                <Table.Tr>
                  <Table.Th>Title</Table.Th>
                  <Table.Th>Raised by</Table.Th>
                  <Table.Th>Status</Table.Th>
                </Table.Tr>
              </Table.Thead>
              <Table.Tbody>
                {recent.map((c) => (
                  <Table.Tr key={c.id}>
                    <Table.Td>
                      <Anchor component={Link} to={`/cases/${c.id}`}>
                        {c.title}
                      </Anchor>
                    </Table.Td>
                    <Table.Td>{c.raisedBy.partyName}</Table.Td>
                    <Table.Td>
                      <Badge color={c.open ? "green" : "gray"}>{c.open ? "Open" : "Closed"}</Badge>
                    </Table.Td>
                  </Table.Tr>
                ))}
              </Table.Tbody>
            </Table>
          )
        )}
      </Card>
    </>
  );
}
