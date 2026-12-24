import { enc, getJson } from "./client";
import type { PriceView, ProductView } from "./types";

export const listProducts = () => getJson<ProductView[]>("/api/products");
export const getProduct = (id: string) => getJson<ProductView>(`/api/products/${enc(id)}`);
export const quote = (id: string, quantity: number) =>
  getJson<PriceView[]>(`/api/products/${enc(id)}/prices`, { quantity });
