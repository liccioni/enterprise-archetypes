import { Select } from "@mantine/core";
import { useQueries } from "@tanstack/react-query";
import { rolesOfType } from "../api/roles";
import { ProblemAlert } from "../components/ProblemAlert";

interface Props {
  /** The role types to offer, e.g. "Customer". */
  types: string[];
  label: string;
  /** The chosen role id. */
  value: string | null;
  onChange: (roleId: string | null) => void;
  onBlur?: () => void;
  error?: React.ReactNode;
}

/** A choice among the roles of the given types, each shown as "party name — role type". */
export function RolePicker({ types, label, value, onChange, onBlur, error }: Props) {
  const queries = useQueries({
    queries: types.map((type) => ({ queryKey: ["roles", type], queryFn: () => rolesOfType(type) })),
  });
  const options = queries.flatMap((q) =>
    (q.data ?? []).map((role) => ({ value: role.id, label: `${role.partyName} — ${role.type}` })),
  );
  const failure = queries.find((q) => q.error)?.error;
  return (
    <>
      <Select
        label={label}
        placeholder="Choose a role"
        searchable
        data={options}
        value={value}
        onChange={onChange}
        onBlur={onBlur}
        error={error}
      />
      <ProblemAlert error={failure} />
    </>
  );
}
