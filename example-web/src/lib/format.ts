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

/** A slot's time: its day and start, then its end time, e.g. "Tue, 6 Jan, 10:00–12:00" (in the browser's locale). */
export function slotTime(start: string, end: string): string {
  const day = new Date(start).toLocaleString(undefined, {
    weekday: "short",
    day: "numeric",
    month: "short",
    hour: "2-digit",
    minute: "2-digit",
  });
  return `${day}–${new Date(end).toLocaleTimeString(undefined, { hour: "2-digit", minute: "2-digit" })}`;
}

/** An instant's day in UTC, e.g. "1 Jan 2026": rates and orders are dated by instant, not local time. */
export function day(instant?: string | null): string {
  return instant
    ? new Date(instant).toLocaleDateString("en-GB", {
        day: "numeric",
        month: "short",
        year: "numeric",
        timeZone: "UTC",
      })
    : "—";
}
