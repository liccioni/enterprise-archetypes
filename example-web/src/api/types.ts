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
  /** For a product sold by measure, what one preferred unit costs at this price, e.g. "£3.00 per m". */
  perUnit?: string | null;
}

export interface ProductView {
  id: string;
  name: string;
  description: string | null;
  prices: PriceView[];
  /** How the product is sold by measure (Phase 18b); null or absent for one counted in items. */
  measure?: MeasureView | null;
}

// ---- units (Phase 18b) ----

/** A unit: the reference that names it, the library's name and symbol (display), definition and system. */
export interface UnitView {
  symbol: string;
  name: string;
  display: string;
  definition: string | null;
  system: string | null;
}

export interface NewUnit {
  name: string;
  symbol: string;
  definition?: string;
}

export interface ConversionView {
  source: UnitView;
  target: UnitView;
  factor: string;
}

export interface NewConversion {
  source: string;
  target: string;
  factor: string;
}

export interface QuantityView {
  amount: string;
  unit: string;
}

export interface ConvertedView {
  quantity: QuantityView;
  converted: QuantityView;
  factor: string;
}

export interface RoundedView {
  amount: string;
  strategy: string;
  rounded: string;
}

export interface CostPerUnitView {
  cost: MoneyView;
  unit: UnitView;
  text: string;
}

export interface MeasureView {
  preferred: UnitView;
  possible: UnitView[];
}

export interface MeasuredQuoteView {
  quantity: QuantityView;
  inPreferred: QuantityView;
  price: PriceView;
  cost: MoneyView;
  costPerUnit: string;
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
  /** Carried over when the line is amended (Phase 17). */
  taxes: NewTax[];
  /** Who receives this line, when it differs from the order's receiver; kept when the line is amended. */
  receiver?: PartyRef | null;
}

export interface NewTax {
  type: string;
  rate: string;
}

/** A discount in force (§9.17). */
export interface DiscountView {
  kind: "PERCENTAGE" | "MONETARY";
  percentage: string | null;
  amount: MoneyView | null;
  reason: string | null;
}

/** One event in an order's audit trail (Phase 17), in trail order. */
export interface HistoryEntry {
  index: number;
  /** The library's event class without "Event", e.g. "Despatch", "AmendOrderLine". */
  type: string;
  summary: string;
  /** A despatch's, delivery's or invoice's identifier; null for other events. */
  identifier: string | null;
  /** The lines a correction against this event can name; empty when it takes none. */
  lines: string[];
  /** A receipt's lines not yet assessed; empty for other events. */
  unassessed: string[];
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
  /** What became of each stock-tracked product on a sales order; empty when none is tracked. */
  stock: OrderStockView[];
  discounts: DiscountView[];
  /** The total less discounts: what the balance is worked out from. */
  discountedTotal: MoneyView | null;
  amountInvoiced: MoneyView | null;
  termsAndConditions: string | null;
  orderReceiver: PartyRef | null;
  history: HistoryEntry[];
  /** With ?currency=, the totals in that currency (Phase 18a); otherwise null. */
  converted: ConvertedTotals | null;
}

/**
 * An order's totals in another currency at the untyped rate valid when the order was created; with no such rate, the
 * rate and amounts are null.
 */
export interface ConvertedTotals {
  currency: string;
  rate: string | null;
  rateValidFrom: string | null;
  total: MoneyView | null;
  discountedTotal: MoneyView | null;
  amountInvoiced: MoneyView | null;
  amountPaid: MoneyView | null;
  balance: MoneyView | null;
}

/** A registered currency (Phase 18a). */
export interface CurrencyView {
  code: string;
  name: string;
  symbol: string;
  minorUnitSymbol: string | null;
  ratio: string;
}

export interface ExchangeRateTypeView {
  identifier: string;
  description: string | null;
  validFrom: string | null;
  validTo: string | null;
}

export interface NewExchangeRateType {
  identifier: string;
  description?: string;
}

