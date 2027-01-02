import type { CheckView } from "./api";

// A check's rule is the rule-set JSON example-persistence's RuleSetJson.node writes: `{ name, rules: [{ name,
// terms }], ruleOverrides }`, each rule's terms in Reverse Polish order, tagged by `type`. The kitchen reads only what it
// needs from it, here, rather than reaching into the Rules page's folder.

export type Term =
  | { type: "proposition"; name: string }
  | { type: "variable"; name: string }
  | { type: "operator"; operator: string }
  | { type: "number"; value: string }
  | { type: "date"; value: string };

export interface RuleOf {
  name: string;
  terms: Term[];
}

/** A reading the run needs: a number for a variable, true or false for a proposition. */
export interface Reading {
  name: string;
  kind: "number" | "proposition";
}

const SYMBOLS: Record<string, string> = {
  EQUAL_TO: "=",
  NOT_EQUAL_TO: "!=",
  GREATER_THAN: ">",
  LESS_THAN: "<",
  GREATER_THAN_OR_EQUAL_TO: ">=",
  LESS_THAN_OR_EQUAL_TO: "<=",
};
const CONNECTIVES = ["AND", "OR", "XOR"];

/** The rules of a check's rule-set JSON; anything not shaped like one has none. */
export function rulesOf(rule: unknown): RuleOf[] {
  const rules = (rule as { rules?: unknown } | null)?.rules;
  return Array.isArray(rules) ? (rules as RuleOf[]).filter((r) => Array.isArray(r?.terms)) : [];
}

/** The readings the checks' rules name, once each: variables first, then propositions, each in the order first met. */
export function readingsOf(checks: CheckView[]): Reading[] {
  const variables = new Set<string>();
  const propositions = new Set<string>();
  for (const check of checks) {
    for (const rule of rulesOf(check.rule)) {
      for (const term of rule.terms) {
        if (term.type === "variable") variables.add(term.name);
        if (term.type === "proposition") propositions.add(term.name);
      }
    }
  }
  return [
    ...[...variables].map((name) => ({ name, kind: "number" as const })),
    ...[...propositions].map((name) => ({ name, kind: "proposition" as const })),
  ];
}

/**
 * The text of each sub-expression, by its term's position (from 1), e.g. for `freezerTemp -18 <=` 1 is "freezerTemp",
 * 2 "-18" and 3 "freezerTemp <= -18". AND, OR and XOR are in parentheses, except around the whole rule.
 */
export function textsOf(terms: Term[]): Map<number, string> {
  const texts = new Map<number, string>();
  const stack: string[] = [];
  terms.forEach((term, index) => {
    let text: string;
    if (term.type === "operator") {
      if (term.operator === "NOT") {
        text = `NOT ${stack.pop() ?? ""}`;
      } else {
        const right = stack.pop() ?? "";
        const left = stack.pop() ?? "";
        text = CONNECTIVES.includes(term.operator)
          ? `(${left} ${term.operator} ${right})`
          : `${left} ${SYMBOLS[term.operator] ?? term.operator} ${right}`;
      }
    } else if (term.type === "number" || term.type === "date") {
      text = term.value;
    } else {
      text = term.name;
    }
    stack.push(text);
    texts.set(index + 1, index === terms.length - 1 ? unwrap(text) : text);
  });
  return texts;
}

/** The rule as text, e.g. "freezerTemp <= -18". */
export function ruleText(terms: Term[]): string {
  return textsOf(terms).get(terms.length) ?? "";
}

function unwrap(text: string): string {
  if (!text.startsWith("(") || !text.endsWith(")")) return text;
  let depth = 0;
  for (let i = 0; i < text.length; i++) {
    if (text[i] === "(") depth++;
    if (text[i] === ")" && --depth === 0 && i < text.length - 1) return text;
  }
  return text.slice(1, -1);
}
