import type { Facts } from "../api/types";

/** Facts typed as "age=34, driver=true, hired=2026-01-01T00:00:00Z": numbers, true/false or ISO date-times. */
export function parseFacts(text: string): Facts {
  const facts: Facts = {};
  for (const pair of text
    .split(",")
    .map((p) => p.trim())
    .filter((p) => p)) {
    const [name = "", ...rest] = pair.split("=");
    const value = rest.join("=").trim();
    if (!name.trim() || !value) throw new Error(`write each fact as name=value: “${pair}”`);
    facts[name.trim()] =
      value === "true" ? true : value === "false" ? false : /^-?\d+(\.\d+)?$/.test(value) ? Number(value) : value;
  }
  return facts;
}

export function factsText(facts: Facts): string {
  return Object.entries(facts)
    .map(([name, value]) => `${name}=${value}`)
    .join(", ");
}
