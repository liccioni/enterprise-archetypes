// Checks the demo page's pure rule-block functions (Phase 13): run with
//   node example-spring/src/test/js/rule-blocks.check.mjs
// It loads the code between the page's "rule blocks (pure)" markers and prints the texts RuleApiTest parses.
import { readFileSync } from "node:fs";
import assert from "node:assert/strict";

const page = readFileSync(new URL("../../main/resources/static/legacy.html", import.meta.url), "utf8");
const start = page.indexOf("// ---- rule blocks (pure) ----");
const end = page.indexOf("// ---- end rule blocks ----");
assert.ok(start > 0 && end > start, "rule block markers not found");
const { treeOf, termsOf, ruleText, factsOf, retargetOverrides } = new Function(
  page.slice(start, end) + "\nreturn { treeOf, termsOf, ruleText, factsOf, retargetOverrides };")();

const P = name => ({ type: "proposition", name });
const V = name => ({ type: "variable", name });
const N = value => ({ type: "number", value });
const D = value => ({ type: "date", value });
const O = operator => ({ type: "operator", operator });

const cases = [
  [P("isMember"), P("isWeekend"), O("NOT"), O("AND")],
  [P("a"), P("b"), O("OR"), P("c"), O("XOR")],
  [P("a"), P("b"), P("c"), O("OR"), O("AND"), O("NOT")],
  [V("q"), N("-2.50"), O("EQUAL_TO")],
  [V("q"), N("10"), O("NOT_EQUAL_TO"), V("q"), N("1"), O("GREATER_THAN"), O("AND")],
  [N("10"), N("5"), O("LESS_THAN")],
  [V("d"), D("2027-01-01T00:00:00Z"), O("GREATER_THAN_OR_EQUAL_TO"), V("q"), N("3"),
    O("LESS_THAN_OR_EQUAL_TO"), O("OR")],
];

for (const terms of cases) {
  assert.deepEqual(termsOf(treeOf(terms)), terms, "tree round trip");
  console.log(ruleText(terms));
}

// Each node remembers the position of the term it came from, so a step colours the right block.
const tree = treeOf(cases[0]);
assert.equal(tree.position, 4);
assert.equal(tree.args[0].position, 1);
assert.equal(tree.args[1].position, 3);
assert.equal(tree.args[1].args[0].position, 2);

// An empty slot can't become terms.
assert.throws(() => termsOf({ kind: "operator", operator: "AND", args: [{ kind: "proposition", name: "a" },
  { kind: "empty" }] }), /empty/);

// Facts: propositions, and variables as dates when compared with a date literal, numbers otherwise.
assert.deepEqual(factsOf([treeOf(cases[6]), treeOf(cases[0])]), [
  { name: "d", kind: "date" }, { name: "q", kind: "number" },
  { name: "isMember", kind: "proposition" }, { name: "isWeekend", kind: "proposition" }]);
// An override follows its rule when the rule is renamed, and goes when the rule is removed.
const overrides = [{ ruleName: "member", why: "a" }, { ruleName: "early", why: "b" }];
assert.deepEqual(retargetOverrides(overrides, "member", "member2").map(o => o.ruleName), ["member2", "early"]);
assert.deepEqual(retargetOverrides(overrides, "member", null).map(o => o.ruleName), ["early"]);
assert.equal(overrides[0].ruleName, "member", "the original list is left alone");
console.log("ok");
