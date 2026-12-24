import { Group, Stack, TextInput } from "@mantine/core";
import type { UseFormReturnType } from "@mantine/form";
import type { NewAddress } from "../api/types";
import { addressesFrom } from "./addresses";

/** The kinds of address a form can take: postal, phone or email. */
export type AddressKind = "GEOGRAPHIC" | "TELECOM" | "EMAIL";

/** What the address inputs hold. A form that has them has these among its values. */
export interface AddressInputValues {
  line: string;
  city: string;
  postCode: string;
  country: string;
  phoneCountry: string;
  phoneArea: string;
  phoneNumber: string;
  email: string;
}

export const addressInitialValues: AddressInputValues = {
  line: "",
  city: "",
  postCode: "",
  country: "GB",
  phoneCountry: "44",
  phoneArea: "",
  phoneNumber: "",
  email: "",
};

/** The address one kind of input describes, from a form's values: only that kind's parts count. Undefined if blank. */
export function addressOfKind(kind: AddressKind, values: AddressInputValues, uses: string[]): NewAddress | undefined {
  const parts =
    kind === "GEOGRAPHIC"
      ? { line: values.line, city: values.city, postCode: values.postCode, country: values.country }
      : kind === "TELECOM"
        ? { phoneCountry: values.phoneCountry, phoneArea: values.phoneArea, phoneNumber: values.phoneNumber }
        : { email: values.email };
  return addressesFrom({ ...parts, uses })[0];
}

/** The postal, phone and email inputs of a form; only one kind's when `kind` is given, else all three. */
export function AddressFieldsInputs({
  form,
  kind,
}: {
  form: UseFormReturnType<AddressInputValues>;
  kind?: AddressKind;
}) {
  const input = (name: keyof AddressInputValues, label: string, type?: string) => (
    <TextInput label={label} type={type} key={form.key(name)} {...form.getInputProps(name)} />
  );
  return (
    <>
      {(kind === undefined || kind === "GEOGRAPHIC") && (
        <Stack>
          {input("line", "Address line")}
          <Group grow>
            {input("city", "City")}
            {input("postCode", "Post code")}
            {input("country", "Country code (ISO, two letters)")}
          </Group>
        </Stack>
      )}
      {(kind === undefined || kind === "TELECOM") && (
        <Group grow>
          {input("phoneCountry", "Phone country code")}
          {input("phoneArea", "Area code")}
          {input("phoneNumber", "Phone number")}
        </Group>
      )}
      {(kind === undefined || kind === "EMAIL") && input("email", "Email", "email")}
    </>
  );
}
