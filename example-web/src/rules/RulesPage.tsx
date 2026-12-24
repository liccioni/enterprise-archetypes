import { Alert, Button, Group, Select, Stack, Text, TextInput, Title } from "@mantine/core";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { ApiError } from "../api/client";
import { listParties } from "../api/parties";
import { getProduct } from "../api/products";
import { getRoleType } from "../api/roles";
import { deleteRuleSet, evaluateRules, getRuleSet, listRuleSets, replaceRuleSet, saveRuleSet } from "../api/rules";
import type { RuleSetJson } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { FactsForm } from "./FactsForm";
import { OverridesForm } from "./OverridesForm";
import { RuleCard } from "./RuleCard";
import { usePlaygroundContext } from "./playgroundContext";
import { contextJson, ruleSetJson } from "./usePlayground";
import { PageHeader } from "../layout/PageHeader";

// The rule playground (Phase 13, ch 12): a rule set built from blocks or text, the facts it names, overrides (§12.20)
// and an evaluation whose steps colour the blocks they came from.

/** The rule sets the demo's prices and the Employee role type already hold; copies open, saving makes a new set. */
interface Source {
  group: string;
  set: RuleSetJson;
}

function useSources() {
  const saved = useQuery({ queryKey: ["rule-sets"], queryFn: () => listRuleSets().catch(() => []) });
  const widget = useQuery({
    queryKey: ["product", "WIDGET-1"],
    queryFn: () => getProduct("WIDGET-1").catch(() => null),
  });
  const employee = useQuery({
    queryKey: ["role-type", "Employee"],
    queryFn: () => getRoleType("Employee").catch(() => null),
  });
  const copies = new Map<string, Source>();
  const product = widget.data;
  product?.prices.forEach((p, i) => {
    if (p.preconditions) copies.set(`price:${i}`, { group: `${product.name} prices`, set: p.preconditions });
  });
  const role = employee.data;
  if (role) {
    [role.requirements, ...[...role.mandatory, ...role.optional].flatMap((r) => [r.conditions, r.requirements])]
      .filter((set): set is RuleSetJson => set !== null)
      .forEach((set, i) => copies.set(`role:${i}`, { group: `Role type ${role.name}`, set }));
  }
  const groups = [
    { group: "Saved", items: (saved.data ?? []).map((s) => ({ value: `saved:${s.id}`, label: s.name })) },
  ];
  for (const [value, { group, set }] of copies) {
    const found = groups.find((g) => g.group === group);
    const item = { value, label: set.name };
    if (found) found.items.push(item);
    else groups.push({ group, items: [item] });
  }
  return { saved, copies, groups: groups.filter((g) => g.items.length) };
}

