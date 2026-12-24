import { enc, getJson, send } from "./client";
import type { NewOrder, NewOrderEvent, OrderSummary, OrderView } from "./types";

export const listOrders = () => getJson<OrderSummary[]>("/api/orders");
export const getOrder = (id: string) => getJson<OrderView>(`/api/orders/${enc(id)}`);
export const placeOrder = (request: NewOrder) => send<OrderView>("POST", "/api/orders", request);
export const sendOrderEvent = (id: string, event: NewOrderEvent) =>
  send<OrderView>("POST", `/api/orders/${enc(id)}/events`, event);
