import {
  Anchor,
  Badge,
  Button,
  Card,
  Checkbox,
  Group,
  NativeSelect,
  Stack,
  Table,
  Text,
  Textarea,
  Title,
} from "@mantine/core";
import { notifications } from "@mantine/notifications";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Link, useSearchParams } from "react-router";
import { ProblemAlert } from "../components/ProblemAlert";
import { PageHeader } from "../layout/PageHeader";
import { day, when, words } from "../lib/format";
import { getSite, kitchenKeys, listAlerts, listSites, resolveAlert, type AlertView } from "./api";

/** Resolving an alert: who did something about it (the site's staff) and what they did. */
function ResolveForm({ alert, onDone }: { alert: AlertView; onDone: () => void }) {
  const queryClient = useQueryClient();
  const site = useQuery({ queryKey: kitchenKeys.site(alert.site), queryFn: () => getSite(alert.site) });
  const [party, setParty] = useState("");
  const [note, setNote] = useState("");
  const resolve = useMutation({
    mutationFn: () => resolveAlert(alert.id, party, note.trim()),
    onSuccess: async () => {
      notifications.show({ message: "Alert resolved", color: "green" });
      await queryClient.invalidateQueries({ queryKey: kitchenKeys.all });
      onDone();
    },
  });
  return (
    <Card withBorder mb="md">
      <Title order={4} mb="xs">
        Resolve the {words(alert.kind)} alert for {alert.checklistName} on {day(alert.businessDate)} at {alert.siteName}
      </Title>
      <form
        aria-label="Resolve alert"
        onSubmit={(e) => {
          e.preventDefault();
          resolve.mutate();
        }}
      >
        <Stack gap="sm">
          <NativeSelect
            label="Resolved by"
            w={260}
            value={party}
            onChange={(e) => setParty(e.currentTarget.value)}
            data={[
              { value: "", label: "Pick who resolved it" },
              ...(site.data?.staff ?? []).map((member) => ({ value: member.party, label: member.name })),
            ]}
          />
          <Textarea
            label="Note"
            placeholder="What was done about it"
            value={note}
            onChange={(e) => setNote(e.currentTarget.value)}
          />
          <Group>
            <Button type="submit" loading={resolve.isPending} disabled={!party || note.trim() === ""}>
              Resolve
            </Button>
            <Button variant="default" onClick={onDone}>
              Cancel
            </Button>
          </Group>
          <ProblemAlert error={resolve.error ?? site.error} />
        </Stack>
      </form>
    </Card>
  );
}

/** Alerts across every kitchen site, open first, filtered by site and to open ones; an open one can be resolved. */
export function AlertsPage() {
  const [params, setParams] = useSearchParams();
  const siteFilter = params.get("site") ?? "";
  const openOnly = params.get("open") === "true";
  const filter = { site: siteFilter || undefined, open: openOnly || undefined };
  const sites = useQuery({ queryKey: kitchenKeys.sites(), queryFn: listSites });
  const alerts = useQuery({ queryKey: kitchenKeys.alerts(filter), queryFn: () => listAlerts(filter) });
  const [resolving, setResolving] = useState<AlertView | null>(null);
  const setParam = (name: string, value: string | null) =>
    setParams(
      (current) => {
        const next = new URLSearchParams(current);
        if (value) next.set(name, value);
        else next.delete(name);
        return next;
      },
      { replace: true },
    );
  return (
    <>
      <PageHeader
        title="Kitchen alerts"
        subtitle="Failed checks and missed windows at every site"
        actions={
          <Anchor component={Link} to="/kitchen" size="sm">
            All sites
          </Anchor>
        }
      />
      <Group align="flex-end" mb="md">
        <NativeSelect
          label="Site"
          w={240}
          value={siteFilter}
          onChange={(e) => setParam("site", e.currentTarget.value)}
          data={[
            { value: "", label: "All sites" },
            ...(sites.data ?? []).map((site) => ({ value: site.id, label: site.name })),
          ]}
        />
        <Checkbox
          label="Open only"
          mb={8}
          checked={openOnly}
          onChange={(e) => setParam("open", e.currentTarget.checked ? "true" : null)}
        />
      </Group>
      <ProblemAlert error={alerts.error ?? sites.error} />
      {resolving && <ResolveForm key={resolving.id} alert={resolving} onDone={() => setResolving(null)} />}
      {alerts.data?.length === 0 && <Text c="dimmed">{openOnly ? "No open alerts" : "No alerts"}</Text>}
      {alerts.data && alerts.data.length > 0 && (
        <Table>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>State</Table.Th>
              <Table.Th>Site</Table.Th>
              <Table.Th>Date</Table.Th>
              <Table.Th>Checklist</Table.Th>
              <Table.Th>Kind</Table.Th>
              <Table.Th>Note</Table.Th>
              <Table.Th />
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {alerts.data.map((alert) => (
              <Table.Tr key={alert.id}>
                <Table.Td>
                  <Badge color={alert.open ? "red" : "gray"} variant="light">
                    {alert.open ? "open" : "resolved"}
                  </Badge>
                </Table.Td>
                <Table.Td>
                  <Anchor component={Link} to={`/kitchen/sites/${encodeURIComponent(alert.site)}`}>
                    {alert.siteName}
                  </Anchor>
                </Table.Td>
                <Table.Td>{day(alert.businessDate)}</Table.Td>
                <Table.Td>
                  <Anchor component={Link} to={`/kitchen/checklists/${encodeURIComponent(alert.checklist)}`}>
                    {alert.checklistName}
                  </Anchor>
                </Table.Td>
                <Table.Td>{words(alert.kind)}</Table.Td>
                <Table.Td>
                  {alert.note}
                  {!alert.open && alert.resolvedByName && (
                    <Text size="xs" c="dimmed">
                      resolved by {alert.resolvedByName}, {when(alert.resolvedAt)}
                    </Text>
                  )}
                </Table.Td>
                <Table.Td>
                  {alert.open && (
                    <Button size="xs" variant="default" onClick={() => setResolving(alert)}>
                      Resolve
                    </Button>
                  )}
                </Table.Td>
              </Table.Tr>
            ))}
          </Table.Tbody>
        </Table>
      )}
    </>
  );
}
