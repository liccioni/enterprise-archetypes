import { enc, getJson, send } from "./client";
import type { CapacityManagerView, NewServiceInventory, NewSlotEvent, NewSlots, SlotView, StockView } from "./types";

export const listCapacityManagers = () => getJson<CapacityManagerView[]>("/api/capacity-managers");
export const trackService = (id: string, body: NewServiceInventory) =>
  send<StockView>("PUT", `/api/products/${enc(id)}/service-inventory`, body);
export const listSlots = (id: string) => getJson<SlotView[]>(`/api/products/${enc(id)}/slots`);
export const addSlots = (id: string, body: NewSlots) =>
  send<SlotView[]>("POST", `/api/products/${enc(id)}/slots`, body);
export const sendSlotEvent = (id: string, serial: string, body: NewSlotEvent) =>
  send<SlotView>("POST", `/api/products/${enc(id)}/slots/${enc(serial)}/events`, body);
