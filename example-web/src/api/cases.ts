import { enc, getJson, send } from "./client";
import type {
  CaseSummary,
  CaseView,
  NewAction,
  NewCase,
  NewCommunication,
  NewOutcome,
  NewThread,
  NewThreadEnd,
} from "./types";

const caseUrl = (id: string) => `/api/cases/${enc(id)}`;

export const listCases = (raisedBy?: string) => getJson<CaseSummary[]>("/api/cases", { raisedBy });
export const getCase = (id: string) => getJson<CaseView>(caseUrl(id));
export const openCase = (request: NewCase) => send<CaseView>("POST", "/api/cases", request);
export const startThread = (caseId: string, request: NewThread) =>
  send<CaseView>("POST", `${caseUrl(caseId)}/threads`, request);
export const addCommunication = (caseId: string, topic: string, request: NewCommunication) =>
  send<CaseView>("POST", `${caseUrl(caseId)}/threads/${enc(topic)}/communications`, request);
export const addAction = (caseId: string, communicationId: string, request: NewAction) =>
  send<CaseView>("POST", `${caseUrl(caseId)}/communications/${enc(communicationId)}/actions`, request);
export const recordOutcome = (caseId: string, communicationId: string, index: number, request: NewOutcome) =>
  send<CaseView>(
    "POST",
    `${caseUrl(caseId)}/communications/${enc(communicationId)}/actions/${index}/outcomes`,
    request,
  );
/** Ends the thread now; the body is optional, naming the party that ended it. */
export const endThread = (caseId: string, topic: string, request: NewThreadEnd = {}) =>
  send<CaseView>("POST", `${caseUrl(caseId)}/threads/${enc(topic)}/end`, request);
export const closeCase = (caseId: string) => send<CaseView>("POST", `${caseUrl(caseId)}/close`);
