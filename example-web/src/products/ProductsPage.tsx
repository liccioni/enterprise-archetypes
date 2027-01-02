import { Anchor, Badge, Group, Skeleton, Table, Text, TextInput } from "@mantine/core";
import { IconSearch } from "@tabler/icons-react";
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Link, useNavigate } from "react-router";
import { listProducts } from "../api/products";
import { ProblemAlert } from "../components/ProblemAlert";
import { PageHeader } from "../layout/PageHeader";

/** The product types as a searchable table; each opens its prices and a quote. */
export function ProductsPage() {
  const navigate = useNavigate();
  const [search, setSearch] = useState("");
  const products = useQuery({ queryKey: ["products"], queryFn: listProducts });

  const needle = search.trim().toLowerCase();
  const shown = (products.data ?? []).filter((p) => needle === "" || p.name.toLowerCase().includes(needle));

  return (
    <>
      <PageHeader title="Products &amp; prices" />
      <Group mb="md">
        <TextInput
          placeholder="Search products"
          aria-label="Search products"
          leftSection={<IconSearch size={16} />}
          value={search}
          onChange={(e) => setSearch(e.currentTarget.value)}
        />
      </Group>
      <ProblemAlert error={products.error} />
      {products.isPending && !products.error ? (
        <Skeleton height={120} />
      ) : products.data?.length === 0 ? (
        <Text c="dimmed">No products yet</Text>
      ) : shown.length === 0 ? (
        <Text c="dimmed">No products match</Text>
      ) : (
        <Table highlightOnHover>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>Name</Table.Th>
              <Table.Th>Identifier</Table.Th>
              <Table.Th>Prices</Table.Th>
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {shown.map((p) => (
              <Table.Tr
                key={p.id}
                style={{ cursor: "pointer" }}
                onClick={(e) => {
                  if ((e.target as HTMLElement).closest("a")) return;
                  void navigate(`/products/${encodeURIComponent(p.id)}`);
                }}
              >
                <Table.Td>
                  <Anchor component={Link} to={`/products/${encodeURIComponent(p.id)}`}>
                    {p.name}
                  </Anchor>
                  {p.measure && (
                    <Badge variant="light" ml="xs">
                      by the {p.measure.preferred.name}
                    </Badge>
                  )}
                </Table.Td>
                <Table.Td>
                  <code>{p.id}</code>
                </Table.Td>
                <Table.Td>{p.prices.length}</Table.Td>
              </Table.Tr>
            ))}
          </Table.Tbody>
        </Table>
      )}
    </>
  );
}
