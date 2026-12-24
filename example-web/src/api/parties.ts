import { enc, getJson, send } from "./client";
import type {
  AssignedResponsibilityView,
  Facts,
  NewAddress,
  NewParty,
  OrderSummary,
  PartyRow,
  PartyView,
  RoleTypeView,
  RoleView,
} from "./types";

export const listParties = (q?: string) => getJson<PartyRow[]>("/api/parties", { q });
export const findPartiesByName = (name: string) => getJson<PartyView[]>("/api/parties", { name });
export const getParty = (id: string) => getJson<PartyView>(`/api/parties/${enc(id)}`);
export const addParty = (request: NewParty) => send<PartyView>("POST", "/api/parties", request);
export const addAddress = (id: string, request: NewAddress) =>
  send<PartyView>("POST", `/api/parties/${enc(id)}/addresses`, request);
export const partyOrders = (id: string) => getJson<OrderSummary[]>("/api/orders", { partyId: id });

export const getCapabilities = (id: string) => getJson<Facts>(`/api/parties/${enc(id)}/capabilities`);
export const putCapabilities = (id: string, facts: Facts) =>
  send<Facts>("PUT", `/api/parties/${enc(id)}/capabilities`, facts);

export const partyRoles = (id: string) => getJson<RoleView[]>(`/api/parties/${enc(id)}/roles`);
export const giveRole = (id: string, type: string) => send<RoleView>("POST", `/api/parties/${enc(id)}/roles`, { type });
export const getRoleType = (name: string) => getJson<RoleTypeView>(`/api/role-types/${enc(name)}`);
export const giveResponsibility = (roleId: string, name: string) =>
  send<AssignedResponsibilityView>("POST", `/api/roles/${enc(roleId)}/responsibilities`, { name });
export const assess = (roleId: string, name: string, outcome: Facts) =>
  send<{ satisfied: boolean }>("POST", `/api/roles/${enc(roleId)}/responsibilities/${enc(name)}/assessment`, outcome);
