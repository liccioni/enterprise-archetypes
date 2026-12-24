import { SegmentedControl, Stack, Textarea } from "@mantine/core";
import type { UseFormReturnType } from "@mantine/form";
import type { Channel } from "../api/types";
import { RolePicker } from "./RolePicker";

/** The role types that can send or receive a case message. */
export const MESSAGE_ROLE_TYPES = ["Customer", "Customer agent", "Customer service representative"];

/** The only role type a routing can go between. */
export const REPRESENTATIVE = "Customer service representative";

/** Thread topics travel in a URL path, so these characters would break the thread. */
export const topicValidator = (whenBlank: string) => (v: string) =>
  !v.trim() ? whenBlank : /[/;\\]/.test(v) ? "A topic can't contain / ; or \\" : null;

export interface MessageValues {
  supplier: string;
  client: string;
  channel: Channel;
  content: string;
}

export const blankMessage: MessageValues = { supplier: "", client: "", channel: "PHONE", content: "" };

/** Validators for a message's fields; spread them under the message's prefix in the form's `validate`. */
export const messageValidators = {
  supplier: (v: string) => (v ? null : "Choose who it is from"),
  client: (v: string, message: MessageValues) =>
    !v ? "Choose who it is to" : v === message.supplier ? "It must go to someone else" : null,
  content: (v: string) => (v.trim() ? null : "Enter what was said"),
};

/**
 * From, to, channel and content inputs for one message, at `prefix` in the form (e.g. "first").
 * The form must be a controlled one (`mode: "controlled"`), which is what `RolePicker` needs.
 */
export function MessageFields({
  form,
  prefix,
  roleTypes = MESSAGE_ROLE_TYPES,
}: {
  // The form's own values type is the caller's; this component only reaches its message by `prefix`.
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  form: UseFormReturnType<any>;
  prefix: string;
  /** The role types the From and To pickers offer. */
  roleTypes?: string[];
}) {
  const at = (field: keyof MessageValues) => `${prefix}.${field}`;
  const picker = (field: "supplier" | "client", label: string) => {
    const { value, onChange, onBlur, error } = form.getInputProps(at(field));
    return (
      <RolePicker
        types={roleTypes}
        label={label}
        value={(value as string) || null}
        onChange={(id) => onChange(id ?? "")}
        onBlur={onBlur}
        error={error}
      />
    );
  };
  return (
    <Stack>
      {picker("supplier", "From")}
      {picker("client", "To")}
      <SegmentedControl
        aria-label="Channel"
        data={[
          { value: "EMAIL", label: "Email" },
          { value: "PHONE", label: "Phone" },
          { value: "POSTAL", label: "Postal" },
        ]}
        {...form.getInputProps(at("channel"))}
      />
      <Textarea label="Content" autosize minRows={3} {...form.getInputProps(at("content"))} />
    </Stack>
  );
}
