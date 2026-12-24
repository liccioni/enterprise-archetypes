import { getJson } from "./client";
import type { RoleSummary } from "./types";

// The role endpoints sit with the party that plays the role: see parties.ts (partyRoles, giveRole, getRoleType,
// giveResponsibility, assess).
export {
  assess,
  getCapabilities,
  getRoleType,
  giveResponsibility,
  giveRole,
  partyRoles,
  putCapabilities,
} from "./parties";

/** The roles of one type, each with the party playing it. */
export const rolesOfType = (type: string) => getJson<RoleSummary[]>("/api/roles", { type });
