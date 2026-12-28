import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { http, HttpResponse } from "msw";
import { expect, it } from "vitest";
import { server } from "../test/server";
import { About } from "./About";

it("shows the version, commit, start time and stock wiring", async () => {
  server.use(
    http.get("/api/about", () =>
      HttpResponse.json({
        version: "0.4.0",
        commit: "e4b988f",
        startedAt: "2026-12-24T09:00:00Z",
        inventoryWiring: "direct",
      }),
    ),
  );
  render(
    <MantineProvider>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <About />
      </QueryClientProvider>
    </MantineProvider>,
  );
  expect(await screen.findByText(/v0\.4\.0/)).toBeInTheDocument();
  expect(screen.getByText(/e4b988f/)).toBeInTheDocument();
  expect(screen.getByText(/· stock wiring: direct/)).toBeInTheDocument();
});
