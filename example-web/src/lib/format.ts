export function when(instant?: string | null): string {
  return instant ? new Date(instant).toLocaleString() : "—";
}

/** An enum constant as words: ACCEPT_PAYMENT becomes "accept payment". */
export function words(constant: string): string {
  return constant.toLowerCase().replaceAll("_", " ");
}

/** When something applies: "always", or its from and to instants with "…" for an open end. */
export function period(applies: { validFrom: string | null; validTo: string | null }): string {
  if (!applies.validFrom && !applies.validTo) return "always";
  return `${applies.validFrom ? when(applies.validFrom) : "…"} to ${applies.validTo ? when(applies.validTo) : "…"}`;
}
