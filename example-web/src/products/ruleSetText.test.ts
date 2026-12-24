import { describe, expect, it } from "vitest";
import type { RuleSetJson } from "../api/types";
import { ruleSetText } from "./ruleSetText";

describe("ruleSetText", () => {
  it("writes a comparison infix", () => {
    const set: RuleSetJson = {
      name: "volume discount",
      rules: [
        {
          name: "tenOrMore",
          terms: [
            { type: "variable", name: "quantityOrdered" },
            { type: "number", value: "10" },
            { type: "operator", operator: "GREATER_THAN_OR_EQUAL_TO" },
          ],
        },
      ],
      ruleOverrides: [],
    };
    expect(ruleSetText(set)).toBe("tenOrMore: quantityOrdered >= 10");
  });

  it("joins rules, with NOT, AND and dates", () => {
    const set: RuleSetJson = {
      name: "weekday member",
      rules: [
        {
          name: "member",
          terms: [
            { type: "proposition", name: "isMember" },
            { type: "proposition", name: "isWeekend" },
            { type: "operator", operator: "NOT" },
            { type: "operator", operator: "AND" },
          ],
        },
        {
          name: "early",
          terms: [
            { type: "variable", name: "orderDate" },
            { type: "date", value: "2027-01-01T00:00:00Z" },
            { type: "operator", operator: "LESS_THAN" },
          ],
        },
      ],
      ruleOverrides: [],
    };
    expect(ruleSetText(set)).toBe("member: isMember AND NOT isWeekend; early: orderDate < @2027-01-01T00:00:00Z");
  });

  it("appends each override in the legacy wording", () => {
    const set: RuleSetJson = {
      name: "volume discount",
      rules: [
        {
          name: "tenOrMore",
          terms: [
            { type: "variable", name: "quantityOrdered" },
            { type: "number", value: "10" },
            { type: "operator", operator: "GREATER_THAN_OR_EQUAL_TO" },
          ],
        },
      ],
      ruleOverrides: [
        {
          ruleName: "tenOrMore",
          override: true,
          why: "loyal customer",
          when: "2026-12-23T00:00:00Z",
          raisedBy: { partyIdentifier: "p1", when: "2026-12-23T00:00:00Z", reason: null },
          authorizedBy: [],
        },
      ],
    };
    expect(ruleSetText(set)).toBe(
      "tenOrMore: quantityOrdered >= 10; Override: tenOrMore is true \u2014 loyal customer",
    );
  });
});
