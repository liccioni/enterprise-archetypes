export function when(instant?: string | null): string {
  return instant ? new Date(instant).toLocaleString() : "—";
}

/** An enum constant as words: ACCEPT_PAYMENT becomes "accept payment". */
export function words(constant: string): string {
  return constant.toLowerCase().replaceAll("_", " ");
}
