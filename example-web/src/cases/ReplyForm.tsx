import { Button, Group, Stack } from "@mantine/core";
import { useForm } from "@mantine/form";
import { addCommunication } from "../api/cases";
import type { CaseView, CommunicationView } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { blankMessage, MessageFields, messageValidators, type MessageValues } from "./MessageFields";
import { replyDefaults } from "./replyTree";
import { useCaseChange } from "./useCaseChange";

/** A reply to `communication`, from its client back to its supplier (see `replyDefaults`). */
export function ReplyForm({
  kase,
  topic,
  communication,
  onDone,
}: {
  kase: CaseView;
  topic: string;
  communication: CommunicationView;
  onDone: () => void;
}) {
  const { supplier, client, previous } = replyDefaults(communication, kase);
  const form = useForm<{ message: MessageValues }>({
    mode: "controlled",
    validateInputOnBlur: true,
    validateInputOnChange: true,
    initialValues: { message: { ...blankMessage, supplier, client } },
    validate: {
      message: {
        supplier: messageValidators.supplier,
        client: (v, values) => messageValidators.client(v, values.message),
        content: messageValidators.content,
      },
    },
  });
  const send = useCaseChange(
    kase.id,
    ({ message }: { message: MessageValues }) =>
      addCommunication(kase.id, topic, {
        supplier: message.supplier,
        client: message.client,
        channel: message.channel,
        content: message.content.trim(),
        previous,
      }),
    "Reply sent",
    onDone,
  );
  return (
    <form onSubmit={form.onSubmit((values) => send.mutate(values))}>
      <Stack>
        <MessageFields form={form} prefix="message" />
        <ProblemAlert error={send.error} />
        <Group>
          <Button type="submit" loading={send.isPending}>
            Send reply
          </Button>
          <Button variant="default" onClick={onDone}>
            Cancel
          </Button>
        </Group>
      </Stack>
    </form>
  );
}
