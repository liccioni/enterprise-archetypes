import { MantineProvider } from "@mantine/core";
import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { PageHeader } from "./PageHeader";

describe("PageHeader", () => {
  it("shows the title as a heading, the subtitle and the actions", () => {
    render(
      <MantineProvider>
        <PageHeader title="Orders" subtitle="Every order" actions={<button type="button">New order</button>} />
      </MantineProvider>,
    );
    expect(screen.getByRole("heading", { level: 2, name: "Orders" })).toBeInTheDocument();
    expect(screen.getByText("Every order")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "New order" })).toBeInTheDocument();
  });
});
