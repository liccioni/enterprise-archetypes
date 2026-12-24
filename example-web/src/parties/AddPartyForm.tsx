import { Button, Group, SegmentedControl, Stack, Text, TextInput } from "@mantine/core";
import { useForm } from "@mantine/form";
import { notifications } from "@mantine/notifications";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useNavigate } from "react-router";
import { addParty } from "../api/parties";
import type { NewParty } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { addressesFrom } from "./addresses";

type Kind = "PERSON" | "ORGANIZATION";

interface Values {
  kind: Kind;
  givenName: string;
  familyName: string;
  name: string;
  description: string;
  line: string;
  city: string;
  postCode: string;
  country: string;
  phoneCountry: string;
  phoneArea: string;
  phoneNumber: string;
  email: string;
}

const blankIsAbsent = (value: string) => value.trim() || undefined;

function requestFrom(values: Values): NewParty {
  const person = values.kind === "PERSON";
  return {
    kind: values.kind,
    givenName: person ? blankIsAbsent(values.givenName) : undefined,
    familyName: person ? blankIsAbsent(values.familyName) : undefined,
    name: person ? undefined : blankIsAbsent(values.name),
    description: blankIsAbsent(values.description),
    addresses: addressesFrom({ ...values, uses: [person ? "home" : "head office"] }),
  };
}

/** The add-a-party form; `onDone` runs once the party is added, before opening it. */
export function AddPartyForm({ onDone }: { onDone: () => void }) {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const form = useForm<Values>({
    mode: "uncontrolled",
    validateInputOnBlur: true,
    validateInputOnChange: true,
    initialValues: {
      kind: "PERSON",
      givenName: "",
      familyName: "",
      name: "",
      description: "",
      line: "",
      city: "",
      postCode: "",
      country: "GB",
      phoneCountry: "44",
      phoneArea: "",
      phoneNumber: "",
      email: "",
    },
    validate: {
      givenName: (v, values) => (values.kind === "PERSON" && !v.trim() ? "Enter the first name" : null),
      familyName: (v, values) => (values.kind === "PERSON" && !v.trim() ? "Enter the last name" : null),
      name: (v, values) => (values.kind === "ORGANIZATION" && !v.trim() ? "Enter the name" : null),
    },
  });
  const add = useMutation({
    mutationFn: (values: Values) => addParty(requestFrom(values)),
    onSuccess: async (party) => {
      await queryClient.invalidateQueries({ queryKey: ["parties"] });
      notifications.show({ message: `Added ${party.name}`, color: "green" });
      onDone();
      form.reset();
      void navigate(`/parties/${party.id}`);
    },
  });
  const person = form.getValues().kind === "PERSON";

  return (
    <form onSubmit={form.onSubmit((values) => add.mutate(values))}>
      <Stack>
        <SegmentedControl
          data={[
            { value: "PERSON", label: "Person" },
            { value: "ORGANIZATION", label: "Organization" },
          ]}
          key={form.key("kind")}
          {...form.getInputProps("kind")}
        />
        {person ? (
          <Group grow align="flex-start">
            <TextInput label="First name" key={form.key("givenName")} {...form.getInputProps("givenName")} />
            <TextInput label="Last name" key={form.key("familyName")} {...form.getInputProps("familyName")} />
          </Group>
        ) : (
          <TextInput label="Name" key={form.key("name")} {...form.getInputProps("name")} />
        )}
        <TextInput label="Description" key={form.key("description")} {...form.getInputProps("description")} />
        <Text size="sm" fw={500}>
          Postal address
        </Text>
        <TextInput label="Address line" key={form.key("line")} {...form.getInputProps("line")} />
        <Group grow>
          <TextInput label="City" key={form.key("city")} {...form.getInputProps("city")} />
          <TextInput label="Post code" key={form.key("postCode")} {...form.getInputProps("postCode")} />
          <TextInput
            label="Country code (ISO, two letters)"
            key={form.key("country")}
            {...form.getInputProps("country")}
          />
        </Group>
        <Group grow>
          <TextInput
            label="Phone country code"
            key={form.key("phoneCountry")}
            {...form.getInputProps("phoneCountry")}
          />
          <TextInput label="Area code" key={form.key("phoneArea")} {...form.getInputProps("phoneArea")} />
          <TextInput label="Phone number" key={form.key("phoneNumber")} {...form.getInputProps("phoneNumber")} />
        </Group>
        <TextInput label="Email" type="email" key={form.key("email")} {...form.getInputProps("email")} />
        <ProblemAlert error={add.error} />
        <Button type="submit" loading={add.isPending}>
          Add
        </Button>
      </Stack>
    </form>
  );
}
