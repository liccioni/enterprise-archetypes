import { Anchor, Badge, Card, Group, SimpleGrid, Table, Text, Title } from "@mantine/core";
import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router";
import { ProblemAlert } from "../components/ProblemAlert";
import { PageHeader } from "../layout/PageHeader";
import { getOverview, kitchenKeys, type SiteOverview } from "./api";
import { checklistWindow } from "./format";
import { StatusBadge } from "./StatusBadge";

function SiteCard({ site }: { site: SiteOverview }) {
  return (
    <Card withBorder component="section" aria-label={site.name}>
      <Group justify="space-between" mb="xs" wrap="nowrap">
        <Title order={3}>
          <Anchor component={Link} to={`/kitchen/sites/${encodeURIComponent(site.id)}`} inherit>
            {site.name}
          </Anchor>
        </Title>
        <Badge color={site.openAlerts > 0 ? "red" : "gray"} variant="light">
          {site.openAlerts === 0
            ? "No open alerts"
            : `${site.openAlerts} open alert${site.openAlerts === 1 ? "" : "s"}`}
        </Badge>
      </Group>
      <Text size="sm" c="dimmed" mb="sm">
        Today is {site.today} in {site.timeZone}
      </Text>
      {site.checklists.length === 0 ? (
        <Text c="dimmed">No checklists yet</Text>
      ) : (
        <Table>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>Checklist</Table.Th>
              <Table.Th>Window</Table.Th>
              <Table.Th>Today</Table.Th>
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {site.checklists.map((checklist) => (
              <Table.Tr key={checklist.id}>
                <Table.Td>
                  <Anchor component={Link} to={`/kitchen/checklists/${encodeURIComponent(checklist.id)}`}>
                    {checklist.name}
                  </Anchor>
                </Table.Td>
                <Table.Td>{checklistWindow(checklist)}</Table.Td>
                <Table.Td>
                  <StatusBadge status={checklist} />
                </Table.Td>
              </Table.Tr>
            ))}
          </Table.Tbody>
        </Table>
      )}
    </Card>
  );
}

/** Every kitchen site with today's checklists, their statuses, and its open alerts (Phase 19b). */
export function KitchenOverviewPage() {
  const overview = useQuery({ queryKey: kitchenKeys.overview(), queryFn: getOverview });
  const sites = overview.data?.sites;
  return (
    <>
      <PageHeader
        title="Kitchen"
        subtitle="Food-safety checklists at each site, today"
        actions={
          <Anchor component={Link} to="/kitchen/alerts" size="sm">
            Alerts
          </Anchor>
        }
      />
      <ProblemAlert error={overview.error} />
      {sites?.length === 0 && <Text c="dimmed">No kitchen sites yet</Text>}
      {sites && sites.length > 0 && (
        <SimpleGrid cols={{ base: 1, md: 2 }}>
          {sites.map((site) => (
            <SiteCard key={site.id} site={site} />
          ))}
        </SimpleGrid>
      )}
    </>
  );
}
