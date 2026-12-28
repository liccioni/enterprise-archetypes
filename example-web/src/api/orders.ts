import { enc, getJson, send } from "./client";
import type { NewAssessment, NewOrder, NewOrderEvent, NewRejection, NewReturn, OrderSummary, OrderView } from "./types";

export const listOrders = () => getJson<OrderSummary[]>("/api/orders");
export const getOrder = (id: string, currency?: string) => getJson<OrderView>(`/api/orders/${enc(id)}`, { currency });
export const placeOrder = (request: NewOrder) => send<OrderView>("POST", "/api/orders", request);
export const sendOrderEvent = (id: string, event: NewOrderEvent) =>
  send<OrderView>("POST", `/api/orders/${enc(id)}/events`, event);
export const sendRejection = (id: string, request: NewRejection) =>
  send<OrderView>("POST", `/api/orders/${enc(id)}/rejections`, request);
export const sendAssessment = (id: string, request: NewAssessment) =>
  send<OrderView>("POST", `/api/orders/${enc(id)}/assessments`, request);
export const sendReturn = (id: string, request: NewReturn) =>
  send<OrderView>("POST", `/api/orders/${enc(id)}/returns`, request);
