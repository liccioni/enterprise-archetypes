import { ActionIcon, Button, Group, NativeSelect, Stack, Text, TextInput } from "@mantine/core";
import { useForm } from "@mantine/form";
import { randomId } from "@mantine/hooks";
import { notifications } from "@mantine/notifications";
import { IconArrowRight, IconPlus, IconTrash } from "@tabler/icons-react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { ProblemAlert } from "../components/ProblemAlert";
import { RuleTextInput } from "../components/RuleTextInput";
import { defineRelationshipType, ruleErrors, ruleFromText } from "./api";

interface PairValues {
  /** Keeps each pair's inputs with it when an earlier one is removed. */
  key: string;
  client: string;
  supplier: string;
}

interface Values {
  name: string;
  description: string;
  allowed: PairValues[];
  requirements: string;
}

const blankIsAbsent = (value: string) => value.trim() || undefined;
const newPair = (): PairValues => ({ key: randomId(), client: "", supplier: "" });
const chosen = (v: string) => (v ? null : "Choose a role type");

/**
 * Defines a relationship type: the client → supplier role type pairs it may connect, and the rule checked when a
 * relationship is formed. The rule is read by the server's parser first, so a syntax error shows next to the field.
 */
export function RelationshipTypeForm({ roleTypes, onDone }: { roleTypes: string[]; onDone: () => void }) {
  const queryClient = useQueryClient();
  const form = useForm<Values>({
    initialValues: { name: "", description: "", allowed: [newPair()], requirements: "" },
    validate: {
      name: (v) => (v.trim() ? null : "Enter the name"),
      allowed: { client: chosen, supplier: chosen },
    },
  });
  const define = useMutation({
    mutationFn: async (values: Values) => {
      const requirements = ruleFromText(values.requirements, "requirements");
      const errors = await ruleErrors({ requirements });
      if (Object.keys(errors).length > 0) {
        form.setErrors(errors);
        return null;
      }
      return defineRelationshipType({
        name: values.name.trim(),
        description: blankIsAbsent(values.description),
        allowed: values.allowed.map(({ client, supplier }) => ({ client, supplier })),
        requirements,
      });
    },
    onSuccess: async (type) => {
      if (type === null) return;
      await queryClient.invalidateQueries({ queryKey: ["relationship-types"] });
      notifications.show({ message: `Defined ${type.name}`, color: "green" });
      form.reset();
      onDone();
    },
  });
  const options = [{ value: "", label: "Choose…" }, ...roleTypes.map((name) => ({ value: name, label: name }))];

  return (
    <form onSubmit={form.onSubmit((values) => define.mutate(values))}>
      <Stack>
        <TextInput label="Name" withAsterisk key={form.key("name")} {...form.getInputProps("name")} />
        <TextInput label="Description" key={form.key("description")} {...form.getInputProps("description")} />
        <Text fw={500} size="sm">
          Allowed pairs
        </Text>
        {form.getValues().allowed.map((pair, i) => (
          <Group key={pair.key} align="flex-start" wrap="nowrap">
            <NativeSelect
              aria-label={`Client ${i + 1}`}
              data={options}
              style={{ flex: 1 }}
              key={form.key(`allowed.${i}.client`)}
              {...form.getInputProps(`allowed.${i}.client`)}
            />
            <IconArrowRight size={18} style={{ marginTop: 8 }} />
            <NativeSelect
              aria-label={`Supplier ${i + 1}`}
              data={options}
              style={{ flex: 1 }}
              key={form.key(`allowed.${i}.supplier`)}
              {...form.getInputProps(`allowed.${i}.supplier`)}
            />
            <ActionIcon
              variant="default"
              mt={4}
              aria-label={`Remove pair ${i + 1}`}
              disabled={form.getValues().allowed.length === 1}
              onClick={() => form.removeListItem("allowed", i)}
            >
              <IconTrash size={16} />
            </ActionIcon>
          </Group>
        ))}
        <Group>
          <Button
            variant="default"
            size="xs"
            leftSection={<IconPlus size={14} />}
            onClick={() => form.insertListItem("allowed", newPair())}
          >
            Add pair
          </Button>
        </Group>
        <RuleTextInput
          label="Requirements"
          description="A rule checked when a relationship is formed, as name: condition"
          placeholder="e.g. adult: age >= 18"
          key={form.key("requirements")}
          {...form.getInputProps("requirements")}
        />
        <ProblemAlert error={define.error} />
        <Group justify="flex-end">
          <Button type="submit" loading={define.isPending}>
            Define relationship type
          </Button>
        </Group>
      </Stack>
    </form>
  );
}
