import { getJson, send } from "./client";
import type {
  ConversionView,
  CurrencyView,
  ExchangeRateTypeView,
  ExchangeRateView,
  NewExchangeRate,
  NewExchangeRateType,
} from "./types";

export const listCurrencies = () => getJson<CurrencyView[]>("/api/currencies");
export const listRateTypes = () => getJson<ExchangeRateTypeView[]>("/api/exchange-rate-types");
export const addRateType = (request: NewExchangeRateType) =>
  send<ExchangeRateTypeView>("POST", "/api/exchange-rate-types", request);
export const listRates = () => getJson<ExchangeRateView[]>("/api/exchange-rates");
export const addRate = (request: NewExchangeRate) => send<ExchangeRateView>("POST", "/api/exchange-rates", request);
export const endRate = (id: string, validTo: string) =>
  send<ExchangeRateView>("POST", `/api/exchange-rates/${encodeURIComponent(id)}/end`, { validTo });
export const convert = (params: { amount: string; from: string; to: string; at?: string; type?: string }) =>
  getJson<ConversionView>("/api/conversions", params);
