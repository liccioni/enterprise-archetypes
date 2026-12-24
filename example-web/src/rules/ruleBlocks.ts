import type { RuleTerm } from "../api/types";

// A rule's terms are in Reverse Polish order (§12.6). The playground shows them as a tree of blocks: an operator holds
// its operands, a name or literal is a leaf, and an empty slot is a block still to fill. Each node remembers the
// position (from 1) of the term it came from, which is how an evaluation step finds its block.
// (A typed port of the legacy page's "rule blocks (pure)" section.)

export type Node =
  | { kind: "operator"; operator: string; args: Node[]; position?: number }
  | { kind: "proposition"; name: string; position?: number }
  | { kind: "variable"; name: string; position?: number }
  | { kind: "number"; value: string; position?: number }
  | { kind: "date"; value: string; position?: number }
  | { kind: "empty"; position?: number };

export interface Fact {
  name: string;
  kind: "proposition" | "number" | "date";
}

export const QUANTIFIERS = [
  "EQUAL_TO",
  "NOT_EQUAL_TO",
  "GREATER_THAN",
  "LESS_THAN",
  "GREATER_THAN_OR_EQUAL_TO",
  "LESS_THAN_OR_EQUAL_TO",
];
export const CONNECTIVES = ["AND", "OR", "XOR"];
export const PARSER_SYMBOLS: Record<string, string> = {
  EQUAL_TO: "=",
  NOT_EQUAL_TO: "!=",
  GREATER_THAN: ">",
  LESS_THAN: "<",
  GREATER_THAN_OR_EQUAL_TO: ">=",
  LESS_THAN_OR_EQUAL_TO: "<=",
};

export function treeOf(terms: RuleTerm[]): Node {
  const stack: Node[] = [];
  terms.forEach((term, index) => {
    const position = index + 1;
    if (term.type === "operator") {
      const arity = term.operator === "NOT" ? 1 : 2;
      const args = stack.splice(stack.length - arity, arity);
      stack.push({ kind: "operator", operator: term.operator, args, position });
    } else if (term.type === "number" || term.type === "date") {
      stack.push({ kind: term.type, value: term.value, position });
    } else {
      stack.push({ kind: term.type, name: term.name, position });
    }
  });
  return stack.length === 1 ? stack[0]! : { kind: "empty" };
}

/** Writes the tree back as terms, numbering each node with its term's position on the way. */
export function termsOf(tree: Node): RuleTerm[] {
  const terms: RuleTerm[] = [];
  const walk = (node: Node) => {
    if (node.kind === "empty") throw new Error("the rule has an empty block to fill");
    if (node.kind === "operator") {
      node.args.forEach(walk);
      terms.push({ type: "operator", operator: node.operator });
    } else if (node.kind === "number" || node.kind === "date") {
      terms.push({ type: node.kind, value: node.value });
    } else {
      terms.push({ type: node.kind, name: node.name });
    }
    node.position = terms.length;
  };
  walk(tree);
  return terms;
}

/**
 * The rule as text the server's parser reads back (§12.16): upper-case keywords, ASCII comparisons, @dates, and every
 * AND, OR and XOR in parentheses so no precedence is assumed; only a pair that wraps the whole text is dropped.
 */
export function ruleText(terms: RuleTerm[]): string {
  const stack: string[] = [];
  for (const term of terms) {
    if (term.type === "operator") {
      if (term.operator === "NOT") {
        stack.push(`NOT ${stack.pop() ?? ""}`);
      } else {
        const right = stack.pop() ?? "";
        const left = stack.pop() ?? "";
        stack.push(
          CONNECTIVES.includes(term.operator)
            ? `(${left} ${term.operator} ${right})`
            : `${left} ${PARSER_SYMBOLS[term.operator] ?? term.operator} ${right}`,
        );
      }
    } else if (term.type === "date") {
      stack.push(`@${term.value}`);
    } else {
      stack.push(term.type === "number" ? term.value : term.name);
    }
  }
  const text = stack.join(" ");
  return text.startsWith("(") && closingOf(text, 0) === text.length - 1 ? text.slice(1, -1) : text;
}

/** The index of the parenthesis that closes the one at `open`, or -1. */
export function closingOf(text: string, open: number): number {
  let depth = 0;
  for (let i = open; i < text.length; i++) {
    if (text[i] === "(") depth++;
    if (text[i] === ")" && --depth === 0) return i;
  }
  return -1;
}

/**
 * The facts the rules name: each proposition, and each variable as a date when it is compared with a date literal, a
 * number otherwise. Variables first, then propositions, each in the order first met.
 */
export function factsOf(trees: Node[]): Fact[] {
  const variables = new Map<string, Fact["kind"]>();
  const propositions = new Map<string, Fact["kind"]>();
  const walkAll = (nodes: Node[]) => {
    for (const node of nodes) {
      if (node.kind === "proposition") propositions.set(node.name, "proposition");
      if (node.kind === "variable" && !variables.has(node.name)) variables.set(node.name, "number");
      if (node.kind === "operator") {
        walkAll(node.args);
        if (QUANTIFIERS.includes(node.operator) && node.args.some((arg) => arg.kind === "date")) {
          for (const arg of node.args) if (arg.kind === "variable") variables.set(arg.name, "date");
        }
      }
    }
  };
  walkAll(trees);
  return [...variables, ...propositions].map(([name, kind]) => ({ name, kind }));
}

/** Overrides name their rule: when a rule is renamed they follow it, and when it is removed (`to` is null) they go. */
export function retargetOverrides<T extends { ruleName: string }>(
  overrides: T[],
  from: string,
  to: string | null,
): T[] {
  return overrides
    .filter((o) => to !== null || o.ruleName !== from)
    .map((o) => (o.ruleName === from && to !== null ? { ...o, ruleName: to } : o));
}
