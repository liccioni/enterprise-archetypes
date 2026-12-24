import { ActionIcon, Badge, Group, Menu, Paper, Stack, Text, TextInput } from "@mantine/core";
import { IconChevronDown } from "@tabler/icons-react";
import { when } from "../lib/format";
import { CONNECTIVES, QUANTIFIERS, type Node } from "./ruleBlocks";
import { EMPTY, nowInstant } from "./usePlayground";

/** What a slot wants: true or false (an operator or a proposition), or a value (a variable or a literal). */
export type Slot = "bool" | "value";
export type Steps = Map<number, boolean | string>;

const SYMBOLS: Record<string, string> = {
  AND: "AND",
  OR: "OR",
  XOR: "XOR",
  NOT: "NOT",
  EQUAL_TO: "=",
  NOT_EQUAL_TO: "≠",
  GREATER_THAN: ">",
  LESS_THAN: "<",
  GREATER_THAN_OR_EQUAL_TO: "≥",
  LESS_THAN_OR_EQUAL_TO: "≤",
};

const label = (choice: string) => SYMBOLS[choice] ?? choice;

function describe(node: Node): string {
  if (node.kind === "empty") return "?";
  if (node.kind === "operator") return label(node.operator);
  return node.kind === "number" || node.kind === "date" ? node.value : node.name;
}

/** The block a menu choice turns this one into; an operator changed to one of its own shape keeps its operands. */
export function changed(node: Node, choice: string): Node {
  const sameShape =
    node.kind === "operator" &&
    (CONNECTIVES.includes(choice)
      ? CONNECTIVES.includes(node.operator)
      : QUANTIFIERS.includes(choice) && QUANTIFIERS.includes(node.operator));
  if (CONNECTIVES.includes(choice) || QUANTIFIERS.includes(choice)) {
    return {
      kind: "operator",
      operator: choice,
      args: sameShape && node.kind === "operator" ? node.args : [EMPTY(), EMPTY()],
    };
  }
  if (choice === "NOT") return { kind: "operator", operator: "NOT", args: [EMPTY()] };
  const name = node.kind === "proposition" || node.kind === "variable" ? node.name : "";
  if (choice === "proposition") return { kind: "proposition", name: name || "isTrue" };
  if (choice === "variable") return { kind: "variable", name: name || "amount" };
  if (choice === "number") return { kind: "number", value: "0" };
  return { kind: "date", value: nowInstant() };
}

function BlockMenu({ node, slot, onChange }: { node: Node; slot: Slot; onChange: (node: Node) => void }) {
  const options =
    slot === "bool" ? [...CONNECTIVES, "NOT", ...QUANTIFIERS, "proposition"] : ["variable", "number", "date"];
  return (
    <Menu position="bottom-end" withinPortal>
      <Menu.Target>
        <ActionIcon variant="subtle" size="sm" aria-label="Change this block">
          <IconChevronDown size={14} />
        </ActionIcon>
      </Menu.Target>
      <Menu.Dropdown>
        <Menu.Label>Change to</Menu.Label>
        {options.map((choice) => (
          <Menu.Item key={choice} onClick={() => onChange(changed(node, choice))}>
            {label(choice)}
          </Menu.Item>
        ))}
        {slot === "bool" && node.kind !== "empty" && (
          <>
            <Menu.Divider />
            {["AND", "OR", "NOT"].map((op) => (
              <Menu.Item
                key={op}
                onClick={() =>
                  onChange({ kind: "operator", operator: op, args: op === "NOT" ? [node] : [node, EMPTY()] })
                }
              >
                Wrap in {op}
              </Menu.Item>
            ))}
          </>
        )}
        {node.kind !== "empty" && (
          <>
            <Menu.Divider />
            <Menu.Item color="red" onClick={() => onChange(EMPTY())}>
              Remove
            </Menu.Item>
          </>
        )}
      </Menu.Dropdown>
    </Menu>
  );
}

/** A name or literal edited in place; the change lands when the box loses focus or on Enter. */
function LeafInput({
  value,
  kind,
  width,
  onCommit,
}: {
  value: string;
  kind: string;
  width: number;
  onCommit: (v: string) => void;
}) {
  return (
    <TextInput
      key={value}
      size="xs"
      w={width}
      aria-label={kind}
      defaultValue={value}
      onBlur={(e) => {
        const next = e.currentTarget.value.trim();
        if (next !== value) onCommit(next);
      }}
      onKeyDown={(e) => {
        if (e.key === "Enter") e.currentTarget.blur();
      }}
    />
  );
}

function stepLabel(value: boolean | string): string {
  if (value === true || value === false) return String(value);
  return /^\d{4}-\d\d-\d\dT/.test(value) ? when(value) : value;
}

/** One block of a rule's tree, its operands nested inside; after an evaluation it shows the step it came from. */
export function Block({
  node,
  slot,
  onChange,
  steps,
}: {
  node: Node;
  slot: Slot;
  onChange: (node: Node) => void;
  steps: Steps | null;
}) {
  const value = steps && node.position ? steps.get(node.position) : undefined;
  const color = value === true ? "green" : value === false ? "red" : undefined;
  return (
    <Paper
      role="group"
      aria-label={`Block ${describe(node)}`}
      withBorder
      p={6}
      style={{
        borderStyle: node.kind === "empty" ? "dashed" : undefined,
        borderColor: color ? `var(--mantine-color-${color}-6)` : undefined,
        background: color ? `var(--mantine-color-${color}-light)` : undefined,
      }}
    >
      <Group gap={6} wrap="nowrap">
        {node.kind === "empty" ? (
          <Text c="dimmed">?</Text>
        ) : node.kind === "operator" ? (
          <Text fw={700}>{label(node.operator)}</Text>
        ) : node.kind === "number" || node.kind === "date" ? (
          <LeafInput
            value={node.value}
            kind={node.kind}
            width={node.kind === "date" ? 200 : 90}
            onCommit={(v) => onChange({ ...node, value: v })}
          />
        ) : (
          <LeafInput value={node.name} kind={node.kind} width={130} onCommit={(v) => onChange({ ...node, name: v })} />
        )}
        {value !== undefined && (
          <Badge color={color ?? "gray"} variant={color ? "filled" : "light"} tt="none">
            {stepLabel(value)}
          </Badge>
        )}
        <BlockMenu node={node} slot={slot} onChange={onChange} />
      </Group>
      {node.kind === "operator" && (
        <Stack gap={6} mt={6} pl="md">
          {node.args.map((arg, i) => (
            <Block
              key={i}
              node={arg}
              slot={QUANTIFIERS.includes(node.operator) ? "value" : "bool"}
              steps={steps}
              onChange={(replacement) =>
                onChange({ ...node, args: node.args.map((a, j) => (j === i ? replacement : a)) })
              }
            />
          ))}
        </Stack>
      )}
    </Paper>
  );
}
