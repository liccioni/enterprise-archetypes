import { notifications } from "@mantine/notifications";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import type { OrderView } from "../api/types";

/**
 * A change to an order through the API: on success the answer replaces the cached order, the order list and stock are
 * refreshed (an event can move stock), and a notification says what was done.
 */
export function useOrderChange<T>(orderId: string, call: (input: T) => Promise<OrderView>, done: (input: T) => string) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: call,
    onSuccess: async (updated, input) => {
      queryClient.setQueryData(["order", orderId], updated);
      await queryClient.invalidateQueries({ queryKey: ["order", orderId] });
      await queryClient.invalidateQueries({ queryKey: ["orders"] });
      await queryClient.invalidateQueries({ queryKey: ["stock"] });
      notifications.show({ message: done(input), color: "green" });
    },
  });
}
