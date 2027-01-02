import { Badge } from "@mantine/core";
import type { ChecklistStatus, ChecklistStatusName } from "./api";

const COLOURS: Record<ChecklistStatusName, string> = {
  due: "blue",
  done: "green",
  failed: "red",
  late: "orange",
  missed: "red",
};

/** A checklist's status today as a coloured badge; a late run that also failed says both. */
export function StatusBadge({ status }: { status: Pick<ChecklistStatus, "status" | "lateAndFailed"> }) {
  const failedToo = status.status === "late" && status.lateAndFailed;
  return (
    <Badge color={failedToo ? "red" : COLOURS[status.status]} variant="light">
      {failedToo ? "late, failed" : status.status}
    </Badge>
  );
}
