import { Button, Group, Stack, TextInput } from "@mantine/core";
import { useForm } from "@mantine/form";
import { recordOutcome } from "../api/cases";
import type { NewOutcome } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { useCaseChange } from "./useCaseChange";

interface Values {
  description: string;
  reason: string;
}

/** Records an outcome of the action at `index` on the communication `communicationId`. */
export function OutcomeForm({
  caseId,
  communicationId,
  index,
  onDone,
}: {
  caseId: string;
  communicationId: string;
  index: number;
  onDone: () => void;
}) {
  const form = useForm<Values>({
    mode: "controlled",
    validateInputOnBlur: true,
    validateInputOnChange: true,
    initialValues: { description: "", reason: "" },
    validate: { description: (v) => (v.trim() ? null : "Say what came of it") },
  });
  const record = useCaseChange(
    caseId,
    ({ description, reason }: Values) => {
      const request: NewOutcome = { description: description.trim() };
      if (reason.trim()) request.reason = reason.trim();
      return recordOutcome(caseId, communicationId, index, request);
    },
    "Outcome recorded",
    onDone,
  );
  return (
    <form onSubmit={form.onSubmit((values) => record.mutate(values))}>
      <Stack>
        <TextInput label="Outcome" {...form.getInputProps("description")} />
        <TextInput label="Reason" {...form.getInputProps("reason")} />
        <ProblemAlert error={record.error} />
        <Group>
          <Button type="submit" loading={record.isPending}>
            Save outcome
          </Button>
          <Button variant="default" onClick={onDone}>
            Cancel
          </Button>
        </Group>
      </Stack>
    </form>
  );
}
