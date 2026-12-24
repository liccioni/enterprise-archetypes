import { Button, Card, Group, Skeleton, Text, TextInput, Title } from "@mantine/core";
import { notifications } from "@mantine/notifications";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { getCapabilities, giveRole, partyRoles, putCapabilities } from "../api/parties";
import { ProblemAlert } from "../components/ProblemAlert";
import { factsError, factsText, parseFacts } from "./facts";
import { RoleCard } from "./RoleCard";

/** The party's capabilities (facts the rules check), its roles, and forms to save capabilities and give a role. */
export function RolesCard({ partyId }: { partyId: string }) {
  const queryClient = useQueryClient();
  const capabilities = useQuery({ queryKey: ["capabilities", partyId], queryFn: () => getCapabilities(partyId) });
  const roles = useQuery({ queryKey: ["roles", partyId], queryFn: () => partyRoles(partyId) });
  const refresh = () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: ["capabilities", partyId] }),
      queryClient.invalidateQueries({ queryKey: ["roles", partyId] }),
      queryClient.invalidateQueries({ queryKey: ["parties"] }),
    ]);

  // The text being edited, or undefined while it is what the server holds.
  const [edited, setEdited] = useState<string | undefined>(undefined);
  const saved = capabilities.data ? factsText(capabilities.data) : "";
  // Nothing to edit, and nothing safe to save, until what the server holds has loaded: saving then would wipe it.
  const loaded = capabilities.data !== undefined;
  const invalid = factsError(edited ?? saved);
  const save = useMutation({
    mutationFn: () => putCapabilities(partyId, parseFacts(edited ?? saved)),
    onSuccess: async () => {
      await refresh();
      setEdited(undefined);
      notifications.show({ message: "Capabilities saved", color: "green" });
    },
  });

  const [roleType, setRoleType] = useState("Employee");
  const give = useMutation({
    mutationFn: () => giveRole(partyId, roleType.trim()),
    onSuccess: async () => {
      await refresh();
      notifications.show({
        message: `${roleType.trim()} role given, with its mandatory responsibilities`,
        color: "green",
      });
    },
  });

  return (
    <Card withBorder mb="md">
      <Title order={3} mb="xs">
        Roles and responsibilities
      </Title>
      <Text c="dimmed" size="sm" mb="sm">
        A role&apos;s requirements and each responsibility&apos;s requirements are rules checked against the
        party&apos;s capabilities; a responsibility is assessed against an outcome.
      </Text>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          save.mutate();
        }}
      >
        <Group align="flex-end">
          <TextInput
            label="Capabilities"
            placeholder="e.g. age=34, seniority=5"
            w={400}
            disabled={!loaded}
            error={invalid}
            value={edited ?? saved}
            onChange={(e) => setEdited(e.currentTarget.value)}
          />
          <Button type="submit" variant="default" loading={save.isPending} disabled={!loaded || invalid !== null}>
            Save
          </Button>
        </Group>
        <ProblemAlert error={save.error ?? capabilities.error} />
      </form>
      <div style={{ marginTop: "var(--mantine-spacing-md)" }}>
        <ProblemAlert error={roles.error} />
        {roles.isPending && !roles.error ? (
          <Skeleton height={60} />
        ) : roles.data?.length === 0 ? (
          <Text c="dimmed">Plays no roles.</Text>
        ) : (
          roles.data?.map((role) => <RoleCard key={role.id} role={role} onChanged={() => void refresh()} />)
        )}
      </div>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          give.mutate();
        }}
      >
        <Group align="flex-end">
          <TextInput label="Give the role" value={roleType} onChange={(e) => setRoleType(e.currentTarget.value)} />
          <Button type="submit" loading={give.isPending}>
            Give role
          </Button>
        </Group>
        <ProblemAlert error={give.error} />
      </form>
    </Card>
  );
}
