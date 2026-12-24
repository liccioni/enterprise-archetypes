import {
  Anchor,
  Badge,
  Button,
  Card,
  Checkbox,
  createTheme,
  type MantineColorsTuple,
  Paper,
  Switch,
} from "@mantine/core";

// Look B, "clean and light" (#59): near-black primary actions, hairline borders, small radii, no heavy shadows.
// Mantine's default shades are kept (6 in light mode, 8 in dark mode) because primaryShade applies to every colour;
// the "ink" scale puts near-black at 6 (hover 7) and a pale grey at 8 (hover 9) for the dark scheme.
const ink: MantineColorsTuple = [
  "#f7f7f8",
  "#ececee",
  "#d4d4d8",
  "#b4b4bb",
  "#7a7a85",
  "#45454d",
  "#18181b",
  "#2a2a30",
  "#ececee",
  "#d4d4d8",
];

export const theme = createTheme({
  colors: { ink },
  primaryColor: "ink",
  primaryShade: { light: 6, dark: 8 },
  autoContrast: true,
  defaultRadius: "md",
  components: {
    // Links and plain badges stay blue, as they were before the refresh.
    Anchor: Anchor.extend({ defaultProps: { c: "blue", underline: "hover" } }),
    Badge: Badge.extend({ defaultProps: { color: "blue" } }),
    // autoContrast picks the text colour from the light-mode shade; Mantine's contrast variable follows the scheme,
    // so a filled primary button reads white-on-black in light mode and black-on-pale in dark mode.
    Button: Button.extend({
      vars: (_theme, props) =>
        !props.color && (props.variant ?? "filled") === "filled"
          ? { root: { "--button-color": "var(--mantine-primary-color-contrast)" } }
          : { root: {} },
    }),
    Checkbox: Checkbox.extend({
      vars: (_theme, props) =>
        !props.color ? { root: { "--checkbox-icon-color": "var(--mantine-primary-color-contrast)" } } : { root: {} },
    }),
    // A white thumb on the pale dark-mode track would vanish; switches keep Mantine's blue.
    Switch: Switch.extend({ defaultProps: { color: "blue" } }),
    Card: Card.extend({ defaultProps: { radius: "md", shadow: "none" } }),
    Paper: Paper.extend({ defaultProps: { radius: "md", shadow: "none" } }),
  },
});
