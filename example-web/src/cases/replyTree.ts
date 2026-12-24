import type { CaseView, CommunicationView } from "../api/types";

/** A communication with the replies to it, in the thread's order. */
export interface ReplyNode {
  communication: CommunicationView;
  replies: ReplyNode[];
}

/**
 * A thread's communications as reply trees. The roots are those that reply to nothing, or to something outside
 * the thread; each reply sits under the communication it answers. The list's order is kept at every level.
 */
export function replyTree(communications: CommunicationView[]): ReplyNode[] {
  const nodes = new Map(communications.map((c) => [c.id, { communication: c, replies: [] as ReplyNode[] }]));
  const roots: ReplyNode[] = [];
  for (const c of communications) {
    const node = nodes.get(c.id)!;
    const parent = c.previous ? nodes.get(c.previous) : undefined;
    if (parent && parent !== node) parent.replies.push(node);
    else roots.push(node);
  }
  return roots;
}

/**
 * Who a reply to `c` is from and to: the other way round from `c`. A routing handed the case to its client, so
 * the reply to it is that client answering the customer who raised the case.
 */
export function replyDefaults(
  c: CommunicationView,
  kase: CaseView,
): { supplier: string; client: string; previous: string } {
  return c.routing
    ? { supplier: c.client.id, client: kase.raisedBy.id, previous: c.id }
    : { supplier: c.client.id, client: c.supplier.id, previous: c.id };
}
