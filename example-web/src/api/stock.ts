import { enc, getJson, send } from "./client";
import type { StockView } from "./types";

export const getStock = (id: string) => getJson<StockView>(`/api/products/${enc(id)}/stock`);
export const addStock = (id: string, count: number) =>
  send<StockView>("POST", `/api/products/${enc(id)}/stock`, { count });
