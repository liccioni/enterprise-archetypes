import type { TimeOfDay } from "./api";

/** "07:00:00" as "07:00". */
export const hhmm = (time: TimeOfDay) => time.slice(0, 5);

/** A checklist's window, e.g. "07:00–09:00". */
export const checklistWindow = (checklist: { windowStart: TimeOfDay; windowEnd: TimeOfDay }) =>
  `${hhmm(checklist.windowStart)}–${hhmm(checklist.windowEnd)}`;
