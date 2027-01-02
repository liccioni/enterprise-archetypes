import { Button, Card, Code, Group, List, Modal, Skeleton, Table, Text, Title } from "@mantine/core";
import { useDisclosure } from "@mantine/hooks";
import { IconPlus } from "@tabler/icons-react";
import { useQuery } from "@tanstack/react-query";
import type { ResponsibilityView, RuleSetJson } from "../api/types";
import { ProblemAlert } from "../components/ProblemAlert";
import { PageHeader } from "../layout/PageHeader";
import { words } from "../lib/format";
import { ruleSetText } from "../products/ruleSetText";
import { listRelationshipTypes, listRoleTypes } from "./api";
import { RelationshipTypeForm } from "./RelationshipTypeForm";
import { RoleTypeForm } from "./RoleTypeForm";

function Rules({ rules }: { rules: RuleSetJson | null }) {
  return rules ? <Code>{ruleSetText(rules)}</Code> : <Text c="dimmed">—</Text>;
}

function Responsibility({ responsibility, how }: { responsibility: ResponsibilityView; how: string }) {
  return (
    <List.Item>
      <Text span fw={500}>
        {responsibility.name}
      </Text>{" "}
      <Text span c="dimmed" size="sm">
        ({how})
      </Text>
      {responsibility.description && <Text size="sm">{responsibility.description}</Text>}
      {responsibility.conditions && (
        <Text size="sm">
          Conditions: <Code>{ruleSetText(responsibility.conditions)}</Code>
        </Text>
      )}
      {responsibility.requirements && (
        <Text size="sm">
          Requirements: <Code>{ruleSetText(responsibility.requirements)}</Code>
        </Text>
      )}
    </List.Item>
  );
}

function Described({ name, description }: { name: string; description: string | null }) {
  return (
    <>
      <Text fw={500}>{name}</Text>
      {description && (
        <Text size="sm" c="dimmed">
          {description}
        </Text>
      )}
    </>
  );
}

/** The role types and relationship types (§5.6–5.8) as two tables, each with a form to define another. */
export function RolesPage() {
  const roleTypes = useQuery({ queryKey: ["role-types"], queryFn: listRoleTypes });
  const relationshipTypes = useQuery({ queryKey: ["relationship-types"], queryFn: listRelationshipTypes });
  const [roleFormOpened, roleForm] = useDisclosure(false);
  const [relationshipFormOpened, relationshipForm] = useDisclosure(false);

  return (
    <>
      <PageHeader
        title="Roles and relationships"
        subtitle="The roles a party may play, and the relationships formed between two parties' roles"
      />
      <Card withBorder mb="md">
        <Group justify="space-between" mb="sm">
          <Title order={3}>Role types</Title>
          <Button size="xs" leftSection={<IconPlus size={14} />} onClick={roleForm.open}>
            Define role type
          </Button>
        </Group>
        <ProblemAlert error={roleTypes.error} />
        {roleTypes.isPending && !roleTypes.error ? (
          <Skeleton height={120} />
        ) : roleTypes.data?.length === 0 ? (
          <Text c="dimmed">No role types.</Text>
        ) : (
          <Table verticalSpacing="sm">
            <Table.Thead>
              <Table.Tr>
                <Table.Th>Role type</Table.Th>
                <Table.Th>Played by</Table.Th>
                <Table.Th>Requirements</Table.Th>
                <Table.Th>Responsibilities</Table.Th>
              </Table.Tr>
            </Table.Thead>
            <Table.Tbody>
              {roleTypes.data?.map((type) => (
                <Table.Tr key={type.name}>
                  <Table.Td>
                    <Described name={type.name} description={type.description} />
                  </Table.Td>
                  <Table.Td>{type.playedBy.map(words).join(", ")}</Table.Td>
                  <Table.Td>
                    <Rules rules={type.requirements} />
                  </Table.Td>
                  <Table.Td>
                    {type.mandatory.length + type.optional.length === 0 ? (
                      <Text c="dimmed">—</Text>
                    ) : (
                      <List size="sm" spacing={4}>
                        {type.mandatory.map((r) => (
                          <Responsibility key={`mandatory-${r.name}`} responsibility={r} how="mandatory" />
                        ))}
                        {type.optional.map((r) => (
                          <Responsibility key={`optional-${r.name}`} responsibility={r} how="optional" />
                        ))}
                      </List>
                    )}
                  </Table.Td>
                </Table.Tr>
              ))}
            </Table.Tbody>
          </Table>
        )}
      </Card>
      <Card withBorder>
        <Group justify="space-between" mb="sm">
          <Title order={3}>Relationship types</Title>
          <Button size="xs" leftSection={<IconPlus size={14} />} onClick={relationshipForm.open}>
            Define relationship type
          </Button>
        </Group>
        <ProblemAlert error={relationshipTypes.error} />
        {relationshipTypes.isPending && !relationshipTypes.error ? (
          <Skeleton height={120} />
        ) : relationshipTypes.data?.length === 0 ? (
          <Text c="dimmed">No relationship types.</Text>
        ) : (
          <Table verticalSpacing="sm">
            <Table.Thead>
              <Table.Tr>
                <Table.Th>Relationship type</Table.Th>
                <Table.Th>Client → supplier</Table.Th>
                <Table.Th>Requirements</Table.Th>
              </Table.Tr>
            </Table.Thead>
            <Table.Tbody>
              {relationshipTypes.data?.map((type) => (
                <Table.Tr key={type.name}>
                  <Table.Td>
                    <Described name={type.name} description={type.description} />
                  </Table.Td>
                  <Table.Td>
                    {type.allowed.map((pair) => (
                      <Text key={`${pair.client}→${pair.supplier}`} size="sm">
                        {pair.client} → {pair.supplier}
                      </Text>
                    ))}
                  </Table.Td>
                  <Table.Td>
                    <Rules rules={type.requirements} />
                  </Table.Td>
                </Table.Tr>
              ))}
            </Table.Tbody>
          </Table>
        )}
      </Card>
      <Modal opened={roleFormOpened} onClose={roleForm.close} title="Define a role type" size="lg">
        <RoleTypeForm onDone={roleForm.close} />
      </Modal>
      <Modal
        opened={relationshipFormOpened}
        onClose={relationshipForm.close}
        title="Define a relationship type"
        size="lg"
      >
        <RelationshipTypeForm roleTypes={(roleTypes.data ?? []).map((t) => t.name)} onDone={relationshipForm.close} />
      </Modal>
    </>
  );
}
