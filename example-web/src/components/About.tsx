import { Text } from "@mantine/core";
import { useQuery } from "@tanstack/react-query";
import { getAbout } from "../api/about";
import { when } from "../lib/format";

/** The footer line saying what is running: version, commit, start time and how orders reach the stock. */
export function About() {
  const { data } = useQuery({ queryKey: ["about"], queryFn: getAbout });
  if (!data) return null;
  return (
    <Text size="xs" c="dimmed" lh="40px">
      v{data.version} · {data.commit} · started {when(data.startedAt)} · stock wiring: {data.inventoryWiring}
    </Text>
  );
}
