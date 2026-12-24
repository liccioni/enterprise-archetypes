import { createTheme, mergeMantineTheme, DEFAULT_THEME } from "@mantine/core";
import { describe, expect, it } from "vitest";
import { theme } from "./theme";

describe("theme", () => {
  it("keeps plain badges blue, as before the refresh", () => {
    expect(theme.components?.Badge?.defaultProps).toMatchObject({ color: "blue" });
  });

  it("uses the default shades, so other colours' filled badges stay readable in dark mode", () => {
    expect(theme.primaryShade).toEqual({ light: 6, dark: 8 });
    expect(theme.colors?.ink?.[6]).toBe("#18181b");
  });

  it("gives filled primary buttons the scheme-aware contrast text colour", () => {
    const vars = theme.components?.Button?.vars as (t: unknown, p: object) => { root?: Record<string, string> };
    const full = mergeMantineTheme(DEFAULT_THEME, createTheme(theme));
    expect(vars(full, {}).root?.["--button-color"]).toBe("var(--mantine-primary-color-contrast)");
    expect(vars(full, { variant: "default" }).root?.["--button-color"]).toBeUndefined();
    expect(vars(full, { color: "red" }).root?.["--button-color"]).toBeUndefined();
  });

  it("gives primary checkboxes the scheme-aware tick colour and keeps switches blue", () => {
    const vars = theme.components?.Checkbox?.vars as (t: unknown, p: object) => { root?: Record<string, string> };
    const full = mergeMantineTheme(DEFAULT_THEME, createTheme(theme));
    expect(vars(full, {}).root?.["--checkbox-icon-color"]).toBe("var(--mantine-primary-color-contrast)");
    expect(vars(full, { color: "red" }).root?.["--checkbox-icon-color"]).toBeUndefined();
    expect(theme.components?.Switch?.defaultProps).toMatchObject({ color: "blue" });
  });
});
