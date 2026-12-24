import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { http, HttpResponse } from "msw";
import { MemoryRouter } from "react-router";
import { describe, expect, it } from "vitest";
import App from "./App";
import { server } from "./test/server";

function renderAt(path: string) {
  server.use(http.get("/api/about", () => HttpResponse.json({ version: "0.0.0", commit: "abc", startedAt: null })));
  server.use(http.get("/api/parties", () => HttpResponse.json([])));
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter initialEntries={[path]}>
        <App />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe("App", () => {
  it("shows the sections in the sidebar and opens on Parties", () => {
    renderAt("/");
    for (const name of ["Parties", "Products & prices", "Orders", "Customer service", "Rules"]) {
      expect(screen.getByRole("link", { name })).toBeInTheDocument();
    }
    expect(screen.getByRole("heading", { name: "Parties" })).toBeInTheDocument();
  });

  it("shows the Rules section at /rules", () => {
    renderAt("/rules");
    expect(screen.getByRole("heading", { name: "Rules" })).toBeInTheDocument();
  });
});
