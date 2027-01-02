import { ActionIcon, Button, Checkbox, Group, Stack, Switch, Text, TextInput } from "@mantine/core";
import { useForm } from "@mantine/form";
import { randomId } from "@mantine/hooks";
import { notifications } from "@mantine/notifications";
import { IconPlus, IconTrash } from "@tabler/icons-react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { ProblemAlert } from "../components/ProblemAlert";
import { RuleTextInput } from "../components/RuleTextInput";
import { defineRoleType, ruleErrors, ruleFromText, type NewResponsibility, type PartyKind } from "./api";

interface ResponsibilityValues {
  /** Keeps each item's inputs with it when an earlier one is removed. */
  key: string;
  name: string;
  description: string;
  mandatory: boolean;
  conditions: string;
  requirements: string;
}

interface Values {
  name: string;
  description: string;
  playedBy: string[];
  requirements: string;
  responsibilities: ResponsibilityValues[];
}

const blankIsAbsent = (value: string) => value.trim() || undefined;

const newResponsibility = (): ResponsibilityValues => ({
  key: randomId(),
  name: "",
  description: "",
  mandatory: true,
  conditions: "",
  requirements: "",
});

/** Each rule the form holds, by the path of the field it is written in. */
function rulesOf(values: Values) {
  const rules: Record<string, ReturnType<typeof ruleFromText>> = {
    requirements: ruleFromText(values.requirements, "requirements"),
  };
  values.responsibilities.forEach((r, i) => {
    rules[`responsibilities.${i}.conditions`] = ruleFromText(r.conditions, "conditions");
    rules[`responsibilities.${i}.requirements`] = ruleFromText(r.requirements, "requirements");
  });
  return rules;
}

function responsibilitiesOf(values: Values, mandatory: boolean): NewResponsibility[] {
  return values.responsibilities
    .filter((r) => r.mandatory === mandatory)
    .map((r) => ({
      name: r.name.trim(),
      description: blankIsAbsent(r.description),
      conditions: ruleFromText(r.conditions, "conditions"),
      requirements: ruleFromText(r.requirements, "requirements"),
    }));
}

/**
 * Defines a role type: who may play it, the rule a party must meet to play it, and its responsibilities. Each rule is
 * read by the server's parser first, so a syntax error shows next to its field and the form keeps what was typed.
 */
export function RoleTypeForm({ onDone }: { onDone: () => void }) {
  const queryClient = useQueryClient();
  const form = useForm<Values>({
    initialValues: { name: "", description: "", playedBy: ["PERSON"], requirements: "", responsibilities: [] },
    validate: {
      name: (v) => (v.trim() ? null : "Enter the name"),
      playedBy: (v) => (v.length > 0 ? null : "Choose who may play it"),
      responsibilities: { name: (v) => (v.trim() ? null : "Enter the responsibility's name") },
    },
  });
  const define = useMutation({
    mutationFn: async (values: Values) => {
      const errors = await ruleErrors(rulesOf(values));
      if (Object.keys(errors).length > 0) {
        form.setErrors(errors);
        return null;
      }
      return defineRoleType({
        name: values.name.trim(),
        description: blankIsAbsent(values.description),
        playedBy: values.playedBy as PartyKind[],
        requirements: ruleFromText(values.requirements, "requirements"),
        mandatory: responsibilitiesOf(values, true),
        optional: responsibilitiesOf(values, false),
      });
    },
    onSuccess: async (type) => {
      if (type === null) return;
      await queryClient.invalidateQueries({ queryKey: ["role-types"] });
      notifications.show({ message: `Defined ${type.name}`, color: "green" });
      form.reset();
      onDone();
    },
  });

  return (
    <form onSubmit={form.onSubmit((values) => define.mutate(values))}>
      <Stack>
        <TextInput label="Name" withAsterisk key={form.key("name")} {...form.getInputProps("name")} />
        <TextInput label="Description" key={form.key("description")} {...form.getInputProps("description")} />
        <Checkbox.Group label="Played by" key={form.key("playedBy")} {...form.getInputProps("playedBy")}>
          <Group mt={4}>
            <Checkbox value="PERSON" label="A person" />
            <Checkbox value="ORGANIZATION" label="An organization" />
          </Group>
        </Checkbox.Group>
        <RuleTextInput
          label="Requirements"
          description="A rule the party's capabilities must meet, as name: condition"
          placeholder="e.g. adult: age >= 18"
          key={form.key("requirements")}
          {...form.getInputProps("requirements")}
        />
        <Text fw={500} size="sm">
          Responsibilities
        </Text>
        {form.getValues().responsibilities.map((item, i) => (
          <Stack key={item.key} gap="xs" p="sm" style={{ border: "1px solid var(--mantine-color-default-border)" }}>
            <Group align="flex-end">
              <TextInput
                label="Responsibility"
                withAsterisk
                style={{ flex: 1 }}
                key={form.key(`responsibilities.${i}.name`)}
                {...form.getInputProps(`responsibilities.${i}.name`)}
              />
              <Switch
                label="Mandatory"
                mb={6}
                key={form.key(`responsibilities.${i}.mandatory`)}
                {...form.getInputProps(`responsibilities.${i}.mandatory`, { type: "checkbox" })}
              />
              <ActionIcon
                variant="default"
                mb={4}
                aria-label={`Remove responsibility ${i + 1}`}
                onClick={() => form.removeListItem("responsibilities", i)}
              >
                <IconTrash size={16} />
              </ActionIcon>
            </Group>
            <TextInput
              label="Description"
              key={form.key(`responsibilities.${i}.description`)}
              {...form.getInputProps(`responsibilities.${i}.description`)}
            />
            <RuleTextInput
              label="Conditions of satisfaction"
              placeholder="e.g. on time: timesheetsLate = 0"
              key={form.key(`responsibilities.${i}.conditions`)}
              {...form.getInputProps(`responsibilities.${i}.conditions`)}
            />
            <RuleTextInput
              label="Requirements"
              placeholder="e.g. senior: seniority >= 3"
              key={form.key(`responsibilities.${i}.requirements`)}
              {...form.getInputProps(`responsibilities.${i}.requirements`)}
            />
          </Stack>
        ))}
        <Group>
          <Button
            variant="default"
            size="xs"
            leftSection={<IconPlus size={14} />}
            onClick={() => form.insertListItem("responsibilities", newResponsibility())}
          >
            Add responsibility
          </Button>
        </Group>
        <ProblemAlert error={define.error} />
        <Group justify="flex-end">
          <Button type="submit" loading={define.isPending}>
            Define role type
          </Button>
        </Group>
      </Stack>
    </form>
  );
}