export function RulesPage() {
  const queryClient = useQueryClient();
  const playground = usePlaygroundContext();
  const { state, facts, ready, load, startNew, startedRef } = playground;
  const { saved, copies, groups } = useSources();
  const parties = useQuery({ queryKey: ["parties"], queryFn: () => listParties().catch(() => []) });
  const [error, setError] = useState<unknown>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [busy, setBusy] = useState<string | null>(null);
  // Which action the error or notice belongs to: Evaluate's show beside its button, the rest at the top.
  const [feedbackFor, setFeedbackFor] = useState<string | null>(null);

  const attempt = async (what: string, work: () => Promise<void>) => {
    setError(null);
    setNotice(null);
    setFeedbackFor(what);
    setBusy(what);
    try {
      await work();
    } catch (e) {
      setError(e);
    } finally {
      setBusy(null);
    }
  };

  // On the first visit, open the seeded "weekday member" set, or a new one when it isn't there; later visits keep the work.
  useEffect(() => {
    if (startedRef.current || !saved.isSuccess) return;
    startedRef.current = true;
    const weekday = saved.data.find((s) => s.name === "weekday member");
    if (!weekday) {
      startNew();
      return;
    }
    getRuleSet(weekday.id)
      .then((stored) => (stored.ruleSet ? load(stored.ruleSet, stored.id) : startNew()))
      .catch((e: unknown) => {
        setError(e);
        startNew();
      });
  }, [saved.isSuccess, saved.data, load, startNew, startedRef]);

  const partyName = (id: string) => parties.data?.find((p) => p.id === id)?.name ?? id;
  const refreshSaved = () => queryClient.invalidateQueries({ queryKey: ["rule-sets"] });
  const name = state.name.trim();

  const open = (value: string | null) =>
    value &&
    attempt("open", async () => {
      if (value.startsWith("saved:")) {
        const stored = await getRuleSet(value.slice("saved:".length));
        if (stored.ruleSet) load(stored.ruleSet, stored.id);
      } else {
        const source = copies.get(value);
        if (!source) return;
        load(source.set, null);
        setNotice(`Opened a copy of "${source.set.name}"; saving it saves a new rule set.`);
      }
    });

  const save = () =>
    attempt("save", async () => {
      const set = ruleSetJson(state);
      const stored = state.savedId ? await replaceRuleSet(state.savedId, name, set) : await saveRuleSet(name, set);
      playground.setSavedId(stored.id);
      await refreshSaved();
      setNotice(`Saved "${stored.name}".`);
    });

  const remove = () =>
    attempt("delete", async () => {
      if (!state.savedId) return;
      await deleteRuleSet(state.savedId);
      playground.setSavedId(null);
      await refreshSaved();
      setNotice(`Deleted "${name}".`);
    });

  const evaluate = () =>
    attempt("evaluate", async () => {
      playground.setResults(await evaluateRules(ruleSetJson(state), contextJson(facts, state.facts)));
    });

  const results = state.results;
  const feedback = (
    <>
      {error instanceof ApiError && error.fact ? (
        <Alert color="red" role="alert">
          A rule needs the fact {error.fact}: give it under Facts.
        </Alert>
      ) : (
        <ProblemAlert error={error} />
      )}
      {notice && (
        <Alert color="green" role="status">
          {notice}
        </Alert>
      )}
    </>
  );
  return (
    <Stack>
      <PageHeader title="Rules" subtitle="Build a rule set from blocks or text, then evaluate it" />
      <Group align="flex-end">
        <Select label="Open" placeholder="Choose…" data={groups} value={null} onChange={open} w={280} />
        <Button variant="default" onClick={startNew}>
          New
        </Button>
      </Group>
      {feedbackFor !== "evaluate" && feedback}
      <Group align="flex-end">
        <TextInput
          label="Rule set name"
          aria-label="Rule set name"
          value={state.name}
          onChange={(e) => playground.setName(e.currentTarget.value)}
          w={280}
        />
        <Button onClick={save} loading={busy === "save"}>
          Save
        </Button>
        {state.savedId && (
          <Button variant="default" color="red" onClick={remove} loading={busy === "delete"}>
            Delete
          </Button>
        )}
      </Group>
      {state.rules.map((rule, index) => (
        <RuleCard
          key={rule.key}
          rule={rule}
          outcome={results?.rules.find((r) => r.name === rule.name)}
          removable={state.rules.length > 1}
          partyName={partyName}
          onRename={(next) => playground.renameRule(index, next)}
          onText={(text) => playground.setText(index, text)}
          onTree={(tree) => playground.setTree(index, tree)}
          onRemove={() => playground.removeRule(index)}
        />
      ))}
      <Group>
        <Button variant="default" onClick={playground.addRule}>
          Add rule
        </Button>
      </Group>
      <Title order={3}>Facts</Title>
      <FactsForm facts={facts} held={state.facts} onChange={playground.setFact} />
      <Title order={3}>Overrides</Title>
      <OverridesForm
        overrides={state.overrides}
        ruleNames={state.rules.map((rule) => rule.name)}
        parties={parties.data ?? []}
        partyName={partyName}
        onAdd={playground.addOverride}
        onRemove={playground.removeOverride}
      />
      <Group>
        <Button onClick={evaluate} disabled={!ready} loading={busy === "evaluate"}>
          Evaluate
        </Button>
        {!ready && <Text c="dimmed">Fill every ? block to evaluate.</Text>}
        {results && (
          <Text fw={700} c={results.result ? "green" : "red"}>
            Rule set &quot;{name}&quot; is {String(results.result)}
          </Text>
        )}
      </Group>
      {feedbackFor === "evaluate" && feedback}
    </Stack>
  );
}
