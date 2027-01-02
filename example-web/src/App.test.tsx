import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter } from "react-router";
import { describe, expect, it } from "vitest";
import App from "./App";
import { server } from "./test/server";

function renderAt(path: string) {
  server.use(http.get("/api/about", () => HttpResponse.json({ version: "0.0.0", commit: "abc", startedAt: null })));
  for (const list of [
    "/api/parties",
    "/api/orders",
    "/api/cases",
    "/api/rule-sets",
    "/api/role-types",
    "/api/relationship-types",
  ]) {
    server.use(http.get(list, () => HttpResponse.json([])));
  }
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter initialEntries={[path]}>
        <App />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("App", () => {
  it("shows the sections in the sidebar and opens on the Overview", () => {
    renderAt("/");
    for (const name of ["Overview", "Parties", "Roles", "Products & prices", "Orders", "Customer service", "Rules"]) {
      expect(screen.getByRole("link", { name })).toBeInTheDocument();
    }
    expect(screen.getByRole("heading", { level: 2, name: "Overview" })).toBeInTheDocument();
  });

  it("shows the Roles section at /roles", () => {
    renderAt("/roles");
    expect(screen.getByRole("heading", { level: 2, name: "Roles and relationships" })).toBeInTheDocument();
  });

  it("shows the Rules section at /rules", () => {
    renderAt("/rules");
    expect(screen.getByRole("heading", { name: "Rules" })).toBeInTheDocument();
  });

  it("keeps the rule set being built when leaving Rules and coming back", async () => {
    server.use(
      http.get("/api/products/WIDGET-1", () => HttpResponse.json({ title: "Not Found" }, { status: 404 })),
      http.get("/api/role-types/Employee", () => HttpResponse.json({ title: "Not Found" }, { status: 404 })),
    );
    renderAt("/rules");
    const name = await screen.findByLabelText("Rule set name");
    await screen.findByDisplayValue("my rules");
    await userEvent.clear(name);
    await userEvent.type(name, "kept");
    await userEvent.click(screen.getByRole("link", { name: "Parties" }));
    await screen.findByRole("heading", { level: 2, name: "Parties" });
    await userEvent.click(screen.getByRole("link", { name: "Rules" }));
    expect(await screen.findByLabelText("Rule set name")).toHaveValue("kept");
  });
});
