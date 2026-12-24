import { describe, expect, it } from "vitest";
import type { CaseView, CommunicationView, RoleRef } from "../api/types";
import { replyDefaults, replyTree } from "./replyTree";

const role = (id: string, partyName: string, type = "Customer"): RoleRef => ({
  id,
  type,
  partyId: `p-${id}`,
  partyName,
});
const bob = role("r-bob", "Bob Barker");
const alice = role("r-alice", "Alice Adams", "Customer service representative");
const carol = role("r-carol", "Carol Clark", "Customer service representative");

const communication = (
  id: string,
  previous: string | null,
  more: Partial<CommunicationView> = {},
): CommunicationView => ({
  id,
  supplier: bob,
  client: alice,
  participants: [],
  from: "bob@example.org",
  to: "alice@example.org",
  dateSent: null,
  dateReceived: "2026-01-02T10:00:00Z",
  initiatedByCustomerSide: true,
  content: `message ${id}`,
  outcome: null,
  previous,
  routing: null,
  actions: [],
  ...more,
});

const kase: CaseView = {
  id: "c1",
  title: "Late widgets",
  briefDescription: "They came late",
  priority: "high",
  raisedBy: bob,
  caseManager: alice,
  open: true,
  start: "2026-01-02T10:00:00Z",
  end: null,
  threads: [],
};

const ids = (nodes: ReturnType<typeof replyTree>): unknown =>
  nodes.map((n) => (n.replies.length ? { [n.communication.id]: ids(n.replies) } : n.communication.id));

describe("replyTree", () => {
  it("nests a flat list by its previous links", () => {
    const list = [communication("a", null), communication("b", "a"), communication("c", "b"), communication("d", "a")];
    expect(ids(replyTree(list))).toEqual([{ a: [{ b: ["c"] }, "d"] }]);
  });

  it("makes a communication whose previous is in another thread a root", () => {
    const list = [communication("a", null), communication("x", "elsewhere"), communication("b", "x")];
    expect(ids(replyTree(list))).toEqual(["a", { x: ["b"] }]);
  });

  it("keeps the list's order among roots and among replies", () => {
    const list = [
      communication("z", null),
      communication("y", "z"),
      communication("a", null),
      communication("m", "z"),
      communication("b", "z"),
    ];
    expect(ids(replyTree(list))).toEqual([{ z: ["y", "m", "b"] }, "a"]);
  });

  it("is empty for no communications", () => {
    expect(replyTree([])).toEqual([]);
  });
});

describe("replyDefaults", () => {
  it("swaps supplier and client for a normal message", () => {
    expect(replyDefaults(communication("a", null), kase)).toEqual({
      supplier: "r-alice",
      client: "r-bob",
      previous: "a",
    });
  });

  it("replyToARoutingGoesToTheCustomer", () => {
    const routing = communication("r", "a", {
      supplier: alice,
      client: carol,
      routing: { reason: "Needs a specialist", isEscalation: true },
    });
    expect(replyDefaults(routing, kase)).toEqual({ supplier: "r-carol", client: "r-bob", previous: "r" });
  });
});
