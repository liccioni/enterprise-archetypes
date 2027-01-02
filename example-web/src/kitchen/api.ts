import { enc, getJson, send } from "../api/client";

/** Every kitchen endpoint is under this prefix (example-kitchen's `kitchen.web` controllers). */
const KITCHEN = "/api/kitchen/";

/** A time of day as the server writes a `LocalTime`, e.g. "07:00:00". */
export type TimeOfDay = string;
/** A date as the server writes a `LocalDate`, e.g. "2027-01-05". */
export type IsoDate = string;
/** An instant, e.g. "2027-01-05T07:30:00Z". */
export type Instant = string;

export interface SiteSummaryView {
  id: string;
  party: string;
  name: string;
  business: string;
  businessName: string;
  timeZone: string;
}

/** Someone employed at a site, with the names of every role type they hold. */
export interface StaffView {
  party: string;
  name: string;
  roles: string[];
}

export interface SiteView extends SiteSummaryView {
  staff: StaffView[];
  checklists: ChecklistView[];
}

/** One check; `rule` is the responsibility's conditions of satisfaction as the Rules page's rule-set JSON. */
export interface CheckView {
  id: string;
  position: number;
  label: string;
  responsibility: string;
  rule: unknown;
}

export interface ChecklistView {
  id: string;
  site: string;
  name: string;
  windowStart: TimeOfDay;
  windowEnd: TimeOfDay;
  roleType: string;
  createdOn: IsoDate;
  checks: CheckView[];
}

/** A reading is a number (a variable) or a boolean (a proposition). */
export type Readings = Record<string, number | boolean>;

/**
 * One check's result. `explanation` is the library's explanation (`{ result, rules: [...] }`, as the Rules page shows
 * it) or, for a reading the run lacked, `{ missing, message }`.
 */
export interface CheckResultView {
  check: string;
  position: number;
  label: string;
  responsibility: string;
  passed: boolean;
  explanation: unknown;
}

export interface RunView {
  id: string;
  checklist: string;
  businessDate: IsoDate;
  recordedBy: string;
  recordedByName: string;
  recordedAt: Instant;
  late: boolean;
  readings: Readings;
  signedOffBy: string | null;
  signedOffByName: string | null;
  signedOffAt: Instant | null;
  checks: CheckResultView[];
}

export type ChecklistStatusName = "due" | "done" | "failed" | "late" | "missed";

export interface ChecklistStatus {
  id: string;
  name: string;
  windowStart: TimeOfDay;
  windowEnd: TimeOfDay;
  status: ChecklistStatusName;
  lateAndFailed: boolean;
  /** Today's run, if any. */
  run: string | null;
}

export interface SiteOverview {
  id: string;
  party: string;
  name: string;
  timeZone: string;
  /** The date at the site, in its time zone. */
  today: IsoDate;
  openAlerts: number;
  checklists: ChecklistStatus[];
}

export interface OverviewView {
  sites: SiteOverview[];
}

export type AlertKind = "FAILED_CHECK" | "MISSED_WINDOW";

/** An alert. Its note is what it said when raised until someone resolves it, then theirs. */
export interface AlertView {
  id: string;
  site: string;
  siteName: string;
  kind: AlertKind;
  checklist: string;
  checklistName: string;
  businessDate: IsoDate;
  run: string | null;
  failedChecks: string[];
  raisedAt: Instant;
  open: boolean;
  resolvedAt: Instant | null;
  resolvedBy: string | null;
  resolvedByName: string | null;
  note: string;
}

/** One run's reading of a variable on its business date. */
export interface ReadingPoint {
  date: IsoDate;
  value: number;
}

export interface NewSite {
  business: string;
  organization: string;
  timeZone: string;
}

export interface NewCheck {
  label: string;
  responsibility: string;
}

export interface NewChecklist {
  site: string;
  name: string;
  windowStart: TimeOfDay;
  windowEnd: TimeOfDay;
  roleType: string;
  checks: NewCheck[];
}

export interface NewRun {
  recordedBy: string;
  readings: Readings;
}

/** The react-query keys of the kitchen, so a change can invalidate what it affects. */
export const kitchenKeys = {
  all: ["kitchen"] as const,
  overview: () => ["kitchen", "overview"] as const,
  sites: () => ["kitchen", "sites"] as const,
  site: (id: string) => ["kitchen", "site", id] as const,
  checklist: (id: string) => ["kitchen", "checklist", id] as const,
  runs: (checklistId: string) => ["kitchen", "runs", checklistId] as const,
  run: (id: string) => ["kitchen", "run", id] as const,
  alerts: (filter: { site?: string; open?: boolean } = {}) => ["kitchen", "alerts", filter] as const,
  readings: (site: string, variable: string, from?: IsoDate, to?: IsoDate) =>
    ["kitchen", "readings", site, variable, from ?? null, to ?? null] as const,
};

export const listSites = () => getJson<SiteSummaryView[]>(`${KITCHEN}sites`);

/** A site with its staff and checklists. Looking raises the site's missed-window alerts. */
export const getSite = (id: string) => getJson<SiteView>(`${KITCHEN}sites/${enc(id)}`);

export const addSite = (site: NewSite) => send<SiteView>("POST", `${KITCHEN}sites`, site);

export const employ = (siteId: string, party: string) =>
  send<StaffView>("POST", `${KITCHEN}sites/${enc(siteId)}/staff`, { party });

export const createChecklist = (checklist: NewChecklist) =>
  send<ChecklistView>("POST", `${KITCHEN}checklists`, checklist);

export const getChecklist = (id: string) => getJson<ChecklistView>(`${KITCHEN}checklists/${enc(id)}`);

/** A checklist's runs, newest business date first. */
export const listRuns = (checklistId: string) => getJson<RunView[]>(`${KITCHEN}checklists/${enc(checklistId)}/runs`);

export const recordRun = (checklistId: string, run: NewRun) =>
  send<RunView>("POST", `${KITCHEN}checklists/${enc(checklistId)}/runs`, run);

export const getRun = (id: string) => getJson<RunView>(`${KITCHEN}runs/${enc(id)}`);

export const signOff = (runId: string, party: string) =>
  send<RunView>("POST", `${KITCHEN}runs/${enc(runId)}/sign-off`, { party });

/** Every site with today's checklist statuses. Looking raises missed-window alerts. */
export const getOverview = () => getJson<OverviewView>(`${KITCHEN}overview`);

/** Alerts, open first, then the newest business date; for one site and/or only open ones if given. */
export const listAlerts = (filter: { site?: string; open?: boolean } = {}) =>
  getJson<AlertView[]>(`${KITCHEN}alerts`, { site: filter.site, open: filter.open?.toString() });

export const resolveAlert = (alertId: string, party: string, note: string) =>
  send<AlertView>("POST", `${KITCHEN}alerts/${enc(alertId)}/resolve`, { party, note });

/** A variable's readings at a site, oldest first; the server defaults to the last 30 days. */
export const getReadings = (site: string, variable: string, from?: IsoDate, to?: IsoDate) =>
  getJson<ReadingPoint[]>(`${KITCHEN}readings`, { site, variable, from, to });
