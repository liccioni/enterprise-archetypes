import { Badge, Box, Button, Group, Paper, Stack, Text } from "@mantine/core";
import { useState } from "react";
import type { ActionView, CaseView, SignatureView } from "../api/types";
import { when, words } from "../lib/format";
import { ActionForm } from "./ActionForm";
import { OutcomeForm } from "./OutcomeForm";
import { ReplyForm } from "./ReplyForm";
import type { ReplyNode } from "./replyTree";
import { RouteForm } from "./RouteForm";

/** Which form is open under a communication: a reply, a routing, a new action, or an outcome of action n. */
type Open = "reply" | "route" | "action" | number | null;

/** A signature as "name when (reason)". */
const signed = (s: SignatureView) => `${s.partyName} ${when(s.when)}${s.reason ? ` (${s.reason})` : ""}`;

function Action({ action, onRecord }: { action: ActionView; onRecord?: () => void }) {
  return (
    <Paper withBorder p="xs" data-action>
      <Group gap="xs">
        <Text fw={500}>{action.description}</Text>
        <Badge variant="light">{words(action.status)}</Badge>
      </Group>
      {action.reason && (
        <Text size="sm" c="dimmed">
          {action.reason}
        </Text>
      )}
      <Text size="sm" c="dimmed">
        From {when(action.start)} to {action.end ? when(action.end) : "…"}
      </Text>
      {action.initiator && (
        <Text size="sm" c="dimmed">
          Started by {signed(action.initiator)}
        </Text>
      )}
      {action.approvers.length > 0 && (
        <Text size="sm" c="dimmed">
          Approved by {action.approvers.map(signed).join(", ")}
        </Text>
      )}
      {action.possibleOutcomes.length > 0 && (
        <Text size="sm" c="dimmed">
          Possible outcomes: {action.possibleOutcomes.map((o) => o.description).join(", ")}
        </Text>
      )}
      {action.actualOutcomes.map((o, i) => (
        <Text key={i} size="sm">
          Outcome: {o.description}
          {o.reason ? ` (${o.reason})` : ""}
        </Text>
      ))}
      {onRecord && (
        <Button size="compact-xs" variant="subtle" mt="xs" onClick={onRecord}>
          Record outcome
        </Button>
      )}
    </Paper>
  );
}

/** One communication of a thread: who said what to whom, its routing and actions, then its replies inside it. */
export function CommunicationNode({
  kase,
  topic,
  node,
  editable,
}: {
  kase: CaseView;
  topic: string;
  node: ReplyNode;
  /** Whether the case and thread still take changes. */
  editable: boolean;
}) {
  const c = node.communication;
  const [open, setOpen] = useState<Open>(null);
  const close = () => setOpen(null);
  const toggle = (which: Exclude<Open, null>) => setOpen(open === which ? null : which);

  return (
    <Paper component="article" withBorder p="sm">
      <Stack gap="xs">
        <Group gap="xs">
          <Text fw={500}>
            {c.supplier.partyName} to {c.client.partyName}
          </Text>
          <Text size="sm" c="dimmed">
            {c.dateSent ? `sent ${when(c.dateSent)}` : `received ${when(c.dateReceived)}`}
          </Text>
          {c.routing && (
            <Badge color={c.routing.isEscalation ? "red" : "blue"}>
              {c.routing.isEscalation ? "Escalated" : "Routed"}
            </Badge>
          )}
        </Group>
        <Text size="sm" c="dimmed">
          {c.from} → {c.to} · {c.supplier.type} to {c.client.type}
          {c.participants.length > 0 ? ` · with ${c.participants.map((p) => p.partyName).join(", ")}` : ""}
          {c.initiatedByCustomerSide ? " · started by the customer side" : " · started by a representative"}
        </Text>
        {c.routing && <Text size="sm">Why: {c.routing.reason}</Text>}
        <Text>{c.content}</Text>
        {c.outcome && (
          <Text size="sm" c="dimmed">
            Outcome: {c.outcome}
          </Text>
        )}
        {c.actions.map((action, i) => (
          <Action
            key={i}
            action={action}
            onRecord={editable && action.status !== "CLOSED" ? () => toggle(i) : undefined}
          />
        ))}
        {editable && (
          <Group gap="xs">
            <Button size="compact-sm" variant="default" onClick={() => toggle("reply")}>
              Reply
            </Button>
            <Button size="compact-sm" variant="default" onClick={() => toggle("route")}>
              Route
            </Button>
            <Button size="compact-sm" variant="default" onClick={() => toggle("action")}>
              Add action
            </Button>
          </Group>
        )}
        {editable && open === "reply" && <ReplyForm kase={kase} topic={topic} communication={c} onDone={close} />}
        {editable && open === "route" && <RouteForm caseId={kase.id} topic={topic} communication={c} onDone={close} />}
        {editable && open === "action" && <ActionForm caseId={kase.id} communicationId={c.id} onDone={close} />}
        {editable && typeof open === "number" && (
          <OutcomeForm caseId={kase.id} communicationId={c.id} index={open} onDone={close} />
        )}
        {node.replies.length > 0 && (
          <Box pl="lg" style={{ borderLeft: "2px solid var(--mantine-color-default-border)" }}>
            <Stack gap="xs">
              {node.replies.map((reply) => (
                <CommunicationNode
                  key={reply.communication.id}
                  kase={kase}
                  topic={topic}
                  node={reply}
                  editable={editable}
                />
              ))}
            </Stack>
          </Box>
        )}
      </Stack>
    </Paper>
  );
}
