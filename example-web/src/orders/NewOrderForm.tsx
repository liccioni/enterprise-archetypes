import { Button, Group, NumberInput, Select, Stack, TextInput } from "@mantine/core";
import { useForm } from "@mantine/form";
import { notifications } from "@mantine/notifications";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useNavigate } from "react-router";
import { placeOrder } from "../api/orders";
import { listParties } from "../api/parties";
import { listProducts } from "../api/products";
import type { NewOrder } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";

interface Values {
  vendor: string | null;
  customer: string | null;
  product: string | null;
  quantity: number | string;
  vat: string;
  channel: string;
}

function requestFrom(values: Values): NewOrder {
  const vendor = values.vendor ?? "";
  const customer = values.customer ?? "";
  return {
    kind: "SALES",
    salesChannel: values.channel.trim() || null,
    parties: { VENDOR: vendor, PAYMENT_RECEIVER: vendor, ORDER_INITIATOR: customer, PURCHASER: customer },
    orderReceiver: customer,
    lines: [
      {
        productType: values.product ?? "",
        quantity: Number(values.quantity),
        taxes: [{ type: "VAT", rate: values.vat.trim() }],
      },
    ],
  };
}

/** The place-an-order form (one line, a sales order); `onDone` runs once it is placed, before opening it. */
export function NewOrderForm({ onDone, customerId }: { onDone: () => void; customerId?: string }) {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const parties = useQuery({ queryKey: ["parties"], queryFn: () => listParties() });
  const products = useQuery({ queryKey: ["products"], queryFn: listProducts });
  const form = useForm<Values>({
    validateInputOnBlur: true,
    validateInputOnChange: true,
    initialValues: { vendor: null, customer: customerId ?? null, product: null, quantity: 1, vat: "17.5", channel: "" },
    validate: {
      vendor: (v) => (v ? null : "Choose the vendor"),
      customer: (v) => (v ? null : "Choose the customer"),
      product: (v) => (v ? null : "Choose the product"),
      quantity: (v) =>
        typeof v === "number" && Number.isInteger(v) && v >= 1 ? null : "Enter a quantity of at least 1",
      vat: (v) => (v.trim() === "" || Number.isNaN(Number(v)) ? "Enter the VAT rate as a percentage, e.g. 17.5" : null),
    },
  });
  const place = useMutation({
    mutationFn: (values: Values) => placeOrder(requestFrom(values)),
    onSuccess: async (order) => {
      await queryClient.invalidateQueries({ queryKey: ["orders"] });
      notifications.show({ message: `Placed order ${order.id.slice(0, 8)}…`, color: "green" });
      onDone();
      void navigate(`/orders/${order.id}`);
    },
  });
  const partyOptions = (parties.data ?? []).map((p) => ({ value: p.id, label: p.name }));
  const productOptions = (products.data ?? []).map((p) => ({ value: p.id, label: p.name }));

  return (
    <form onSubmit={form.onSubmit((values) => place.mutate(values))}>
      <Stack>
        <Select
          label="Vendor"
          placeholder="Choose a party"
          searchable
          data={partyOptions}
          {...form.getInputProps("vendor")}
        />
        <Select
          label="Customer"
          placeholder="Choose a party"
          searchable
          data={partyOptions}
          {...form.getInputProps("customer")}
        />
        <Select
          label="Product"
          placeholder="Choose a product"
          searchable
          data={productOptions}
          {...form.getInputProps("product")}
        />
        <Group grow align="flex-start">
          <NumberInput label="Quantity" min={1} allowDecimal={false} {...form.getInputProps("quantity")} />
          <TextInput label="VAT rate (%)" {...form.getInputProps("vat")} />
        </Group>
        <TextInput label="Sales channel" {...form.getInputProps("channel")} />
        <ProblemAlert error={parties.error ?? products.error ?? place.error} />
        <Button type="submit" loading={place.isPending}>
          Place order
        </Button>
      </Stack>
    </form>
  );
}
