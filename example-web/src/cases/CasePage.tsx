import { Anchor, Badge, Button, Card, Modal, Skeleton, Text } from "@mantine/core";
import { useDisclosure } from "@mantine/hooks";
import { IconPlus } from "@tabler/icons-react";
import { useQuery } from "@tanstack/react-query";
import { Link, useParams } from "react-router";
import { closeCase, getCase } from "../api/cases";
import { ApiError } from "../api/client";
import type { RoleRef } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { when } from "../lib/format";
import { NewThreadForm } from "./NewThreadForm";
import { ThreadCard } from "./ThreadCard";
import { useCaseChange } from "./useCaseChange";
import { PageHeader } from "../layout/PageHeader";

function Fact({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <Text>
      <Text span fw={500}>
        {label}
      </Text>{" "}
      {children}
    </Text>
  );
}

const party = (role: RoleRef) => (
  <Anchor component={Link} to={`/parties/${role.partyId}`}>
    {role.partyName}
  </Anchor>
);

/** One customer service case: who raised and manages it, its threads of communications, and closing it. */
export function CasePage() {
  const { id = "" } = useParams();
  const [opened, { open, close }] = useDisclosure(false);
  const kase = useQuery({ queryKey: ["case", id], queryFn: () => getCase(id) });
  const closing = useCaseChange(id, () => closeCase(id), "Case closed");

  if (kase.error instanceof ApiError && kase.error.status === 404) return <Text c="dimmed">No case {id}</Text>;
  if (kase.error) return <ProblemAlert error={kase.error} />;
  if (!kase.data) return <Skeleton height={160} />;
  const k = kase.data;

  return (
    <>
      <PageHeader
        title={k.title}
        badges={
          <>
            <Badge color={k.open ? "green" : "gray"}>{k.open ? "Open" : "Closed"}</Badge>
            <Badge variant="light">{k.priority} priority</Badge>
          </>
        }
        actions={
          k.open && (
            <>
              <Button leftSection={<IconPlus size={16} />} onClick={open}>
                New thread
              </Button>
              <Button variant="default" loading={closing.isPending} onClick={() => closing.mutate(undefined)}>
                Close case
              </Button>
            </>
          )
        }
      />
      <ProblemAlert error={closing.error} />
      <Card withBorder mb="md">
        <Text mb="xs">{k.briefDescription}</Text>
        <Fact label="Raised by">
          {party(k.raisedBy)} ({k.raisedBy.type})
        </Fact>
        <Fact label="Managed by">
          {party(k.caseManager)} ({k.caseManager.type})
        </Fact>
        <Fact label="Opened">{when(k.start)}</Fact>
        {k.end && <Fact label="Closed on">{when(k.end)}</Fact>}
      </Card>
      {k.threads.map((thread) => (
        <ThreadCard key={thread.topicName} kase={k} thread={thread} />
      ))}
      <Modal opened={opened} onClose={close} title="New thread">
        <NewThreadForm kase={k} onDone={close} />
      </Modal>
    </>
  );
}
