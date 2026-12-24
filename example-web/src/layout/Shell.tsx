import { ActionIcon, AppShell, Group, NavLink, Title, useMantineColorScheme } from "@mantine/core";
import { IconMoon, IconSun } from "@tabler/icons-react";
import type { ReactNode } from "react";
import { NavLink as RouterNavLink, Outlet } from "react-router";

const sections = [
  { to: "/parties", label: "Parties" },
  { to: "/products", label: "Products & prices" },
  { to: "/orders", label: "Orders" },
  { to: "/rules", label: "Rules" },
];

/** The frame around every screen: sections on the left, the colour-scheme toggle on top, `footer` at the bottom. */
export function Shell({ footer }: { footer?: ReactNode }) {
  const { colorScheme, toggleColorScheme } = useMantineColorScheme();
  const dark = colorScheme === "dark";
  return (
    <AppShell header={{ height: 56 }} navbar={{ width: 220, breakpoint: "sm" }} footer={{ height: 40 }} padding="md">
      <AppShell.Header>
        <Group h="100%" px="md" justify="space-between">
          <Title order={4}>Enterprise Archetypes</Title>
          <ActionIcon
            variant="default"
            size="lg"
            onClick={toggleColorScheme}
            aria-label={dark ? "Switch to light mode" : "Switch to dark mode"}
          >
            {dark ? <IconSun size={18} /> : <IconMoon size={18} />}
          </ActionIcon>
        </Group>
      </AppShell.Header>
      <AppShell.Navbar p="xs">
        {sections.map((section) => (
          <NavLink key={section.to} component={RouterNavLink} to={section.to} label={section.label} />
        ))}
      </AppShell.Navbar>
      <AppShell.Main>
        <Outlet />
      </AppShell.Main>
      <AppShell.Footer px="md">{footer}</AppShell.Footer>
    </AppShell>
  );
}
