import { Anchor, Card, createTheme, type MantineColorsTuple, Paper } from "@mantine/core";

// Look B, "clean and light" (#59): near-black primary actions, hairline borders, small radii, no heavy shadows.
const ink: MantineColorsTuple = [
  "#f7f7f8",
  "#ececee",
  "#d4d4d8",
  "#b4b4bb",
  "#9696a0",
  "#7a7a85",
  "#5f5f69",
  "#45454d",
  "#2a2a30",
  "#18181b",
];

export const theme = createTheme({
  colors: { ink },
  primaryColor: "ink",
  // The darkest shade in light mode; a pale one in dark mode, with dark text from autoContrast.
  primaryShade: { light: 9, dark: 1 },
  autoContrast: true,
  defaultRadius: "md",
  components: {
    // Links stay blue so they still read as links in tables.
    Anchor: Anchor.extend({ defaultProps: { c: "blue", underline: "hover" } }),
    Card: Card.extend({ defaultProps: { radius: "md", shadow: "none" } }),
    Paper: Paper.extend({ defaultProps: { radius: "md", shadow: "none" } }),
  },
});
