import { Button, Select, Stack, TextInput, Textarea } from "@mantine/core";
import { useForm } from "@mantine/form";
import { notifications } from "@mantine/notifications";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useNavigate } from "react-router";
import { openCase } from "../api/cases";
import type { NewCase } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { blankMessage, MessageFields, messageValidators, topicValidator, type MessageValues } from "./MessageFields";
import { RolePicker } from "./RolePicker";

interface Values {
  title: string;
  briefDescription: string;
  raisedBy: string;
  caseManager: string;
  priority: string;
  topicName: string;
  topicDescription: string;
  first: MessageValues;
}

const required = (message: string) => (v: string) => (v.trim() ? null : message);

function requestFrom(values: Values): NewCase {
  return {
    title: values.title.trim(),
    briefDescription: values.briefDescription.trim(),
    raisedBy: values.raisedBy,
    caseManager: values.caseManager,
    priority: values.priority,
    topicName: values.topicName.trim(),
    topicDescription: values.topicDescription.trim(),
    first: {
      supplier: values.first.supplier,
      client: values.first.client,
      channel: values.first.channel,
      content: values.first.content.trim(),
    },
  };
}

/** The open-a-case form; `onDone` runs once the case is opened, before showing it. */
export function NewCaseForm({ onDone }: { onDone: () => void }) {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const form = useForm<Values>({
    validateInputOnBlur: true,
    validateInputOnChange: true,
    initialValues: {
      title: "",
      briefDescription: "",
      raisedBy: "",
      caseManager: "",
      priority: "normal",
      topicName: "",
      topicDescription: "",
      first: blankMessage,
    },
    // The first message starts as the customer writing to the case manager, until it is changed by hand.
    onValuesChange: (values, previous) => {
      if (values.raisedBy !== previous.raisedBy && previous.first.supplier === previous.raisedBy) {
        form.setFieldValue("first.supplier", values.raisedBy);
      }
      if (values.caseManager !== previous.caseManager && previous.first.client === previous.caseManager) {
        form.setFieldValue("first.client", values.caseManager);
      }
    },
    validate: {
      title: required("Enter a title"),
      briefDescription: required("Enter a short description"),
      raisedBy: (v) => (v ? null : "Choose who raised the case"),
      caseManager: (v) => (v ? null : "Choose who manages the case"),
      topicName: topicValidator("Enter the first thread's topic"),
      topicDescription: required("Describe the topic"),
      first: {
        supplier: messageValidators.supplier,
        client: (v, values) => messageValidators.client(v, values.first),
        content: messageValidators.content,
      },
    },
  });
  const open = useMutation({
    mutationFn: (values: Values) => openCase(requestFrom(values)),
    onSuccess: async (opened) => {
      await queryClient.invalidateQueries({ queryKey: ["cases"] });
      notifications.show({ message: `Opened ${opened.title}`, color: "green" });
      onDone();
      form.reset();
      void navigate(`/cases/${opened.id}`);
    },
  });
  const picker = (field: "raisedBy" | "caseManager", label: string, types: string[]) => (
    <RolePicker
      types={types}
      label={label}
      value={form.getValues()[field] || null}
      onChange={(id) => form.setFieldValue(field, id ?? "")}
      onBlur={() => form.validateField(field)}
      error={form.errors[field]}
    />
  );

  return (
    <form onSubmit={form.onSubmit((values) => open.mutate(values))}>
      <Stack>
        <TextInput label="Title" {...form.getInputProps("title")} />
        <TextInput label="Brief description" {...form.getInputProps("briefDescription")} />
        {picker("raisedBy", "Raised by", ["Customer", "Customer agent"])}
        {picker("caseManager", "Case manager", ["Customer service representative"])}
        <Select
          label="Priority"
          allowDeselect={false}
          data={[
            { value: "low", label: "Low" },
            { value: "normal", label: "Normal" },
            { value: "high", label: "High" },
          ]}
          {...form.getInputProps("priority")}
        />
        <TextInput label="Topic" {...form.getInputProps("topicName")} />
        <Textarea label="Topic description" autosize minRows={2} {...form.getInputProps("topicDescription")} />
        <MessageFields form={form} prefix="first" />
        <ProblemAlert error={open.error} />
        <Button type="submit" loading={open.isPending}>
          Open case
        </Button>
      </Stack>
    </form>
  );
}
