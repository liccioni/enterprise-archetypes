import { Button, Stack, TextInput, Textarea } from "@mantine/core";
import { useForm } from "@mantine/form";
import { startThread } from "../api/cases";
import type { CaseView } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { blankMessage, MessageFields, messageValidators, topicValidator, type MessageValues } from "./MessageFields";
import { useCaseChange } from "./useCaseChange";

interface Values {
  topicName: string;
  briefDescription: string;
  first: MessageValues;
}

const required = (message: string) => (v: string) => (v.trim() ? null : message);

/** Starts another thread on the case, its first message from the customer to the case manager by default. */
export function NewThreadForm({ kase, onDone }: { kase: CaseView; onDone: () => void }) {
  const form = useForm<Values>({
    mode: "controlled",
    validateInputOnBlur: true,
    validateInputOnChange: true,
    initialValues: {
      topicName: "",
      briefDescription: "",
      first: { ...blankMessage, supplier: kase.raisedBy.id, client: kase.caseManager.id },
    },
    validate: {
      topicName: topicValidator("Enter the thread's topic"),
      briefDescription: required("Describe the topic"),
      first: {
        supplier: messageValidators.supplier,
        client: (v, values) => messageValidators.client(v, values.first),
        content: messageValidators.content,
      },
    },
  });
  const start = useCaseChange(
    kase.id,
    (values: Values) =>
      startThread(kase.id, {
        topicName: values.topicName.trim(),
        briefDescription: values.briefDescription.trim(),
        first: {
          supplier: values.first.supplier,
          client: values.first.client,
          channel: values.first.channel,
          content: values.first.content.trim(),
        },
      }),
    "Thread started",
    onDone,
  );
  return (
    <form onSubmit={form.onSubmit((values) => start.mutate(values))}>
      <Stack>
        <TextInput label="Topic" {...form.getInputProps("topicName")} />
        <Textarea label="Topic description" autosize minRows={2} {...form.getInputProps("briefDescription")} />
        <MessageFields form={form} prefix="first" />
        <ProblemAlert error={start.error} />
        <Button type="submit" loading={start.isPending}>
          Start thread
        </Button>
      </Stack>
    </form>
  );
}
