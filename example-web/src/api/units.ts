import { getJson, send } from "./client";
import type {
  ConversionView,
  ConvertedView,
  CostPerUnitView,
  NewConversion,
  NewUnit,
  RoundedView,
  UnitView,
} from "./types";

export const listUnits = () => getJson<UnitView[]>("/api/units");
export const addUnit = (request: NewUnit) => send<UnitView>("POST", "/api/units", request);
export const describeUnit = (unit: string) => getJson<UnitView>("/api/units/describe", { unit });
export const listConversions = () => getJson<ConversionView[]>("/api/unit-conversions");
export const addConversion = (request: NewConversion) => send<ConversionView>("POST", "/api/unit-conversions", request);
export const convertQuantity = (params: { amount: string; from: string; to: string }) =>
  getJson<ConvertedView>("/api/quantities/convert", params);
export const round = (params: {
  amount: string;
  strategy: string;
  digits?: string;
  roundingDigit?: string;
  step?: string;
}) => getJson<RoundedView>("/api/rounding", params);
export const costPerUnit = (params: { amount: string; currency: string; quantity: string; unit: string }) =>
  getJson<CostPerUnitView>("/api/cost-per-unit", params);
