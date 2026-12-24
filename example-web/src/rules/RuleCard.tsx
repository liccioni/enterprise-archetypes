import { Button, Card, Group, Stack, Text, TextInput } from "@mantine/core";
import { useRef, useState } from "react";
import { ApiError } from "../api/client";
import { parseRule } from "../api/rules";
import type { RuleOutcome } from "../api/types";
import { Block, type Steps } from "./Block";
import { treeOf, type Node } from "./ruleBlocks";
import type { PlaygroundRule } from "./usePlayground";

interface Props {
  rule: PlaygroundRule;
  outcome: RuleOutcome | undefined;
  removable: boolean;
  partyName: (id: string) => string;
  onRename: (name: string) => void;
  onText: (text: string) => void;
  onTree: (tree: Node) => void;
  onRemove: () => void;
}

const message = (error: unknown) =>
  error instanceof ApiError
    ? (error.detail ?? error.title ?? error.message)
    : error instanceof Error
      ? error.message
      : String(error);

/** One rule: its name, its text (applied through the server's parser), its blocks and, once evaluated, its outcome. */
export function RuleCard({ rule, outcome, removable, partyName, onRename, onText, onTree, onRemove }: Props) {
  const [textError, setTextError] = useState<string | null>(null);
  const [applying, setApplying] = useState(false);
  const text = useRef<HTMLInputElement>(null);
  const steps: Steps | null = outcome?.steps ? new Map(outcome.steps.map((s) => [s.position, s.value])) : null;

  const apply = async () => {
    setTextError(null);
    setApplying(true);
    try {
      const parsed = await parseRule({ name: rule.name, condition: rule.text });
      onTree(treeOf(parsed.terms));
    } catch (error) {
      // The blocks stay as they were; the cursor goes to where the parser stopped.
      setTextError(message(error));
      if (error instanceof ApiError && error.column !== undefined && text.current) {
        const at = Math.max(0, error.column - 1);
        text.current.focus();
        text.current.setSelectionRange(at, at);
      }
    } finally {
      setApplying(false);
    }
  };

  return (
    <Card
      component="section"
      aria-label={`Rule ${rule.name}`}
      withBorder
      padding="md"
      style={{ opacity: outcome?.override ? 0.6 : undefined }}
    >
      <Stack gap="sm">
        <Group gap="xs">
          <Text fw={700}>Rule</Text>
          <TextInput
            key={rule.name}
            aria-label="Rule name"
            defaultValue={rule.name}
            w={180}
            onBlur={(e) => {
              const next = e.currentTarget.value.trim();
              if (next !== rule.name) onRename(next);
            }}
            onKeyDown={(e) => {
              if (e.key === "Enter") e.currentTarget.blur();
            }}
          />
          {removable && (
            <Button variant="default" size="xs" onClick={onRemove}>
              Remove rule
            </Button>
          )}
        </Group>
        <Group gap="xs" align="flex-start">
          <TextInput
            ref={text}
            aria-label="Rule as text"
            placeholder="e.g. isMember AND quantityOrdered >= 10"
            value={rule.text}
            onChange={(e) => onText(e.currentTarget.value)}
            error={textError}
            style={{ flex: 1 }}
            styles={{ input: { fontFamily: "var(--mantine-font-family-monospace)" } }}
          />
          <Button variant="default" onClick={apply} loading={applying}>
            Apply text
          </Button>
        </Group>
        <Block node={rule.tree} slot="bool" onChange={onTree} steps={steps} />
        {outcome?.override ? (
          <Text c="dimmed">
            Overridden: {String(outcome.value)} — {outcome.override.why} (raised by{" "}
            {partyName(outcome.override.raisedBy)})
          </Text>
        ) : outcome ? (
          <Text c={outcome.value ? "green" : "red"} fw={600}>
            This rule is {String(outcome.value)}
          </Text>
        ) : null}
      </Stack>
    </Card>
  );
}
