import { Button, Group, NativeSelect, Stack, Text, TextInput } from "@mantine/core";
import { useState } from "react";
import type { PartyRow, RuleOverrideJson } from "../api/types";
import { nowInstant } from "./usePlayground";

interface Props {
  overrides: RuleOverrideJson[];
  ruleNames: string[];
  parties: PartyRow[];
  partyName: (id: string) => string;
  onAdd: (override: RuleOverrideJson) => void;
  onRemove: (index: number) => void;
}

/** The set's own overrides (§12.20), saved with it: one per rule, each with a reason and the party who raised it. */
export function OverridesForm({ overrides, ruleNames, parties, partyName, onAdd, onRemove }: Props) {
  const [rule, setRule] = useState("");
  const [result, setResult] = useState("true");
  const [why, setWhy] = useState("");
  const [raisedBy, setRaisedBy] = useState("");
  const [problem, setProblem] = useState<string | null>(null);
  const ruleName = ruleNames.includes(rule) ? rule : (ruleNames[0] ?? "");
  const party = parties.some((p) => p.id === raisedBy) ? raisedBy : (parties[0]?.id ?? "");

  const add = () => {
    if (!why.trim() || !party || !ruleName) {
      setProblem("An override needs a reason and who raised it.");
      return;
    }
    setProblem(null);
    const at = nowInstant();
    onAdd({
      ruleName,
      override: result === "true",
      why: why.trim(),
      when: at,
      raisedBy: { partyIdentifier: party, when: at, reason: null },
      authorizedBy: [],
    });
    setWhy("");
  };

  return (
    <Stack gap="xs">
      {overrides.map((o, i) => (
        <Group key={`${o.ruleName}-${i}`} gap="xs">
          <Text>
            {`${o.ruleName} is ${o.override} — ${o.why} (raised by ${partyName(o.raisedBy.partyIdentifier)})`}
          </Text>
          <Button variant="default" size="xs" onClick={() => onRemove(i)}>
            Remove
          </Button>
        </Group>
      ))}
      <Group gap="xs" align="center">
        <NativeSelect
          aria-label="Rule to override"
          data={ruleNames}
          value={ruleName}
          onChange={(e) => setRule(e.currentTarget.value)}
        />
        <Text>is</Text>
        <NativeSelect
          aria-label="Result to use"
          data={["true", "false"]}
          value={result}
          onChange={(e) => setResult(e.currentTarget.value)}
        />
        <TextInput aria-label="Why" placeholder="Why" value={why} onChange={(e) => setWhy(e.currentTarget.value)} />
        <Text>raised by</Text>
        <NativeSelect
          aria-label="Raised by"
          data={parties.map((p) => ({ value: p.id, label: p.name }))}
          value={party}
          onChange={(e) => setRaisedBy(e.currentTarget.value)}
        />
        <Button variant="default" onClick={add}>
          Add override
        </Button>
      </Group>
      {problem && (
        <Text c="red" size="sm">
          {problem}
        </Text>
      )}
    </Stack>
  );
}
