import { describe, expect, it } from "vitest";
import type { RuleTerm } from "../api/types";
import { closingOf, factsOf, retargetOverrides, ruleText, termsOf, treeOf, type Node } from "./ruleBlocks";

// The cases of example-spring/src/test/js/rule-blocks.check.mjs, each with the text RuleApiTest.parsesWhatThePageWrites
// reads back to the same terms (so the page and the server still agree).
const P = (name: string): RuleTerm => ({ type: "proposition", name });
const V = (name: string): RuleTerm => ({ type: "variable", name });
const N = (value: string): RuleTerm => ({ type: "number", value });
const D = (value: string): RuleTerm => ({ type: "date", value });
const O = (operator: string): RuleTerm => ({ type: "operator", operator });

const cases: [RuleTerm[], string][] = [
  [[P("isMember"), P("isWeekend"), O("NOT"), O("AND")], "isMember AND NOT isWeekend"],
  [[P("a"), P("b"), O("OR"), P("c"), O("XOR")], "(a OR b) XOR c"],
  [[P("a"), P("b"), P("c"), O("OR"), O("AND"), O("NOT")], "NOT (a AND (b OR c))"],
  [[V("q"), N("-2.50"), O("EQUAL_TO")], "q = -2.50"],
  [[V("q"), N("10"), O("NOT_EQUAL_TO"), V("q"), N("1"), O("GREATER_THAN"), O("AND")], "q != 10 AND q > 1"],
  [[N("10"), N("5"), O("LESS_THAN")], "10 < 5"],
  [
    [
      V("d"),
      D("2027-01-01T00:00:00Z"),
      O("GREATER_THAN_OR_EQUAL_TO"),
      V("q"),
      N("3"),
      O("LESS_THAN_OR_EQUAL_TO"),
      O("OR"),
    ],
    "d >= @2027-01-01T00:00:00Z OR q <= 3",
  ],
];

describe("treeOf and termsOf", () => {
  it.each(cases)("round-trips %j through a tree", (terms) => {
    expect(termsOf(treeOf(terms))).toEqual(terms);
  });

  it("numbers each node with the position of its term", () => {
    const tree = treeOf(cases[0]![0]);
    expect(tree.position).toBe(4);
    if (tree.kind !== "operator") throw new Error("expected an operator");
    expect(tree.args[0]!.position).toBe(1);
    const not = tree.args[1]!;
    expect(not.position).toBe(3);
    if (not.kind !== "operator") throw new Error("expected an operator");
    expect(not.args[0]!.position).toBe(2);
  });

  it("renumbers the nodes when writing terms", () => {
    const tree: Node = {
      kind: "operator",
      operator: "AND",
      args: [
        { kind: "proposition", name: "a" },
        { kind: "proposition", name: "b" },
      ],
    };
    termsOf(tree);
    expect(tree.position).toBe(3);
    expect(tree.args.map((arg) => arg.position)).toEqual([1, 2]);
  });

  it("refuses to write an empty slot as terms", () => {
    expect(() =>
      termsOf({ kind: "operator", operator: "AND", args: [{ kind: "proposition", name: "a" }, { kind: "empty" }] }),
    ).toThrow(/empty/);
  });

  it("makes no tree from terms that don't make one rule", () => {
    expect(treeOf([])).toEqual({ kind: "empty" });
    expect(treeOf([P("a"), P("b")])).toEqual({ kind: "empty" });
  });
});

describe("ruleText", () => {
  it.each(cases)("writes %j as the parser's text", (terms, text) => {
    expect(ruleText(terms)).toBe(text);
  });

  it("keeps the parentheses of two groups compared", () => {
    expect(ruleText([P("a"), P("b"), O("AND"), P("c"), P("d"), O("AND"), O("EQUAL_TO")])).toBe("(a AND b) = (c AND d)");
    expect(ruleText([P("a"), P("b"), O("AND"), P("c"), P("d"), O("OR"), O("XOR")])).toBe("(a AND b) XOR (c OR d)");
  });
});

describe("closingOf", () => {
  it("finds the parenthesis that closes the one opened", () => {
    expect(closingOf("(a AND (b OR c))", 0)).toBe(15);
    expect(closingOf("(a AND (b OR c))", 7)).toBe(14);
    expect(closingOf("(a AND b) = (c AND d)", 0)).toBe(8);
    expect(closingOf("(a AND b", 0)).toBe(-1);
  });
});

describe("factsOf", () => {
  it("lists variables (dates when compared with a date literal) before propositions", () => {
    expect(factsOf([treeOf(cases[6]![0]), treeOf(cases[0]![0])])).toEqual([
      { name: "d", kind: "date" },
      { name: "q", kind: "number" },
      { name: "isMember", kind: "proposition" },
      { name: "isWeekend", kind: "proposition" },
    ]);
  });

  it("names no facts for an empty slot", () => {
    expect(factsOf([{ kind: "empty" }])).toEqual([]);
  });
});

describe("retargetOverrides", () => {
  const overrides = [
    { ruleName: "member", why: "a" },
    { ruleName: "early", why: "b" },
  ];

  it("follows a renamed rule", () => {
    expect(retargetOverrides(overrides, "member", "member2").map((o) => o.ruleName)).toEqual(["member2", "early"]);
  });

  it("drops the overrides of a removed rule", () => {
    expect(retargetOverrides(overrides, "member", null).map((o) => o.ruleName)).toEqual(["early"]);
  });

  it("leaves the original list alone", () => {
    retargetOverrides(overrides, "member", "member2");
    retargetOverrides(overrides, "member", null);
    expect(overrides[0]!.ruleName).toBe("member");
    expect(overrides).toHaveLength(2);
  });
});
