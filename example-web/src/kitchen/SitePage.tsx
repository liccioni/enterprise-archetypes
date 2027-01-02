import { Anchor, Badge, Card, Group, Table, Text, Title } from "@mantine/core";
import { useQueries, useQuery } from "@tanstack/react-query";
import type { ReactNode } from "react";
import { Link, useParams } from "react-router";
import { ProblemAlert } from "../components/ProblemAlert";
import { PageHeader } from "../layout/PageHeader";
import { day, when, words } from "../lib/format";
import {
  getOverview,
  getReadings,
  getSite,
  kitchenKeys,
  listAlerts,
  listRuns,
  type IsoDate,
  type SiteOverview,
  type SiteView,
} from "./api";
import { checklistWindow } from "./format";
import { ReadingsChart } from "./ReadingsChart";
import { StatusBadge } from "./StatusBadge";

/** The freezer's limit in °C: a reading above it fails the demo's freezer check. */
const FREEZER_LIMIT = -18;
const RUN_DAYS = 7;

/** Today at a site, from the overview if it has it, else from the browser's clock in the site's time zone. */
function todayAt(site: SiteView, overview?: SiteOverview): IsoDate {
  return overview?.today ?? new Intl.DateTimeFormat("en-CA", { timeZone: site.timeZone }).format(new Date());
}

/** `date` less `days` days. */
function minusDays(date: IsoDate, days: number): IsoDate {
  const at = new Date(`${date}T00:00:00Z`);
  at.setUTCDate(at.getUTCDate() - days);
  return at.toISOString().slice(0, 10);
}

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <Card withBorder mb="md" component="section" aria-label={title}>
      <Title order={3} mb="sm">
        {title}
      </Title>
      {children}
    </Card>
  );
}

const Empty = ({ children }: { children: ReactNode }) => <Text c="dimmed">{children}</Text>;

function StaffCard({ site }: { site: SiteView }) {
  return (
    <Section title="Staff">
      {site.staff.length === 0 ? (
        <Empty>No staff yet</Empty>
      ) : (
        <Table>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>Name</Table.Th>
              <Table.Th>Roles</Table.Th>
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {site.staff.map((member) => (
              <Table.Tr key={member.party}>
                <Table.Td>
                  <Anchor component={Link} to={`/parties/${encodeURIComponent(member.party)}`}>
                    {member.name}
                  </Anchor>
                </Table.Td>
                <Table.Td>
                  <Group gap={4}>
                    {member.roles.map((role) => (
                      <Badge key={role} variant="light" color="gray">
                        {role}
                      </Badge>
                    ))}
                  </Group>
                </Table.Td>
              </Table.Tr>
            ))}
          </Table.Tbody>
        </Table>
      )}
    </Section>
  );
}

function ChecklistsCard({ site, today }: { site: SiteView; today?: SiteOverview }) {
  return (
    <Section title="Checklists">
      {site.checklists.length === 0 ? (
        <Empty>No checklists yet</Empty>
      ) : (
        <Table>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>Checklist</Table.Th>
              <Table.Th>Window</Table.Th>
              <Table.Th>Run by</Table.Th>
              <Table.Th>Today</Table.Th>
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {site.checklists.map((checklist) => {
              const status = today?.checklists.find((c) => c.id === checklist.id);
              return (
                <Table.Tr key={checklist.id}>
                  <Table.Td>
                    <Anchor component={Link} to={`/kitchen/checklists/${encodeURIComponent(checklist.id)}`}>
                      {checklist.name}
                    </Anchor>
                  </Table.Td>
                  <Table.Td>{checklistWindow(checklist)}</Table.Td>
                  <Table.Td>{checklist.roleType}</Table.Td>
                  <Table.Td>{status ? <StatusBadge status={status} /> : "—"}</Table.Td>
                </Table.Tr>
              );
            })}
          </Table.Tbody>
        </Table>
      )}
    </Section>
  );
}

