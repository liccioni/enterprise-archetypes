import { Badge, Button, Card, Group, Stack, Text, Title } from "@mantine/core";
import { endThread } from "../api/cases";
import type { CaseView, ThreadView } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { when } from "../lib/format";
import { CommunicationNode } from "./CommunicationNode";
import { replyTree } from "./replyTree";
import { useCaseChange } from "./useCaseChange";

/** One thread of a case: its topic, its communications as reply trees, and ending it. */
export function ThreadCard({ kase, thread }: { kase: CaseView; thread: ThreadView }) {
  const end = useCaseChange(kase.id, () => endThread(kase.id, thread.topicName), `Ended ${thread.topicName}`);
  const editable = kase.open && thread.open;
  return (
    <Card withBorder mb="md" component="section" aria-label={thread.topicName}>
      <Group justify="space-between" mb="xs">
        <Group gap="xs">
          <Title order={3}>{thread.topicName}</Title>
          {!thread.open && <Badge color="gray">Ended</Badge>}
        </Group>
        {editable && (
          <Button size="xs" variant="default" loading={end.isPending} onClick={() => end.mutate(undefined)}>
            End thread
          </Button>
        )}
      </Group>
      <Text>{thread.briefDescription}</Text>
      <Text size="sm" c="dimmed" mb="sm">
        Started {when(thread.start)}
        {thread.end ? `, ended ${when(thread.end)}` : ""}
        {thread.terminator
          ? ` by ${thread.terminator.partyName} ${when(thread.terminator.when)}${thread.terminator.reason ? ` (${thread.terminator.reason})` : ""}`
          : ""}
      </Text>
      <ProblemAlert error={end.error} />
      <Stack gap="xs">
        {replyTree(thread.communications).map((node) => (
          <CommunicationNode
            key={node.communication.id}
            kase={kase}
            topic={thread.topicName}
            node={node}
            editable={editable}
          />
        ))}
      </Stack>
    </Card>
  );
}
