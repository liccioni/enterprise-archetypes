import { Badge, Button, Card, Group, List, NativeSelect, Stack, Text, Title } from "@mantine/core";
import { notifications } from "@mantine/notifications";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { ProblemAlert } from "../components/ProblemAlert";
import { day, when } from "../lib/format";
import { kitchenKeys, signOff, type CheckResultView, type CheckView, type RunView, type StaffView } from "./api";
import { rulesOf, textsOf } from "./rules";

interface Step {
  position: number;
  value: unknown;
}

interface RuleExplained {
  name: string;
  value: boolean;
  override: { why: string; raisedBy: string } | null;
  steps: Step[] | null;
}

type Explanation = { result: boolean; rules: RuleExplained[] } | { missing: string; message: string };

/** What each rule of the check did: its value, then each reading and comparison it made, as "freezerTemp = -12". */
function Explained({ result, check }: { result: CheckResultView; check?: CheckView }) {
  const explanation = result.explanation as Explanation | null;
  if (!explanation) return null;
  if ("missing" in explanation) {
    return (
      <Text size="sm" c="dimmed">
        No {explanation.missing} reading: {explanation.message}
      </Text>
    );
  }
  const terms = new Map(rulesOf(check?.rule).map((rule) => [rule.name, rule.terms]));
  return (
    <Stack gap={2}>
      {explanation.rules.map((rule) => {
        const ruleTerms = terms.get(rule.name) ?? [];
        const texts = textsOf(ruleTerms);
        // Literals say nothing the rule text doesn't; show what was read and what each operator made of it.
        const steps = (rule.steps ?? []).filter((step) => {
          const type = ruleTerms[step.position - 1]?.type;
          return type !== "number" && type !== "date";
        });
        return (
          <Text key={rule.name} size="sm" c="dimmed">
            {rule.name}: {String(rule.value)}
            {rule.override
              ? ` (overridden by ${rule.override.raisedBy}: ${rule.override.why})`
              : steps.length > 0 &&
                ` — ${steps.map((step) => `${texts.get(step.position) ?? `#${step.position}`} = ${String(step.value)}`).join("; ")}`}
          </Text>
        );
      })}
    </Stack>
  );
}

interface Props {
  run: RunView;
  checks: CheckView[];
  staff: StaffView[];
  onChange: (run: RunView) => void;
}

/** One run: each check passed or failed and why, whether it was late, and its sign-off (or a form to sign it off). */
export function RunResult({ run, checks, staff, onChange }: Props) {
  const queryClient = useQueryClient();
  const [signer, setSigner] = useState("");
  const sign = useMutation({
    mutationFn: () => signOff(run.id, signer),
    onSuccess: async (signed) => {
      onChange(signed);
      notifications.show({ message: `Signed off by ${signed.signedOffByName ?? signed.signedOffBy}`, color: "green" });
      await queryClient.invalidateQueries({ queryKey: kitchenKeys.all });
    },
  });
  const byId = new Map(checks.map((check) => [check.id, check]));
  const title = `Run of ${day(run.businessDate)}`;
  return (
    <Card withBorder mb="md" component="section" aria-label={title}>
      <Group gap="xs" mb="xs">
        <Title order={3}>{title}</Title>
        {run.late && (
          <Badge color="orange" variant="light">
            late
          </Badge>
        )}
      </Group>
      <Text size="sm" c="dimmed" mb="sm">
        Recorded by {run.recordedByName}, {when(run.recordedAt)}
      </Text>
      <List listStyleType="none" spacing="xs" mb="md">
        {[...run.checks]
          .sort((a, b) => a.position - b.position)
          .map((result) => (
            <List.Item key={result.check} aria-label={result.label}>
              <Group gap="xs">
                <Badge color={result.passed ? "green" : "red"} variant="light">
                  {result.passed ? "passed" : "failed"}
                </Badge>
                <Text size="sm">{result.label}</Text>
              </Group>
              <Explained result={result} check={byId.get(result.check)} />
            </List.Item>
          ))}
      </List>
      {run.signedOffBy ? (
        <Text size="sm">
          Signed off by {run.signedOffByName ?? run.signedOffBy}, {when(run.signedOffAt)}
        </Text>
      ) : (
        <form
          aria-label="Sign off"
          onSubmit={(e) => {
            e.preventDefault();
            sign.mutate();
          }}
        >
          <Group align="flex-end">
            <NativeSelect
              label="Signer"
              value={signer}
              onChange={(e) => setSigner(e.currentTarget.value)}
              data={[
                { value: "", label: "Pick who signs off" },
                ...staff.map((member) => ({ value: member.party, label: member.name })),
              ]}
            />
            <Button type="submit" loading={sign.isPending} disabled={!signer}>
              Sign off
            </Button>
          </Group>
          <ProblemAlert error={sign.error} />
        </form>
      )}
    </Card>
  );
}