/** An exchange rate (§11.8.2); type null for an untyped rate, id null for a currency's rate to itself. */
export interface ExchangeRateView {
  id: string | null;
  from: string;
  to: string;
  rate: string;
  validFrom: string | null;
  validTo: string | null;
  type: string | null;
}

export interface NewExchangeRate {
  from: string;
  to: string;
  rate: string;
  validFrom?: string;
  validTo?: string;
  type?: string;
}

export interface ConversionView {
  amount: MoneyView;
  converted: MoneyView;
  rate: ExchangeRateView;
}

/** How a payment was made (§11.10): a card only ever by its last four digits. */
export type NewPaymentMethod =
  | { type: "CASH" }
  | {
      type: "CHEQUE";
      chequeNumber: string;
      accountName: string;
      accountNumber: string;
      bankName: string;
      bankAddress: string;
      bankIdentificationNumber: string;
      payee: string;
      dateWritten?: string;
    }
  | { type: "CARD"; association: string; last4: string; nameOnCard: string; expiry: string; billingAddress: string };

/** One stock-tracked product on a sales order (Phase 16). */
export interface OrderStockView {
  product: string;
  state: "RESERVED" | "WAITING" | "FULFILLED" | "CANCELLED";
  serials: string[];
  /** 1-based, among the requests waiting for the same product; null unless WAITING. */
  waitingPosition: number | null;
  /** The booked slots of a reserved service (Phase 16b); empty for goods. */
  slots: BookedSlot[];
}

export type SlotStatus = "SCHEDULED" | "EXECUTING" | "COMPLETED" | "CANCELLED";

export interface BookedSlot {
  serial: string;
  scheduledStart: string;
  scheduledEnd: string;
  status: SlotStatus;
}

/** One slot of a service (Phase 16b). */
export interface SlotView {
  serial: string;
  scheduledStart: string;
  scheduledEnd: string;
  status: SlotStatus;
  start: string | null;
  end: string | null;
  booking: { reservationId: string; orderId: string } | null;
  onSale: boolean;
}

export interface CapacityManagerView {
  name: string;
  description: string;
}

export interface NewServiceInventory {
  capacityManager: string | null;
  cancellation: { name: string; condition: string } | null;
}

export interface NewSlots {
  start: string;
  minutes: number;
  count: number;
  everyMinutes?: number;
}

export type NewSlotEvent =
  { type: "RESCHEDULE"; start: string; end: string } | { type: "START" } | { type: "COMPLETE" } | { type: "CANCEL" };

/** A product's stock (`GET /api/products/{id}/stock`). */
export interface StockView {
  tracked: boolean;
  /** null while untracked. */
  kind: "GOODS" | "SERVICE" | null;
  available: number;
  reserved: number;
  onOrder: number;
  needsRestock: boolean;
  reorderLevel: number | null;
  /** A service's scheduled, unbooked slots not yet on sale (Phase 16b); 0 for goods. */
  heldBack: number;
  /** What the service's capacity manager releases; null for goods or when every slot is on sale. */
  releasedBy: string | null;
  instances: { serial: string; status: "AVAILABLE" | "RESERVED" }[];
  waitingList: { requestId: string; requester: string; number: number; received: string }[];
}

/** One row of `GET /api/orders`. */
export interface OrderSummary {
  id: string;
  status: string;
  purchaser: PartyRef | null;
  /** Before discounts, as on the order page. */
  total: MoneyView | null;
  dateCreated: string;
  /** What the order comes to after discounts: what the lists show. */
  discountedTotal: MoneyView | null;
}

export interface About {
  version: string;
  commit: string;
  startedAt: string;
  /** How orders reach the stock: "direct" or "events". */
  inventoryWiring: string;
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
  type:
    | "OPEN"
    | "DESPATCH"
    | "ACCEPT_PAYMENT"
    | "RECEIPT"
    | "CLOSE"
    | "CANCEL"
    | "DISCOUNT"
    | "INVOICE"
    | "MAKE_PAYMENT"
    | "MAKE_REFUND"
    | "ACCEPT_REFUND"
    | "AMEND_LINE"
    | "AMEND_PARTY"
    | "AMEND_TERMS";
  despatchIdentifier?: string;
  lines?: { line: string; quantity: number }[];
  amount?: string;
  currency?: string;
  reason?: string;
  discounts?: NewDiscount[];
  /** DISCOUNT: false withdraws every discount. */
  add?: boolean;
  /** INVOICE: an ISO date. */
  due?: string;
  line?: string;
  target?: string;
  newLine?: { productType: string; quantity: number; taxes: NewTax[] };
  role?: string;
  party?: string;
  terms?: string;
  /** The payment events: how the payment was made, if recorded. */
  method?: NewPaymentMethod;
}

