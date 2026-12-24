import { notifications } from "@mantine/notifications";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import type { CaseView } from "../api/types";

/**
 * A change to case `caseId`: the case it returns replaces the one shown, the case lists refresh, and a
 * notification says `message`. `onDone` runs after that (e.g. to close the form).
 */
export function useCaseChange<V>(
  caseId: string,
  change: (values: V) => Promise<CaseView>,
  message: string,
  onDone?: () => void,
) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: change,
    onSuccess: async (updated) => {
      queryClient.setQueryData(["case", caseId], updated);
      await queryClient.invalidateQueries({ queryKey: ["cases"] });
      notifications.show({ message, color: "green" });
      onDone?.();
    },
  });
}
