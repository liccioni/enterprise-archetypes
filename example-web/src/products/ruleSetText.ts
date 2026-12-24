import type { RuleSetJson, RuleTerm } from "../api/types";

const SYMBOLS: Record<string, string> = {
  EQUAL_TO: "=",
  NOT_EQUAL_TO: "!=",
  GREATER_THAN: ">",
  LESS_THAN: "<",
  GREATER_THAN_OR_EQUAL_TO: ">=",
  LESS_THAN_OR_EQUAL_TO: "<=",
};
const LOGICAL = new Set(["AND", "OR", "XOR"]);

// A rule is stored in reverse Polish notation; write it the usual way round. (Task 8's ruleText replaces this.)
function infix(terms: RuleTerm[]): string {
  const stack: string[] = [];
  for (const term of terms) {
    if (term.type === "operator") {
      if (term.operator === "NOT") {
        stack.push(`NOT ${stack.pop() ?? ""}`);
      } else {
        const right = stack.pop() ?? "";
        const left = stack.pop() ?? "";
        const symbol = SYMBOLS[term.operator] ?? term.operator;
        stack.push(LOGICAL.has(term.operator) ? `(${left} ${symbol} ${right})` : `${left} ${symbol} ${right}`);
      }
    } else if (term.type === "date") {
      stack.push(`@${term.value}`);
    } else {
      stack.push(term.type === "number" ? term.value : term.name);
    }
  }
  return stack.join(" ").replace(/^\((.*)\)$/, "$1");
}

/** A rule set as one line: each rule as `name: infix`, then each override as `Override: rule is value — why`, joined by "; ". */
export function ruleSetText(set: RuleSetJson): string {
  const rules = set.rules.map((rule) => `${rule.name}: ${infix(rule.terms)}`);
  const overrides = set.ruleOverrides.map(
    (o) => `Override: ${o.ruleName} is ${o.override}${o.why ? ` \u2014 ${o.why}` : ""}`,
  );
  return [...rules, ...overrides].join("; ");
}
