import { Button, Card, Group, Text, Textarea, Title } from "@mantine/core";
import { useState } from "react";
import { sendOrderEvent } from "../api/orders";
import type { OrderView } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { useOrderChange } from "./useOrderChange";

/** The order's terms and conditions (§9.16): editable while the order is open, emptied to remove them. */
export function TermsEditor({ order }: { order: OrderView }) {
  const [terms, setTerms] = useState(order.termsAndConditions ?? "");
  const change = useOrderChange(
    order.id,
    (text: string) => sendOrderEvent(order.id, { type: "AMEND_TERMS", ...(text ? { terms: text } : {}) }),
    (text) => (text ? "Terms saved" : "Terms removed"),
  );
  const open = order.status === "OPEN";
  if (!open && !order.termsAndConditions) return null;

  return (
    <Card withBorder mb="md">
      <Title order={3} mb="sm">
        Terms
      </Title>
      {open ? (
        <>
          <Textarea
            label="Terms and conditions"
            autosize
            minRows={2}
            value={terms}
            onChange={(e) => setTerms(e.currentTarget.value)}
          />
          <Group mt="sm">
            <Button
              variant="default"
              loading={change.isPending}
              disabled={terms.trim() === (order.termsAndConditions ?? "")}
              onClick={() => change.mutate(terms.trim())}
            >
              Save terms
            </Button>
          </Group>
        </>
      ) : (
        <Text>{order.termsAndConditions}</Text>
      )}
      <ProblemAlert error={change.error} />
    </Card>
  );
}
