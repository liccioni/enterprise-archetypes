import { Button, Group, Stack, Switch, TextInput } from "@mantine/core";
import { useForm } from "@mantine/form";
import { addCommunication } from "../api/cases";
import type { CommunicationView } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { blankMessage, MessageFields, messageValidators, REPRESENTATIVE, type MessageValues } from "./MessageFields";
import { useCaseChange } from "./useCaseChange";

interface Values {
  message: MessageValues;
  reason: string;
  isEscalation: boolean;
}

/** Hands `communication` on to someone else, by default from whoever received it; optionally as an escalation. */
export function RouteForm({
  caseId,
  topic,
  communication,
  onDone,
}: {
  caseId: string;
  topic: string;
  communication: CommunicationView;
  onDone: () => void;
}) {
  // Whoever received it, else whoever sent it, if a representative; the routing goes on from there.
  const from = [communication.client, communication.supplier].find((r) => r.type === REPRESENTATIVE);
  const form = useForm<Values>({
    mode: "controlled",
    validateInputOnBlur: true,
    validateInputOnChange: true,
    initialValues: {
      message: { ...blankMessage, supplier: from?.id ?? "" },
      reason: "",
      isEscalation: false,
    },
    validate: {
      message: {
        supplier: messageValidators.supplier,
        client: (v, values) => messageValidators.client(v, values.message),
        content: messageValidators.content,
      },
      reason: (v) => (v.trim() ? null : "Say why it is routed"),
    },
  });
  const route = useCaseChange(
    caseId,
    ({ message, reason, isEscalation }: Values) =>
      addCommunication(caseId, topic, {
        supplier: message.supplier,
        client: message.client,
        channel: message.channel,
        content: message.content.trim(),
        previous: communication.id,
        routing: { reason: reason.trim(), isEscalation },
      }),
    "Routed",
    onDone,
  );
  return (
    <form onSubmit={form.onSubmit((values) => route.mutate(values))}>
      <Stack>
        <MessageFields form={form} prefix="message" roleTypes={[REPRESENTATIVE]} />
        <TextInput label="Reason" {...form.getInputProps("reason")} />
        <Switch label="Escalation" {...form.getInputProps("isEscalation", { type: "checkbox" })} />
        <ProblemAlert error={route.error} />
        <Group>
          <Button type="submit" loading={route.isPending}>
            Send routing
          </Button>
          <Button variant="default" onClick={onDone}>
            Cancel
          </Button>
        </Group>
      </Stack>
    </form>
  );
}
