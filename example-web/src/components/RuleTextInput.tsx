import { TextInput, type TextInputProps } from "@mantine/core";
import type { Ref } from "react";

type Props = Omit<TextInputProps, "styles"> & { ref?: Ref<HTMLInputElement> };

/** A rule written as infix text (§12.16), e.g. `isMember AND quantityOrdered >= 10`, in a monospace input. */
export function RuleTextInput({ ref, ...props }: Props) {
  return (
    <TextInput
      ref={ref}
      placeholder="e.g. isMember AND quantityOrdered >= 10"
      {...props}
      styles={{ input: { fontFamily: "var(--mantine-font-family-monospace)" } }}
    />
  );
}
