import type { NewAddress } from "../api/types";

/** What the address inputs of a form hold; every part may be blank. */
export interface AddressFields {
  line?: string;
  city?: string;
  postCode?: string;
  country?: string;
  phoneCountry?: string;
  phoneArea?: string;
  phoneNumber?: string;
  email?: string;
  /** What the addresses are used for, e.g. "home" or "head office". */
  uses?: string[];
}

/**
 * The addresses a form's values describe, as POST /api/parties takes them: postal when its line, city or post code
 * is filled, phone when its number is, email when given. Blank parts are left out, so the server says what is
 * missing rather than a half-filled address being dropped.
 */
export function addressesFrom(values: AddressFields): NewAddress[] {
  const text = (value?: string) => (value ?? "").trim() || undefined;
  const uses = values.uses;
  const addresses: NewAddress[] = [];
  const line = text(values.line);
  if (line || text(values.city) || text(values.postCode)) {
    addresses.push({
      kind: "GEOGRAPHIC",
      lines: line ? [line] : [],
      city: text(values.city),
      zipOrPostCode: text(values.postCode),
      country: text(values.country)?.toUpperCase(),
      uses,
    });
  }
  if (text(values.phoneNumber)) {
    addresses.push({
      kind: "TELECOM",
      countryCode: text(values.phoneCountry),
      nationalDirectDialingPrefix: "0",
      areaCode: text(values.phoneArea),
      number: text(values.phoneNumber),
      uses,
    });
  }
  if (text(values.email)) addresses.push({ kind: "EMAIL", emailAddress: text(values.email), uses });
  return addresses;
}
