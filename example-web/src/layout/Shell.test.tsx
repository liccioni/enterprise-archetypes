import { MantineProvider } from "@mantine/core";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, Route, Routes } from "react-router";
import { describe, expect, it } from "vitest";
import { Shell } from "./Shell";

function renderShell(path: string) {
  render(
    <MantineProvider>
      <MemoryRouter initialEntries={[path]}>
        <Routes>
          <Route element={<Shell />}>
            <Route path="*" element={<p>content</p>} />
          </Route>
        </Routes>
      </MemoryRouter>
    </MantineProvider>,
  );
}

describe("Shell", () => {
  it("lists Overview first and highlights it only at /", () => {
    renderShell("/");
    const links = screen.getAllByRole("link");
    expect(links[0]).toHaveAccessibleName("Overview");
    expect(links[0]).toHaveAttribute("data-active", "true");
  });

  it("does not highlight Overview under another section", () => {
    renderShell("/orders");
    expect(screen.getByRole("link", { name: "Overview" })).not.toHaveAttribute("data-active");
  });

  it("centres the page content in a width-limited container", () => {
    renderShell("/parties");
    expect(screen.getByText("content").closest(".mantine-Container-root")).not.toBeNull();
  });

  it("highlights the section the current path is under", () => {
    renderShell("/orders/abc");
    expect(screen.getByRole("link", { name: "Orders" })).toHaveAttribute("data-active", "true");
    expect(screen.getByRole("link", { name: "Parties" })).not.toHaveAttribute("data-active");
  });

  it("has a Customer service section, highlighted under /cases", () => {
    renderShell("/cases/x");
    expect(screen.getByRole("link", { name: "Customer service" })).toHaveAttribute("data-active", "true");
  });

  it("has a Kitchen section after Units, highlighted under /kitchen", () => {
    renderShell("/kitchen/sites/x");
    const names = screen.getAllByRole("link").map((link) => link.textContent);
    expect(names.indexOf("Kitchen")).toBe(names.indexOf("Units") + 1);
    expect(screen.getByRole("link", { name: "Kitchen" })).toHaveAttribute("data-active", "true");
  });

  it("opens and closes the navigation with the burger on a phone", async () => {
    renderShell("/parties");
    const burger = screen.getByLabelText("Toggle navigation");
    expect(burger).toHaveAttribute("aria-expanded", "false");
    await userEvent.click(burger);
    expect(burger).toHaveAttribute("aria-expanded", "true");
    await userEvent.click(burger);
    expect(burger).toHaveAttribute("aria-expanded", "false");
  });

  it("closes the navigation when a link is clicked", async () => {
    renderShell("/parties");
    const burger = screen.getByLabelText("Toggle navigation");
    await userEvent.click(burger);
    await userEvent.click(screen.getByRole("link", { name: "Orders" }));
    expect(burger).toHaveAttribute("aria-expanded", "false");
  });
});
