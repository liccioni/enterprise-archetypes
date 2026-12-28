import { enc, getJson } from "./client";
import type { MeasuredQuoteView, PriceView, ProductView } from "./types";

export const listProducts = () => getJson<ProductView[]>("/api/products");
export const getProduct = (id: string) => getJson<ProductView>(`/api/products/${enc(id)}`);
export const quote = (id: string, quantity: number) =>
  getJson<PriceView[]>(`/api/products/${enc(id)}/prices`, { quantity });
export const measuredQuote = (id: string, amount: string, unit: string) =>
  getJson<MeasuredQuoteView>(`/api/products/${enc(id)}/measured-quote`, { amount, unit });
