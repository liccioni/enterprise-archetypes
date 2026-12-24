import { http, HttpResponse } from "msw";
import { describe, expect, it } from "vitest";
import { server } from "../test/server";
import { addAction, addCommunication, closeCase, endThread, getCase, listCases, recordOutcome } from "./cases";
import { ApiError } from "./client";
import { rolesOfType } from "./roles";
import type { NewCommunication } from "./types";

const communication: NewCommunication = {
  supplier: "r-customer",
  client: "r-rep",
  channel: "EMAIL",
  content: "Where is my order?",
  routing: { reason: "needs a manager", isEscalation: true },
};

describe("the cases client", () => {
  it("lists the cases a role raised", async () => {
    let seen = "";
    server.use(
      http.get("/api/cases", ({ request }) => {
        seen = new URL(request.url).search;
        return HttpResponse.json([]);
      }),
    );
    await listCases("r1");
    expect(seen).toBe("?raisedBy=r1");
    await listCases();
    expect(seen).toBe("");
  });

  it("encodes the topic of a communication and sends its body", async () => {
    let body: unknown;
    server.use(
      http.post("/api/cases/c1/threads/late%20delivery/communications", async ({ request }) => {
        body = await request.json();
        return HttpResponse.json({ id: "c1" });
      }),
    );
    await addCommunication("c1", "late delivery", communication);
    expect(body).toEqual(communication);
  });

  it("ends a thread with an empty body when none is given", async () => {
    let body: unknown;
    server.use(
      http.post("/api/cases/c1/threads/late%20delivery/end", async ({ request }) => {
        body = await request.json();
        return HttpResponse.json({ id: "c1" });
      }),
    );
    await endThread("c1", "late delivery");
    expect(body).toEqual({});
    await endThread("c1", "late delivery", { terminator: "p1" });
    expect(body).toEqual({ terminator: "p1" });
  });

  it("reaches the action, outcome, close and get endpoints", async () => {
    const seen: string[] = [];
    server.use(
      http.all("/api/cases/*", ({ request }) => {
        seen.push(`${request.method} ${new URL(request.url).pathname}`);
        return HttpResponse.json({ id: "c1" });
      }),
    );
    await getCase("c1");
    await addAction("c1", "m1", { description: "refund" });
    await recordOutcome("c1", "m1", 0, { description: "refunded" });
    await closeCase("c1");
    expect(seen).toEqual([
      "GET /api/cases/c1",
      "POST /api/cases/c1/communications/m1/actions",
      "POST /api/cases/c1/communications/m1/actions/0/outcomes",
      "POST /api/cases/c1/close",
    ]);
  });

  it("turns a 409 into an ApiError with its detail", async () => {
    server.use(
      http.post("/api/cases/c1/close", () =>
        HttpResponse.json({ title: "Conflict", status: 409, detail: "case is already closed" }, { status: 409 }),
      ),
    );
    const error = await closeCase("c1").catch((e: unknown) => e);
    expect(error).toBeInstanceOf(ApiError);
    expect((error as ApiError).status).toBe(409);
    expect((error as ApiError).detail).toBe("case is already closed");
  });

  it("looks roles up by encoded type", async () => {
    let seen = "";
    server.use(
      http.get("/api/roles", ({ request }) => {
        seen = new URL(request.url).search;
        return HttpResponse.json([]);
      }),
    );
    await rolesOfType("Customer service representative");
    expect(seen).toBe("?type=Customer+service+representative");
  });
});
