import { enc, getJson, send } from "./client";
import type { NewRuleText, RuleContextJson, RuleEvaluation, RuleJson, RuleSetJson, SavedRuleSet } from "./types";

export const parseRule = (request: NewRuleText) => send<RuleJson>("POST", "/api/rules/parse", request);
export const evaluateRules = (ruleSet: RuleSetJson, context: RuleContextJson) =>
  send<RuleEvaluation>("POST", "/api/rules/evaluate", { ruleSet, context });

export const listRuleSets = () => getJson<SavedRuleSet[]>("/api/rule-sets");
export const getRuleSet = (id: string) => getJson<SavedRuleSet>(`/api/rule-sets/${enc(id)}`);
export const saveRuleSet = (name: string, ruleSet: RuleSetJson) =>
  send<SavedRuleSet>("POST", "/api/rule-sets", { ruleSet: { ...ruleSet, name } });
export const replaceRuleSet = (id: string, name: string, ruleSet: RuleSetJson) =>
  send<SavedRuleSet>("PUT", `/api/rule-sets/${enc(id)}`, { ruleSet: { ...ruleSet, name } });
export const deleteRuleSet = (id: string) => send<void>("DELETE", `/api/rule-sets/${enc(id)}`);
