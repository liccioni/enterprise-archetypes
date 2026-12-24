import { useCallback, useMemo, useState } from "react";
import type { RuleContextJson, RuleElementJson, RuleEvaluation, RuleOverrideJson, RuleSetJson } from "../api/types";
import { factsOf, retargetOverrides, ruleText, termsOf, treeOf, type Fact, type Node } from "./ruleBlocks";

// The rule playground's state (Phase 13, ch 12): a rule set built from blocks or text, the facts it names, its
// overrides (§12.20) and the last evaluation, whose steps colour the blocks they came from.

export interface PlaygroundRule {
  /** Stable across renames, for React. */
  key: number;
  name: string;
  tree: Node;
  text: string;
}

/** What the facts form holds for a fact: a checkbox's truth, or a value box's text and the kind it is read as. */
export interface HeldFact {
  kind: Fact["kind"];
  value: string | boolean;
}

export interface Playground {
  savedId: string | null;
  name: string;
  rules: PlaygroundRule[];
  overrides: RuleOverrideJson[];
  facts: Record<string, HeldFact>;
  results: RuleEvaluation | null;
}

export const EMPTY = (): Node => ({ kind: "empty" });
export const nowInstant = () => new Date().toISOString().replace(/\.\d+Z$/, "Z");

let keys = 0;
const newRule = (name: string): PlaygroundRule => ({ key: ++keys, name, tree: EMPTY(), text: "" });

/** Whether every slot of the tree is filled (termsOf numbers nodes as it goes, so it works on a copy). */
export function complete(tree: Node): boolean {
  try {
    termsOf(structuredClone(tree));
    return true;
  } catch {
    return false;
  }
}

/** A complete tree's text follows its blocks, and its nodes are renumbered; an incomplete one keeps its last text. */
function syncText(rule: PlaygroundRule): PlaygroundRule {
  if (!complete(rule.tree)) return rule;
  const terms = termsOf(structuredClone(rule.tree));
  return { ...rule, tree: treeOf(terms), text: ruleText(terms) };
}

/** After any edit: the colours go and every complete rule's text is rewritten. */
function edited(p: Playground): Playground {
  return { ...p, results: null, rules: p.rules.map(syncText) };
}

/** The set as `RuleSetJson`; throws when a rule has an empty block. */
export function ruleSetJson(p: Playground): RuleSetJson {
  return {
    name: p.name.trim(),
    rules: p.rules.map((rule) => ({ name: rule.name, terms: termsOf(structuredClone(rule.tree)) })),
    ruleOverrides: p.overrides,
  };
}

/** What the form holds for a fact, its kind kept in step with what the rules now say. */
export function heldFact(facts: Record<string, HeldFact>, fact: Fact): HeldFact {
  const held = facts[fact.name] ?? { kind: fact.kind, value: "" };
  if (fact.kind === "proposition") return held.kind === "proposition" ? held : { kind: "proposition", value: false };
  if (held.kind === "proposition") return { kind: fact.kind, value: "" };
  return held;
}

/** The evaluation context: every proposition (unchecked is false) and every value given; no context overrides. */
export function contextJson(facts: Fact[], held: Record<string, HeldFact>): RuleContextJson {
  const elements: RuleElementJson[] = [];
  for (const fact of facts) {
    const { kind, value } = heldFact(held, fact);
    if (kind === "proposition") elements.push({ type: "proposition", name: fact.name, value: value === true });
    else if (typeof value === "string" && value !== "") {
      elements.push({
        type: kind,
        name: fact.name,
        value: kind === "date" ? new Date(value).toISOString() : value.trim(),
      });
    }
  }
  return { name: "playground", elements, ruleOverrides: [] };
}

const START: Playground = { savedId: null, name: "my rules", rules: [], overrides: [], facts: {}, results: null };

export function usePlayground() {
  const [state, setState] = useState<Playground>(START);

  const facts = useMemo(() => factsOf(state.rules.map((rule) => rule.tree)), [state.rules]);
  const ready = useMemo(() => state.rules.every((rule) => complete(rule.tree)), [state.rules]);

  const load = useCallback((set: RuleSetJson, savedId: string | null) => {
    setState((p) =>
      edited({
        ...p,
        savedId,
        name: set.name,
        rules: set.rules.map((rule) => ({ ...newRule(rule.name), tree: treeOf(rule.terms) })),
        overrides: [...(set.ruleOverrides ?? [])],
      }),
    );
  }, []);

  const startNew = useCallback(() => {
    setState((p) => edited({ ...p, savedId: null, name: "my rules", rules: [newRule("rule1")], overrides: [] }));
  }, []);

  const updateRule = (index: number, change: (rule: PlaygroundRule) => PlaygroundRule) => (p: Playground) => ({
    ...p,
    rules: p.rules.map((rule, i) => (i === index ? change(rule) : rule)),
  });

  return {
    state,
    facts,
    ready,
    load,
    startNew,
    setName: (name: string) => setState((p) => ({ ...p, name, results: null })),
    setSavedId: (savedId: string | null) => setState((p) => ({ ...p, savedId })),
    setTree: (index: number, tree: Node) =>
      setState((p) => edited(updateRule(index, (rule) => ({ ...rule, tree }))(p))),
    setText: (index: number, text: string) => setState(updateRule(index, (rule) => ({ ...rule, text }))),
    renameRule: (index: number, name: string) =>
      setState((p) => {
        const from = p.rules[index]?.name ?? "";
        const to = name.trim();
        return edited({
          ...updateRule(index, (rule) => ({ ...rule, name: to }))(p),
          overrides: retargetOverrides(p.overrides, from, to),
        });
      }),
    addRule: () => setState((p) => edited({ ...p, rules: [...p.rules, newRule(`rule${p.rules.length + 1}`)] })),
    removeRule: (index: number) =>
      setState((p) =>
        edited({
          ...p,
          overrides: retargetOverrides(p.overrides, p.rules[index]?.name ?? "", null),
          rules: p.rules.filter((_, i) => i !== index),
        }),
      ),
    /** One override per rule: a second for the same rule replaces the first. */
    addOverride: (override: RuleOverrideJson) =>
      setState((p) =>
        edited({ ...p, overrides: [...p.overrides.filter((o) => o.ruleName !== override.ruleName), override] }),
      ),
    removeOverride: (index: number) =>
      setState((p) => edited({ ...p, overrides: p.overrides.filter((_, i) => i !== index) })),
    setFact: (name: string, held: HeldFact) =>
      setState((p) => ({ ...p, facts: { ...p.facts, [name]: held }, results: null })),
    setResults: (results: RuleEvaluation | null) => setState((p) => ({ ...p, results })),
  };
}

export type PlaygroundApi = ReturnType<typeof usePlayground>;
