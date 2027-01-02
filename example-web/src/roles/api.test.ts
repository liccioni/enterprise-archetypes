import { http, HttpResponse } from "msw";
import { describe, expect, it } from "vitest";
import { ApiError } from "../api/client";
import { server } from "../test/server";
import { blankIsAbsent, ruleErrors, ruleFromText } from "./api";

describe("ruleFromText", () => {
  it("reads name: condition", () => {
    expect(ruleFromText(" adult: age >= 18 ", "requirements")).toEqual({ name: "adult", condition: "age >= 18" });
  });

  it("names a rule written without a name after the field", () => {
    expect(ruleFromText("age >= 18", "requirements")).toEqual({ name: "requirements", condition: "age >= 18" });
  });

  it("is undefined for blank text", () => {
    expect(ruleFromText("   ", "requirements")).toBeUndefined();
  });

  it("reads several rules separated by '; ', as the tables show them, as one rule they must all meet", () => {
    expect(ruleFromText("adult: age >= 18; licensed: hasLicence", "requirements")).toEqual({
      name: "adult and licensed",
      condition: "(age >= 18) AND (hasLicence)",
    });
  });

  it("names each unnamed rule of several after the field, and skips empty ones", () => {
    expect(ruleFromText("age >= 18; ; licensed: hasLicence; ", "requirements")).toEqual({
      name: "requirements and licensed",
      condition: "(age >= 18) AND (hasLicence)",
    });
  });
});

describe("blankIsAbsent", () => {
  it("trims text and makes blank text absent", () => {
    expect(blankIsAbsent("  Works here ")).toBe("Works here");
    expect(blankIsAbsent("   ")).toBeUndefined();
  });
});

describe("ruleErrors", () => {
  it("gives each field whose rule doesn't parse the parser's message, and skips blank ones", async () => {
    const parsed: unknown[] = [];
    server.use(
      http.post("/api/rules/parse", async ({ request }) => {
        const body = (await request.json()) as { condition: string };
        parsed.push(body);
        return body.condition.includes(">=")
          ? HttpResponse.json({ name: "ok", terms: [] })
          : HttpResponse.json(
              { title: "Bad Request", detail: "§12.16 expected a comparison at column 5", column: 5 },
              { status: 400 },
            );
      }),
    );
    const errors = await ruleErrors({
      good: { name: "adult", condition: "age >= 18" },
      bad: { name: "broken", condition: "age 18" },
      blank: undefined,
    });
    expect(errors).toEqual({ bad: "§12.16 expected a comparison at column 5" });
    expect(parsed).toHaveLength(2);
  });

  it("throws what isn't a syntax error", async () => {
    server.use(http.post("/api/rules/parse", () => HttpResponse.json({ title: "Oops" }, { status: 500 })));
    await expect(ruleErrors({ x: { name: "x", condition: "a" } })).rejects.toBeInstanceOf(ApiError);
  });
});