export interface NewDiscount {
  kind: "PERCENTAGE" | "MONETARY";
  percentage?: string;
  amount?: string;
  currency?: string;
  reason?: string;
}

export interface NewRejection {
  event: string;
  line: string;
  count: number;
  reason?: string;
}

export interface NewAssessment {
  event: string;
  line: string;
}

export interface NewReturn {
  event: number;
  items: { line: string; reason?: string }[];
}

export interface NewRuleText {
  name: string;
  condition: string;
}

/** Facts as `PUT /api/parties/{id}/capabilities` and the assessment take them: a name to number, boolean or ISO date. */
export type Facts = Record<string, number | boolean | string>;

// ---- customer service cases (CaseView.java, CaseSummaryView.java, New*.java) ----

export type Channel = "EMAIL" | "PHONE" | "POSTAL";

/** A role with the party playing it. */
export interface RoleRef {
  id: string;
  type: string;
  partyId: string;
  partyName: string;
}

/** `GET /api/roles?type=` */
export type RoleSummary = RoleRef;

export interface CaseSummary {
  id: string;
  title: string;
  priority: string;
  raisedBy: RoleRef;
  caseManager: RoleRef;
  open: boolean;
  start: string;
  threads: number;
}

export interface SignatureView {
  partyId: string;
  partyName: string;
  when: string;
  reason: string | null;
}

export interface OutcomeView {
  description: string;
  reason: string | null;
}

export interface ActionView {
  description: string;
  reason: string | null;
  status: "PENDING" | "OPEN" | "CLOSED";
  start: string;
  end: string | null;
  initiator: SignatureView | null;
  approvers: SignatureView[];
  possibleOutcomes: OutcomeView[];
  actualOutcomes: OutcomeView[];
}

/** Exactly one of `dateSent` (a representative started it) and `dateReceived` (the customer side did) is set. */
export interface CommunicationView {
  id: string;
  supplier: RoleRef;
  client: RoleRef;
  participants: RoleRef[];
  from: string;
  to: string;
  dateSent: string | null;
  dateReceived: string | null;
  initiatedByCustomerSide: boolean;
  content: string;
  outcome: string | null;
  previous: string | null;
  routing: { reason: string; isEscalation: boolean } | null;
  actions: ActionView[];
}

export interface ThreadView {
  topicName: string;
  briefDescription: string;
  open: boolean;
  start: string;
  end: string | null;
  terminator: SignatureView | null;
  communications: CommunicationView[];
}

export interface CaseView {
  id: string;
  title: string;
  briefDescription: string;
  priority: string;
  raisedBy: RoleRef;
  caseManager: RoleRef;
  open: boolean;
  start: string;
  end: string | null;
  threads: ThreadView[];
}

export interface NewCommunication {
  supplier: string;
  client: string;
  participants?: string[];
  channel: Channel;
  content: string;
  outcome?: string;
  previous?: string;
  routing?: { reason: string; isEscalation: boolean };
}

export interface NewCase {
  title: string;
  briefDescription: string;
  raisedBy: string;
  caseManager: string;
  priority: string;
  topicName: string;
  topicDescription: string;
  first: NewCommunication;
}

export interface NewThread {
  topicName: string;
  briefDescription: string;
  first: NewCommunication;
}

export interface NewAction {
  description: string;
  reason?: string;
  initiator?: string;
}

export interface NewOutcome {
  description: string;
  reason?: string;
}

export interface NewThreadEnd {
  terminator?: string;
}
