import { Button, Card, Group, NativeSelect, Table, Text, TextInput, Title } from "@mantine/core";
import { useForm } from "@mantine/form";
import { notifications } from "@mantine/notifications";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { addAddress } from "../api/parties";
import type { PartyView } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { addressesFrom } from "./addresses";
import { period } from "./RoleCard";

type Kind = "GEOGRAPHIC" | "TELECOM" | "EMAIL";

const KIND_NAMES: Record<PartyView["addresses"][number]["kind"], string> = {
  GEOGRAPHIC: "postal",
  TELECOM: "phone",
  EMAIL: "email",
  WEB_PAGE: "web page",
};

/** The party's addresses, and a form to add one. */
export function AddressesCard({ party }: { party: PartyView }) {
  const queryClient = useQueryClient();
  const [kind, setKind] = useState<Kind>("GEOGRAPHIC");
  const form = useForm({
    mode: "uncontrolled",
    validateInputOnBlur: true,
    validateInputOnChange: true,
    initialValues: {
      line: "",
      city: "",
      postCode: "",
      country: "GB",
      phoneCountry: "44",
      phoneArea: "",
      phoneNumber: "",
      email: "",
      uses: party.kind === "PERSON" ? "home" : "head office",
    },
    validate: {
      uses: (v) => (v.split(",").some((u) => u.trim()) ? null : "Say what it is used for"),
    },
  });
  const add = useMutation({
    mutationFn: async (values: ReturnType<typeof form.getValues>) => {
      const uses = values.uses
        .split(",")
        .map((u) => u.trim())
        .filter((u) => u);
      // Only the chosen kind's parts count, as the form only shows those.
      const shown =
        kind === "GEOGRAPHIC"
          ? { line: values.line, city: values.city, postCode: values.postCode, country: values.country }
          : kind === "TELECOM"
            ? { phoneCountry: values.phoneCountry, phoneArea: values.phoneArea, phoneNumber: values.phoneNumber }
            : { email: values.email };
      const [address] = addressesFrom({ ...shown, uses });
      if (!address) throw new Error("Fill in the address first.");
      return addAddress(party.id, address);
    },
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["party", party.id] });
      await queryClient.invalidateQueries({ queryKey: ["parties"] });
      notifications.show({ message: "Address added", color: "green" });
    },
  });

  return (
    <Card withBorder mb="md">
      <Title order={3} mb="sm">
        Addresses
      </Title>
      {party.addresses.length === 0 ? (
        <Text c="dimmed">None. An order needs a postal address for each of its parties.</Text>
      ) : (
        <Table>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>Kind</Table.Th>
              <Table.Th>Address</Table.Th>
              <Table.Th>Used for</Table.Th>
              <Table.Th>Applies</Table.Th>
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {party.addresses.map((a, i) => (
              <Table.Tr key={i}>
                <Table.Td>{KIND_NAMES[a.kind]}</Table.Td>
                <Table.Td>{a.text}</Table.Td>
                <Table.Td>{a.uses.join(", ")}</Table.Td>
                <Table.Td>{period(a)}</Table.Td>
              </Table.Tr>
            ))}
          </Table.Tbody>
        </Table>
      )}
      <form onSubmit={form.onSubmit((values) => add.mutate(values))}>
        <Group mt="md" align="flex-start">
          <NativeSelect
            aria-label="Kind of address"
            value={kind}
            onChange={(e) => setKind(e.currentTarget.value as Kind)}
            data={[
              { value: "GEOGRAPHIC", label: "postal" },
              { value: "TELECOM", label: "phone" },
              { value: "EMAIL", label: "email" },
            ]}
          />
          {kind === "GEOGRAPHIC" && (
            <>
              <TextInput label="Address line" key={form.key("line")} {...form.getInputProps("line")} />
              <TextInput label="City" key={form.key("city")} {...form.getInputProps("city")} />
              <TextInput label="Post code" key={form.key("postCode")} {...form.getInputProps("postCode")} />
              <TextInput label="Country code" key={form.key("country")} {...form.getInputProps("country")} />
            </>
          )}
          {kind === "TELECOM" && (
            <>
              <TextInput
                label="Phone country code"
                key={form.key("phoneCountry")}
                {...form.getInputProps("phoneCountry")}
              />
              <TextInput label="Area code" key={form.key("phoneArea")} {...form.getInputProps("phoneArea")} />
              <TextInput label="Phone number" key={form.key("phoneNumber")} {...form.getInputProps("phoneNumber")} />
            </>
          )}
          {kind === "EMAIL" && (
            <TextInput label="Email address" key={form.key("email")} {...form.getInputProps("email")} />
          )}
          <TextInput label="Used for (comma-separated)" key={form.key("uses")} {...form.getInputProps("uses")} />
          <Button type="submit" variant="default" mt={25} loading={add.isPending}>
            Add address
          </Button>
        </Group>
        <ProblemAlert error={add.error} />
      </form>
    </Card>
  );
}
