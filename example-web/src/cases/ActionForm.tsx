import { Button, Group, Stack, TextInput } from "@mantine/core";
import { useForm } from "@mantine/form";
import { addAction } from "../api/cases";
import type { NewAction } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { useCaseChange } from "./useCaseChange";

interface Values {
  description: string;
  reason: string;
}

/** Adds an action to the communication `communicationId`. */
export function ActionForm({
  caseId,
  communicationId,
  onDone,
}: {
  caseId: string;
  communicationId: string;
  onDone: () => void;
}) {
  const form = useForm<Values>({
    mode: "controlled",
    validateInputOnBlur: true,
    validateInputOnChange: true,
    initialValues: { description: "", reason: "" },
    validate: { description: (v) => (v.trim() ? null : "Say what is to be done") },
  });
  const add = useCaseChange(
    caseId,
    ({ description, reason }: Values) => {
      const request: NewAction = { description: description.trim() };
      if (reason.trim()) request.reason = reason.trim();
      return addAction(caseId, communicationId, request);
    },
    "Action added",
    onDone,
  );
  return (
    <form onSubmit={form.onSubmit((values) => add.mutate(values))}>
      <Stack>
        <TextInput label="Description" {...form.getInputProps("description")} />
        <TextInput label="Reason" {...form.getInputProps("reason")} />
        <ProblemAlert error={add.error} />
        <Group>
          <Button type="submit" loading={add.isPending}>
            Save action
          </Button>
          <Button variant="default" onClick={onDone}>
            Cancel
          </Button>
        </Group>
      </Stack>
    </form>
  );
}
