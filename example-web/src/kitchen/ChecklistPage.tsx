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
  TextInput,
  Title,
} from "@mantine/core";
import { notifications } from "@mantine/notifications";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState, type ReactNode } from "react";
import { Link, useParams } from "react-router";
import { ProblemAlert } from "../components/ProblemAlert";
import { PageHeader } from "../layout/PageHeader";
import { day, when } from "../lib/format";
import {
  getChecklist,
  getSite,
  kitchenKeys,
  listRuns,
  recordRun,
  type ChecklistView,
  type Readings,
  type RunView,
  type StaffView,
} from "./api";
import { checklistWindow } from "./format";
import { readingsOf, ruleText, rulesOf } from "./rules";
import { RunResult } from "./RunResult";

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

function ChecksCard({ checklist }: { checklist: ChecklistView }) {
  return (
    <Section title="Checks">
      {checklist.checks.length === 0 ? (
        <Text c="dimmed">No checks</Text>
      ) : (
        <Table>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>#</Table.Th>
              <Table.Th>Check</Table.Th>
              <Table.Th>Responsibility</Table.Th>
              <Table.Th>Rule</Table.Th>
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {[...checklist.checks]
              .sort((a, b) => a.position - b.position)
              .map((check) => (
                <Table.Tr key={check.id}>
                  <Table.Td>{check.position}</Table.Td>
                  <Table.Td>{check.label}</Table.Td>
                  <Table.Td>{check.responsibility}</Table.Td>
                  <Table.Td>
                    {rulesOf(check.rule).map((rule) => (
                      <Text key={rule.name} size="sm" ff="monospace">
                        {ruleText(rule.terms)}
                      </Text>
                    ))}
                  </Table.Td>
                </Table.Tr>
              ))}
          </Table.Tbody>
        </Table>
      )}
    </Section>
  );
}

/** Today's run: who recorded it and one input per reading the checks' rules use (a number, or a box to tick). */
function RecordForm({
  checklist,
  staff,
  onSaved,
}: {
  checklist: ChecklistView;
  staff: StaffView[];
  onSaved: (run: RunView) => void;
}) {
  const queryClient = useQueryClient();
  const readings = readingsOf(checklist.checks);
  const [recordedBy, setRecordedBy] = useState("");
  const [numbers, setNumbers] = useState<Record<string, string>>({});
  const [ticked, setTicked] = useState<Record<string, boolean>>({});
  const save = useMutation({
    mutationFn: () => {
      // A number left blank isn't sent: the server fails the checks that need it, saying which reading was missing.
      const values: Readings = {};
      for (const reading of readings) {
        if (reading.kind === "proposition") values[reading.name] = ticked[reading.name] ?? false;
        else if ((numbers[reading.name] ?? "").trim() !== "") values[reading.name] = Number(numbers[reading.name]);
      }
      return recordRun(checklist.id, { recordedBy, readings: values });
    },
    onSuccess: async (run) => {
      onSaved(run);
      setNumbers({});
      setTicked({});
      notifications.show({ message: "Run recorded", color: "green" });
      await queryClient.invalidateQueries({ queryKey: kitchenKeys.all });
    },
  });
  return (
    <Section title="Record today's run">
      <form
        aria-label="Record today's run"
        onSubmit={(e) => {
          e.preventDefault();
          save.mutate();
        }}
      >
        <Stack gap="sm">
          <NativeSelect
            label="Recorded by"
            w={260}
            value={recordedBy}
            onChange={(e) => setRecordedBy(e.currentTarget.value)}
            data={[
              { value: "", label: "Pick who recorded it" },
              ...staff.map((member) => ({ value: member.party, label: member.name })),
            ]}
          />
          {readings.length === 0 && <Text c="dimmed">The checks read nothing.</Text>}
          <Group align="flex-end">
            {readings
              .filter((reading) => reading.kind === "number")
              .map((reading) => (
                <TextInput
                  key={reading.name}
                  name={reading.name}
                  label={reading.name}
                  type="number"
                  step="any"
                  w={160}
                  value={numbers[reading.name] ?? ""}
                  onChange={(e) => {
                    const value = e.currentTarget.value;
                    setNumbers((current) => ({ ...current, [reading.name]: value }));
                  }}
                />
              ))}
          </Group>
          {readings
            .filter((reading) => reading.kind === "proposition")
            .map((reading) => (
              <Checkbox
                key={reading.name}
                name={reading.name}
                label={reading.name}
                checked={ticked[reading.name] ?? false}
                onChange={(e) => {
                  const checked = e.currentTarget.checked;
                  setTicked((current) => ({ ...current, [reading.name]: checked }));
                }}
              />
            ))}
          <Group>
            <Button type="submit" loading={save.isPending} disabled={!recordedBy}>
              Save run
            </Button>
          </Group>
          <ProblemAlert error={save.error} />
        </Stack>
      </form>
    </Section>
  );
}

