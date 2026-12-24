import { describe, expect, it } from "vitest";
import { balanceDue, decimal, formatMoney, minorUnits } from "./money";

describe("minorUnits", () => {
  it("rounds half up on the decimal string", () => {
    expect(minorUnits({ amount: "12.5", currency: "GBP" }).units).toBe(1250n);
    expect(minorUnits({ amount: "10.005", currency: "GBP" }).units).toBe(1001n);
    expect(minorUnits({ amount: "10.004", currency: "GBP" }).units).toBe(1000n);
    expect(minorUnits({ amount: "-3.335", currency: "GBP" }).units).toBe(-334n);
  });

  it("uses the currency's own number of digits", () => {
    const yen = minorUnits({ amount: "7", currency: "JPY" });
    expect(yen.digits).toBe(0);
    expect(yen.units).toBe(7n);
    expect(minorUnits({ amount: "7.5", currency: "JPY" }).units).toBe(8n);
  });
});

describe("decimal", () => {
  it("gives the exact decimal string back", () => {
    expect(decimal({ units: 3173n, digits: 2, currency: "GBP" })).toBe("31.73");
    expect(decimal({ units: -5n, digits: 2, currency: "GBP" })).toBe("-0.05");
    expect(decimal({ units: 7n, digits: 0, currency: "JPY" })).toBe("7");
  });
});

describe("balanceDue", () => {
  it("rounds each side first, then subtracts", () => {
    const due = balanceDue({
      total: { amount: "10.005", currency: "GBP" },
      amountPaid: { amount: "0.004", currency: "GBP" },
    });
    expect(due?.units).toBe(1001n);
  });

  it("is null when either side is missing", () => {
    expect(balanceDue({ total: null, amountPaid: null })).toBeNull();
  });
});

describe("formatMoney", () => {
  it("shows a dash for none", () => {
    expect(formatMoney(null)).toBe("—");
    expect(formatMoney(undefined)).toBe("—");
  });

  it("formats a rounded amount as currency", () => {
    expect(formatMoney({ amount: "31.725", currency: "GBP" })).toContain("31.73");
  });
});
