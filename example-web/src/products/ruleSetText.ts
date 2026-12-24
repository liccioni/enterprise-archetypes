import type { RuleSetJson } from "../api/types";
import { ruleText } from "../rules/ruleBlocks";

/** A rule set as one line: each rule as `name: text`, then each override as `Override: rule is value — why`, joined by "; ". */
export function ruleSetText(set: RuleSetJson): string {
  const rules = set.rules.map((rule) => `${rule.name}: ${ruleText(rule.terms)}`);
  const overrides = (set.ruleOverrides ?? []).map(
    (o) => `Override: ${o.ruleName} is ${o.override}${o.why ? ` \u2014 ${o.why}` : ""}`,
  );
  return [...rules, ...overrides].join("; ");
}