function PastRuns({ runs, onShow }: { runs: RunView[]; onShow: (run: RunView) => void }) {
  return (
    <Section title="Past runs">
      {runs.length === 0 ? (
        <Text c="dimmed">No runs yet</Text>
      ) : (
        <Table>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>Date</Table.Th>
              <Table.Th>Recorded</Table.Th>
              <Table.Th>Checks</Table.Th>
              <Table.Th>Signed off</Table.Th>
              <Table.Th />
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {runs.map((run) => {
              const failed = run.checks.filter((check) => !check.passed).map((check) => check.label);
              return (
                <Table.Tr key={run.id}>
                  <Table.Td>{day(run.businessDate)}</Table.Td>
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
                  <Table.Td>
                    <Button size="xs" variant="default" onClick={() => onShow(run)}>
                      Show
                    </Button>
                  </Table.Td>
                </Table.Tr>
              );
            })}
          </Table.Tbody>
        </Table>
      )}
    </Section>
  );
}

/** A checklist: its checks with their rules, a form to record today's run, the run's result and sign-off, past runs. */
export function ChecklistPage() {
  const { id = "" } = useParams();
  const checklist = useQuery({ queryKey: kitchenKeys.checklist(id), queryFn: () => getChecklist(id) });
  const siteId = checklist.data?.site;
  const site = useQuery({
    queryKey: kitchenKeys.site(siteId ?? ""),
    queryFn: () => getSite(siteId ?? ""),
    enabled: siteId !== undefined,
  });
  const runs = useQuery({ queryKey: kitchenKeys.runs(id), queryFn: () => listRuns(id) });
  const [shown, setShown] = useState<RunView | null>(null);
  const c = checklist.data;
  const staff = site.data?.staff ?? [];
  return (
    <>
      <PageHeader
        title={c?.name ?? "Checklist"}
        subtitle={
          c && (
            <>
              At{" "}
              <Anchor component={Link} to={`/kitchen/sites/${encodeURIComponent(c.site)}`} inherit>
                {site.data?.name ?? "its site"}
              </Anchor>
              , {checklistWindow(c)}, run by the {c.roleType}
            </>
          )
        }
        actions={
          <Anchor component={Link} to="/kitchen" size="sm">
            All sites
          </Anchor>
        }
      />
      <ProblemAlert error={checklist.error ?? site.error} />
      {c && (
        <>
          <ChecksCard checklist={c} />
          {/* The pickers are the site's staff: the form waits for them. */}
          {site.data && <RecordForm checklist={c} staff={staff} onSaved={setShown} />}
          {shown && <RunResult key={shown.id} run={shown} checks={c.checks} staff={staff} onChange={setShown} />}
          {runs.data && <PastRuns runs={runs.data} onShow={setShown} />}
          <ProblemAlert error={runs.error} />
        </>
      )}
    </>
  );
}
