// These mirror the Java views in example-spring (web/*View.java) field for field; instants are ISO-8601 strings.

export interface MoneyView {
  /** An exact, unrounded decimal string; rounding for display is lib/money.ts's job. */
  amount: string;
  currency: string;
}

export interface AddressView {
  kind: "GEOGRAPHIC" | "TELECOM" | "EMAIL" | "WEB_PAGE";
  text: string;
  uses: string[];
  validFrom: string | null;
  validTo: string | null;
}

export interface RegisteredIdentifierView {
  identifier: string;
  type: string;
  registrationAuthority: string;
}

export interface PartyView {
  id: string;
  kind: "PERSON" | "ORGANIZATION";
  name: string;
  description: string | null;
  registeredIdentifiers: RegisteredIdentifierView[];
  addresses: AddressView[];
}

/** One row of `GET /api/parties`: no identifiers, plus the names of the roles the party plays. */
export interface PartyRow {
  id: string;
  kind: "PERSON" | "ORGANIZATION";
  name: string;
  description: string | null;
  addresses: AddressView[];
  roles: string[];
}

export interface AssignedResponsibilityView {
  name: string;
  description: string | null;
  mandatory: boolean;
  validFrom: string | null;
  validTo: string | null;
  signedBy: string | null;
  signedAt: string | null;
  reason: string | null;
}

export interface RelationshipView {
  client: string;
  supplier: string;
  type: string;
}

export interface RoleView {
  id: string;
  party: string;
  type: string;
  responsibilities: AssignedResponsibilityView[];
  relationships: RelationshipView[];
}

export interface ResponsibilityView {
  name: string;
  description: string | null;
  conditions: RuleSetJson | null;
  requirements: RuleSetJson | null;
}

export interface RoleTypeView {
  name: string;
  description: string | null;
  playedBy: string[];
  requirements: RuleSetJson | null;
  mandatory: ResponsibilityView[];
  optional: ResponsibilityView[];
}

// ---- rules (RuleSetJson.java) ----

export type RuleTerm =
  | { type: "proposition"; name: string }
  | { type: "variable"; name: string }
  | { type: "operator"; operator: string }
  | { type: "number"; value: string }
  | { type: "date"; value: string };

export interface RuleJson {
  name: string;
  terms: RuleTerm[];
}

export interface SignatureJson {
  partyIdentifier: string;
  when: string;
  reason: string | null;
  authentication?: unknown;
}

export interface RuleOverrideJson {
  ruleName: string;
  override: boolean;
  why: string;
  when: string;
  raisedBy: SignatureJson;
  authorizedBy: SignatureJson[];
}

export interface RuleSetJson {
  name: string;
  rules: RuleJson[];
  ruleOverrides: RuleOverrideJson[];
}

/** A rule context as `POST /api/rules/evaluate` takes it (RuleContextJson.java). */
export type RuleElementJson =
  | { type: "proposition"; name: string; value: boolean }
  | { type: "number"; name: string; value: string }
  | { type: "date"; name: string; value: string };

export interface RuleContextJson {
  name: string;
  elements: RuleElementJson[];
  ruleOverrides: RuleOverrideJson[];
}

export interface RuleStep {
  position: number;
  /** A proposition's truth, or a number's or date's value as a string. */
  value: boolean | string;
}

export interface RuleOutcome {
  name: string;
  value: boolean;
  override: { why: string; raisedBy: string } | null;
  steps: RuleStep[] | null;
}

export interface RuleEvaluation {
  result: boolean;
  rules: RuleOutcome[];
}

export interface SavedRuleSet {
  id: string;
  name: string;
  savedAt: string;
  /** Present when one rule set is fetched or saved, absent in the list. */
  ruleSet?: RuleSetJson;
}

// ---- products ----

export interface PriceView {
  amount: MoneyView;
  validFrom: string | null;
  validTo: string | null;
  preconditions: RuleSetJson | null;
}

export interface ProductView {
  id: string;
  name: string;
  description: string | null;
  prices: PriceView[];
}

// ---- orders ----

export interface PartyRef {
  id: string | null;
  name: string;
}

export interface LineView {
  id: string;
  productType: string;
  description: string | null;
  numberOrdered: number;
  numberOutstanding: number;
  unitPrice: MoneyView;
}

export interface OrderView {
  id: string;
  kind: "SALES" | "PURCHASE";
  status: string;
  dateCreated: string;
  salesChannel: string | null;
  parties: Record<string, PartyRef>;
  lines: LineView[];
  total: MoneyView | null;
  amountPaid: MoneyView | null;
  balance: MoneyView | null;
}

/** One row of `GET /api/orders`. */
export interface OrderSummary {
  id: string;
  status: string;
  purchaser: PartyRef | null;
  total: MoneyView | null;
  dateCreated: string;
}

export interface About {
  version: string;
  commit: string;
  startedAt: string;
}

// ---- requests ----

export interface NewAddress {
  kind: "GEOGRAPHIC" | "TELECOM" | "EMAIL" | "WEB_PAGE";
  lines?: string[];
  city?: string;
  regionOrState?: string;
  zipOrPostCode?: string;
  /** ISO alpha-2 code of a geographic address's country. */
  country?: string;
  countryCode?: string;
  nationalDirectDialingPrefix?: string;
  areaCode?: string;
  number?: string;
  extension?: string;
  physicalType?: string;
  emailAddress?: string;
  url?: string;
  uses?: string[];
  validFrom?: string | null;
  validTo?: string | null;
}

export interface NewParty {
  id?: string;
  kind: "PERSON" | "ORGANIZATION";
  name?: string;
  nameUse?: string;
  prefixes?: string[];
  givenName?: string;
  middleNames?: string[];
  familyName?: string;
  preferredName?: string;
  suffixes?: string[];
  nameUses?: string[];
  gender?: string;
  dateOfBirth?: string;
  description?: string;
  registeredIdentifiers?: {
    identifier: string;
    type: string;
    registrationAuthority: string;
    validFrom?: string | null;
    validTo?: string | null;
  }[];
  addresses?: NewAddress[];
}

export interface NewOrder {
  kind: "SALES" | "PURCHASE";
  salesChannel?: string | null;
  /** Party id by role in the order: VENDOR, PAYMENT_RECEIVER, ORDER_INITIATOR, PURCHASER, ... */
  parties?: Record<string, string>;
  orderReceiver?: string;
  lines: { productType: string; quantity: number; taxes?: { type: string; rate: string }[] }[];
}

export interface NewOrderEvent {
  type: "OPEN" | "DESPATCH" | "ACCEPT_PAYMENT" | "CLOSE" | "CANCEL";
  despatchIdentifier?: string;
  lines?: { line: string; quantity: number }[];
  amount?: string;
  currency?: string;
  reason?: string;
}

export interface NewRuleText {
  name: string;
  condition: string;
}

/** Facts as `PUT /api/parties/{id}/capabilities` and the assessment take them: a name to number, boolean or ISO date. */
export type Facts = Record<string, number | boolean | string>;
