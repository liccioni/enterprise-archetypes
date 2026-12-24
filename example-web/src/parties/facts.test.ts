import { describe, expect, it } from "vitest";
import { factsText, parseFacts } from "./facts";

describe("facts", () => {
  it("parses numbers, booleans and text", () => {
    expect(parseFacts("age=34, member=true, city=Leeds")).toEqual({ age: 34, member: true, city: "Leeds" });
  });

  it("round-trips", () => {
    const text = "age=34, member=true, city=Leeds";
    expect(factsText(parseFacts(text))).toBe(text);
  });

  it("keeps dates as text and false as a boolean", () => {
    expect(parseFacts("hired=2026-01-01T00:00:00Z, driver=false, delta=-1.5")).toEqual({
      hired: "2026-01-01T00:00:00Z",
      driver: false,
      delta: -1.5,
    });
  });

  it("is empty for blank text", () => {
    expect(parseFacts("  ")).toEqual({});
  });

  it("names a malformed pair", () => {
    expect(() => parseFacts("age")).toThrow(/“age”/);
    expect(() => parseFacts("a=1, =2")).toThrow(/“=2”/);
  });
});
