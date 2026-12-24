import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { describe, expect, it } from "vitest";
import App from "./App";

function renderAt(path: string) {
  render(
    <MemoryRouter initialEntries={[path]}>
      <App />
    </MemoryRouter>,
  );
}

describe("App", () => {
  it("shows the sections in the sidebar and opens on Parties", () => {
    renderAt("/");
    for (const name of ["Parties", "Products & prices", "Orders", "Rules"]) {
      expect(screen.getByRole("link", { name })).toBeInTheDocument();
    }
    expect(screen.getByRole("heading", { name: "Parties" })).toBeInTheDocument();
  });

  it("shows the Rules section at /rules", () => {
    renderAt("/rules");
    expect(screen.getByRole("heading", { name: "Rules" })).toBeInTheDocument();
  });
});
