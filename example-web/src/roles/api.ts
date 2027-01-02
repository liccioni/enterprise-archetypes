import { ApiError, enc, getJson, send } from "../api/client";
import { parseRule } from "../api/rules";
import type { NewRuleText, RoleTypeView, RuleSetJson } from "../api/types";

// Role types, relationship types and the relationships between parties' roles (§5.3, §5.6–5.8): example-persistence's
// RoleTypeController, RelationshipTypeController, PartyRolesController and RoleController.

export type PartyKind = "PERSON" | "ORGANIZATION";

/** A role type pair a relationship type may connect, by role type name. */
export interface AllowedPair {
  client: string;
  supplier: string;
}

export interface RelationshipTypeView {
  name: string;
  description: string | null;
  allowed: AllowedPair[];
  requirements: RuleSetJson | null;
}

export interface NewResponsibility {
  name: string;
  description?: string;
  conditions?: NewRuleText;
  requirements?: NewRuleText;
}

export interface NewRoleType {
  name: string;
  description?: string;
  playedBy: PartyKind[];
  requirements?: NewRuleText;
  mandatory: NewResponsibility[];
  optional: NewResponsibility[];
}

export interface NewRelationshipType {
  name: string;
  description?: string;
  allowed: AllowedPair[];
  requirements?: NewRuleText;
}

/** One side of a relationship: the role, its type, and the party playing it (`partyName` null if it is gone). */
export interface RelationshipSide {
  role: string;
  roleType: string;
  party: string;
  partyName: string | null;
}

/**
 * A relationship one of a party's roles is in. `validFrom` and `validTo` are always null for now (a relationship has
 * no validity period yet), so the page shows neither.
 */
export interface PartyRelationshipView {
  id: string;
  type: string;
  client: RelationshipSide;
  supplier: RelationshipSide;
  validFrom: string | null;
  validTo: string | null;
}

/** What `POST /api/relationships` returns: the relationship's type and its two roles. */
export interface FormedRelationship {
  client: string;
  supplier: string;
  type: string;
}

export const listRoleTypes = () => getJson<RoleTypeView[]>("/api/role-types");
export const defineRoleType = (request: NewRoleType) => send<RoleTypeView>("POST", "/api/role-types", request);
export const listRelationshipTypes = () => getJson<RelationshipTypeView[]>("/api/relationship-types");
export const defineRelationshipType = (request: NewRelationshipType) =>
  send<RelationshipTypeView>("POST", "/api/relationship-types", request);
export const partyRelationships = (partyId: string) =>
  getJson<PartyRelationshipView[]>(`/api/parties/${enc(partyId)}/relationships`);
export const formRelationship = (request: FormedRelationship) =>
  send<FormedRelationship>("POST", "/api/relationships", request);

/** Text as a request field takes it: trimmed, and absent when blank. */
export const blankIsAbsent = (value: string) => value.trim() || undefined;

function oneRule(text: string, fallback: string): NewRuleText {
  const colon = text.indexOf(": ");
  if (colon > 0) return { name: text.slice(0, colon).trim(), condition: text.slice(colon + 2).trim() };
  return { name: fallback, condition: text };
}

/**
 * A rule as the forms take it, `name: condition` (as the tables show rules), read into a request; `fallback` names a
 * rule written without one. Several rules separated by "; " (as the tables show a set) become one rule that they must
 * all meet, as a set's rules must: their names joined by "and", their conditions by AND. Undefined when the text is
 * blank.
 */
export function ruleFromText(text: string, fallback: string): NewRuleText | undefined {
  const rules = text
    .split("; ")
    .map((part) => part.trim())
    .filter((part) => part !== "")
    .map((part) => oneRule(part, fallback));
  if (rules.length === 0) return undefined;
  if (rules.length === 1) return rules[0];
  return {
    name: rules.map((rule) => rule.name).join(" and "),
    condition: rules.map((rule) => `(${rule.condition})`).join(" AND "),
  };
}

/**
 * Reads each rule through the server's parser (`POST /api/rules/parse`), so a syntax error can be shown next to the
 * field it is in. Resolves to each failing field's message; empty when every rule reads.
 */
export async function ruleErrors(rules: Record<string, NewRuleText | undefined>): Promise<Record<string, string>> {
  const errors: Record<string, string> = {};
  await Promise.all(
    Object.entries(rules).map(async ([field, rule]) => {
      if (rule === undefined) return;
      try {
        await parseRule(rule);
      } catch (error) {
        if (!(error instanceof ApiError) || error.status !== 400) throw error;
        errors[field] = error.detail ?? error.title ?? error.message;
      }
    }),
  );
  return errors;
}