function RunsCard({ site, today }: { site: SiteView; today: IsoDate }) {
  const results = useQueries({
    queries: site.checklists.map((checklist) => ({
      queryKey: kitchenKeys.runs(checklist.id),
      queryFn: () => listRuns(checklist.id),
    })),
  });
  const from = minusDays(today, RUN_DAYS - 1);
  const names = new Map(site.checklists.map((c) => [c.id, c.name]));
  const runs = results
    .flatMap((result) => result.data ?? [])
    .filter((run) => run.businessDate >= from && run.businessDate <= today)
    .sort((a, b) => b.businessDate.localeCompare(a.businessDate) || b.recordedAt.localeCompare(a.recordedAt));
  const loading = results.some((result) => result.isPending);
  return (
    <Section title={`Runs in the last ${RUN_DAYS} days`}>
      {runs.length === 0 && !loading ? (
        <Empty>No runs in the last {RUN_DAYS} days</Empty>
      ) : (
        <Table>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>Date</Table.Th>
              <Table.Th>Checklist</Table.Th>
              <Table.Th>Recorded</Table.Th>
              <Table.Th>Checks</Table.Th>
              <Table.Th>Signed off</Table.Th>
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {runs.map((run) => {
              const failed = run.checks.filter((check) => !check.passed).map((check) => check.label);
              return (
                <Table.Tr key={run.id}>
                  <Table.Td>{day(run.businessDate)}</Table.Td>
                  <Table.Td>{names.get(run.checklist)}</Table.Td>
                  <Table.Td>
                    {run.recordedByName}, {when(run.recordedAt)}{" "}
                    {run.late && (
                      <Badge color="orange" variant="light">
                        late
                      </Badge>
                    )}
                  </Table.Td>
                  <Table.Td>
                    {failed.length === 0 ? (
                      <Badge color="green" variant="light">
                        all passed
                      </Badge>
                    ) : (
                      <Text size="sm" c="red">
                        failed: {failed.join(", ")}
                      </Text>
                    )}
                  </Table.Td>
                  <Table.Td>{run.signedOffByName ?? "not yet"}</Table.Td>
                </Table.Tr>
              );
            })}
          </Table.Tbody>
        </Table>
      )}
      <ProblemAlert error={results.find((result) => result.error)?.error} />
    </Section>
  );
}

function AlertsCard({ siteId }: { siteId: string }) {
  const alerts = useQuery({
    queryKey: kitchenKeys.alerts({ site: siteId }),
    queryFn: () => listAlerts({ site: siteId }),
  });
  // The server sends open ones first; keep it so whatever the order it sends.
  const sorted = [...(alerts.data ?? [])].sort((a, b) => Number(b.open) - Number(a.open));
  return (
    <Section title="Alerts">
      {alerts.data?.length === 0 && <Empty>No alerts</Empty>}
      {sorted.length > 0 && (
        <Table>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>State</Table.Th>
              <Table.Th>Date</Table.Th>
              <Table.Th>Checklist</Table.Th>
              <Table.Th>Kind</Table.Th>
              <Table.Th>Note</Table.Th>
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {sorted.map((alert) => (
              <Table.Tr key={alert.id}>
                <Table.Td>
                  <Badge color={alert.open ? "red" : "gray"} variant="light">
                    {alert.open ? "open" : "resolved"}
                  </Badge>
                </Table.Td>
                <Table.Td>{day(alert.businessDate)}</Table.Td>
                <Table.Td>{alert.checklistName}</Table.Td>
                <Table.Td>{words(alert.kind)}</Table.Td>
                <Table.Td>
                  {alert.note}
                  {!alert.open && alert.resolvedByName && (
                    <Text size="xs" c="dimmed">
                      resolved by {alert.resolvedByName}, {when(alert.resolvedAt)}
                    </Text>
                  )}
                </Table.Td>
              </Table.Tr>
            ))}
          </Table.Tbody>
        </Table>
      )}
      <ProblemAlert error={alerts.error} />
    </Section>
  );
}

function FreezerCard({ siteId }: { siteId: string }) {
  const readings = useQuery({
    queryKey: kitchenKeys.readings(siteId, "freezerTemp"),
    queryFn: () => getReadings(siteId, "freezerTemp"),
  });
  return (
    <Section title="Freezer temperature">
      <Text size="sm" c="dimmed" mb="xs">
        The last 30 days of freezerTemp readings in °C; above {FREEZER_LIMIT} fails the freezer check.
      </Text>
      {readings.data && <ReadingsChart points={readings.data} limit={FREEZER_LIMIT} label="freezerTemp readings" />}
      <ProblemAlert error={readings.error} />
    </Section>
  );
}

/** A kitchen site: its staff, its checklists with today's status, the last week of runs, alerts and freezer readings. */
export function SitePage() {
  const { id = "" } = useParams();
  const site = useQuery({ queryKey: kitchenKeys.site(id), queryFn: () => getSite(id) });
  const overview = useQuery({ queryKey: kitchenKeys.overview(), queryFn: getOverview });
  const today = overview.data?.sites.find((s) => s.id === id);
  const s = site.data;
  return (
    <>
      <PageHeader
        title={s?.name ?? "Kitchen site"}
        subtitle={
          s && (
            <>
              A site of{" "}
              <Anchor component={Link} to={`/parties/${encodeURIComponent(s.business)}`} inherit>
                {s.businessName}
              </Anchor>
              , in {s.timeZone}
              {today && `, where today is ${today.today}`}
            </>
          )
        }
        actions={
          <Anchor component={Link} to="/kitchen" size="sm">
            All sites
          </Anchor>
        }
      />
      <ProblemAlert error={site.error} />
      <ProblemAlert error={overview.error} />
      {s && (
        <>
          <StaffCard site={s} />
          <ChecklistsCard site={s} today={today} />
          <RunsCard site={s} today={todayAt(s, today)} />
          <AlertsCard siteId={s.id} />
          <FreezerCard siteId={s.id} />
        </>
      )}
    </>
  );
}
