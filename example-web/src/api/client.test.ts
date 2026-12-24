import { http, HttpResponse } from "msw";
import { describe, expect, it } from "vitest";
import { server } from "../test/server";
import { ApiError, send } from "./client";
import { listParties } from "./parties";

async function failure(promise: Promise<unknown>): Promise<ApiError> {
  try {
    await promise;
  } catch (error) {
    expect(error).toBeInstanceOf(ApiError);
    return error as ApiError;
  }
  throw new Error("expected the call to fail");
}

describe("the API client", () => {
  it("turns a ProblemDetail into an ApiError", async () => {
    server.use(
      http.post("/api/orders/o1/events", () =>
        HttpResponse.json({ title: "Conflict", status: 409, detail: "order is closed" }, { status: 409 }),
      ),
    );
    const error = await failure(send("POST", "/api/orders/o1/events", { type: "OPEN" }));
    expect(error.status).toBe(409);
    expect(error.detail).toBe("order is closed");
    expect(error.message).toBe("order is closed");
  });

  it("carries the fact a 422 names", async () => {
    server.use(
      http.post("/api/rules/evaluate", () =>
        HttpResponse.json({ status: 422, detail: "no fact isMember", fact: "isMember" }, { status: 422 }),
      ),
    );
    const error = await failure(send("POST", "/api/rules/evaluate", {}));
    expect(error.fact).toBe("isMember");
  });

  it("carries the column a 400 names", async () => {
    server.use(
      http.post("/api/rules/parse", () =>
        HttpResponse.json({ status: 400, detail: "unexpected )", column: 7 }, { status: 400 }),
      ),
    );
    const error = await failure(send("POST", "/api/rules/parse", {}));
    expect(error.column).toBe(7);
  });

  it("falls back to the status line when the body is not JSON", async () => {
    server.use(
      http.get(
        "/api/parties",
        () => new HttpResponse("<html>bad gateway</html>", { status: 502, statusText: "Bad Gateway" }),
      ),
    );
    const error = await failure(listParties());
    expect(error.status).toBe(502);
    expect(error.message).toBe("502 Bad Gateway");
  });

  it("answers undefined for 204", async () => {
    server.use(http.delete("/api/rule-sets/r1", () => new HttpResponse(null, { status: 204 })));
    expect(await send("DELETE", "/api/rule-sets/r1")).toBeUndefined();
  });

  it("sends the search text as q", async () => {
    let seen = "";
    server.use(
      http.get("/api/parties", ({ request }) => {
        seen = new URL(request.url).pathname + new URL(request.url).search;
        return HttpResponse.json([]);
      }),
    );
    await listParties("ac");
    expect(seen).toBe("/api/parties?q=ac");
  });
});
