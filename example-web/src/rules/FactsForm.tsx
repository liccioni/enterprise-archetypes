import { Checkbox, Group, NativeSelect, Stack, Text, TextInput } from "@mantine/core";
import type { Fact } from "./ruleBlocks";
import { heldFact, type HeldFact } from "./usePlayground";

interface Props {
  facts: Fact[];
  held: Record<string, HeldFact>;
  onChange: (name: string, held: HeldFact) => void;
}

/** A box per fact the rules name: a checkbox for a proposition, a value and its kind (number or date) for a variable. */
export function FactsForm({ facts, held, onChange }: Props) {
  if (!facts.length) return <Text c="dimmed">The rules name no facts yet.</Text>;
  return (
    <Stack gap="xs">
      {facts.map((fact) => {
        const current = heldFact(held, fact);
        if (current.kind === "proposition") {
          return (
            <Checkbox
              key={fact.name}
              label={fact.name}
              checked={current.value === true}
              onChange={(e) => onChange(fact.name, { kind: "proposition", value: e.currentTarget.checked })}
            />
          );
        }
        return (
          <Group key={fact.name} gap="xs" align="flex-end">
            <TextInput
              label={fact.name}
              type={current.kind === "date" ? "datetime-local" : "text"}
              value={typeof current.value === "string" ? current.value : ""}
              onChange={(e) => onChange(fact.name, { kind: current.kind, value: e.currentTarget.value })}
              w={220}
            />
            <NativeSelect
              aria-label={`${fact.name} kind`}
              data={["number", "date"]}
              value={current.kind}
              onChange={(e) => onChange(fact.name, { kind: e.currentTarget.value as Fact["kind"], value: "" })}
            />
          </Group>
        );
      })}
    </Stack>
  );
}
