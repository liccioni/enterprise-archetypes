import { ActionIcon, AppShell, Burger, Container, Group, NavLink, Title, useMantineColorScheme } from "@mantine/core";
import { useDisclosure } from "@mantine/hooks";
import {
  IconArrowsExchange,
  IconHeadset,
  IconLayoutDashboard,
  IconListCheck,
  IconMoon,
  IconNetwork,
  IconReceipt,
  IconRuler,
  IconSun,
  IconTag,
  IconToolsKitchen2,
  IconUsers,
} from "@tabler/icons-react";
import type { ReactNode } from "react";
import { Link, Outlet, useLocation } from "react-router";
import classes from "./Shell.module.css";

const sections = [
  { to: "/", label: "Overview", icon: IconLayoutDashboard },
  { to: "/parties", label: "Parties", icon: IconUsers },
  { to: "/roles", label: "Roles", icon: IconNetwork },
  { to: "/products", label: "Products & prices", icon: IconTag },
  { to: "/orders", label: "Orders", icon: IconReceipt },
  { to: "/cases", label: "Customer service", icon: IconHeadset },
  { to: "/rules", label: "Rules", icon: IconListCheck },
  { to: "/exchange-rates", label: "Exchange rates", icon: IconArrowsExchange },
  { to: "/units", label: "Units", icon: IconRuler },
  { to: "/kitchen", label: "Kitchen", icon: IconToolsKitchen2 },
];

const isActive = (pathname: string, to: string) =>
  to === "/" ? pathname === "/" : pathname === to || pathname.startsWith(`${to}/`);

/** The frame around every screen: sections on the left, the colour-scheme toggle on top, `footer` at the bottom. */
export function Shell({ footer }: { footer?: ReactNode }) {
  const { colorScheme, toggleColorScheme } = useMantineColorScheme();
  const dark = colorScheme === "dark";
  const [opened, { toggle, close }] = useDisclosure(false);
  const { pathname } = useLocation();
  return (
    <AppShell
      header={{ height: 56 }}
      navbar={{ width: 220, breakpoint: "sm", collapsed: { mobile: !opened } }}
      footer={{ height: 40 }}
      padding="md"
    >
      <AppShell.Header>
        <Group h="100%" px="md" justify="space-between">
          <Group>
            <Burger
              opened={opened}
              onClick={toggle}
              hiddenFrom="sm"
              size="sm"
              aria-label="Toggle navigation"
              aria-expanded={opened}
            />
            <Title order={4}>Enterprise Archetypes</Title>
          </Group>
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
      <AppShell.Navbar p="xs" className={classes.navbar}>
        {sections.map((section) => (
          <NavLink
            key={section.to}
            component={Link}
            to={section.to}
            label={section.label}
            leftSection={<section.icon size={18} stroke={1.6} />}
            className={classes.link}
            active={isActive(pathname, section.to)}
            onClick={close}
          />
        ))}
      </AppShell.Navbar>
      <AppShell.Main>
        <Container size="lg" px={0}>
          <Outlet />
        </Container>
      </AppShell.Main>
      <AppShell.Footer px="md">{footer}</AppShell.Footer>
    </AppShell>
  );
}
