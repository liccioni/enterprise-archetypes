import type { MoneyView } from "../api/types";

/** An amount in a currency's smallest unit, with how many decimal digits that unit is (2 for pounds, 0 for yen). */
export interface Minor {
  units: bigint;
  digits: number;
  currency: string;
}

// The API's amounts are exact and unrounded (MoneyView); rounding for display is the page's policy: half up to the
// currency's minor unit, done on the decimal string so no binary float rounds 31.725 down.
export function minorUnits(view: MoneyView): Minor {
  const digits =
    new Intl.NumberFormat("en", { style: "currency", currency: view.currency }).resolvedOptions()
      .maximumFractionDigits ?? 2;
  const negative = view.amount.startsWith("-");
  const [whole = "0", fraction = ""] = view.amount.replace("-", "").split(".");
  const padded = fraction.padEnd(digits + 1, "0");
  let units = BigInt(whole + padded.slice(0, digits));
  if (Number(padded.charAt(digits)) >= 5) units += 1n;
  return { units: negative ? -units : units, digits, currency: view.currency };
}

export function formatMinor({ units, digits, currency }: Minor): string {
  return new Intl.NumberFormat(undefined, { style: "currency", currency }).format(Number(units) / 10 ** digits);
}

export function formatMoney(view: MoneyView | null | undefined): string {
  return view ? formatMinor(minorUnits(view)) : "—";
}

/**
 * Total after discounts less paid, each rounded first, as a customer would be asked for it; null if it can't be worked
 * out. An order list row has no discounted total, so its total stands in.
 */
export function balanceDue(order: {
  total: MoneyView | null;
  discountedTotal?: MoneyView | null;
  amountPaid: MoneyView | null;
}): Minor | null {
  const due = order.discountedTotal ?? order.total;
  if (!due || !order.amountPaid) return null;
  const total = minorUnits(due);
  return { ...total, units: total.units - minorUnits(order.amountPaid).units };
}

/** Minor units back to the exact decimal string the API takes, e.g. 3173n with 2 digits is "31.73". */
export function decimal({ units, digits }: Minor): string {
  const negative = units < 0n;
  const text = (negative ? -units : units).toString().padStart(digits + 1, "0");
  const whole = digits === 0 ? text : `${text.slice(0, -digits)}.${text.slice(-digits)}`;
  return (negative ? "-" : "") + whole;
}
