import { MantineProvider } from "@mantine/core";
import { render, screen, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { ReadingsChart } from "./ReadingsChart";

const points = [
  { date: "2027-01-01", value: -20 },
  { date: "2027-01-02", value: -12 },
  { date: "2027-01-04", value: -19.5 },
];

function draw(props: Parameters<typeof ReadingsChart>[0]) {
  return render(
    <MantineProvider>
      <ReadingsChart {...props} />
    </MantineProvider>,
  );
}

describe("ReadingsChart", () => {
  it("marksPointsAboveTheLimit", () => {
    draw({ points, limit: -18, label: "freezerTemp readings" });
    const chart = screen.getByRole("img", { name: "freezerTemp readings" });
    const dots = chart.querySelectorAll("circle");
    expect(dots).toHaveLength(3);
    expect([...dots].map((dot) => dot.getAttribute("data-above"))).toEqual(["false", "true", "false"]);
    expect(dots[1].getAttribute("fill")).toBe("var(--mantine-color-red-6)");
    expect(dots[0].getAttribute("fill")).not.toBe("var(--mantine-color-red-6)");
    const limit = chart.querySelector("line[data-limit]");
    expect(limit).toHaveAttribute("stroke-dasharray");
  });

  it("hasATableOfValues", () => {
    draw({ points, limit: -18, label: "freezerTemp readings" });
    const table = screen.getByRole("table", { name: "freezerTemp readings" });
    const rows = within(table).getAllByRole("row").slice(1);
    expect(rows).toHaveLength(3);
    expect(rows[1]).toHaveTextContent("2 Jan 2027");
    expect(rows[1]).toHaveTextContent("-12");
    expect(rows[1]).toHaveTextContent("above the limit");
    expect(rows[0]).not.toHaveTextContent("above the limit");
  });

  it("places later dates further right, spaced by the days between them", () => {
    draw({ points, limit: -18 });
    const xs = [...screen.getByRole("img", { name: "readings" }).querySelectorAll("circle")].map((dot) =>
      Number(dot.getAttribute("cx")),
    );
    expect(xs[1] - xs[0]).toBeCloseTo((xs[2] - xs[1]) / 2);
  });

  it("draws a single reading and no line without a limit", () => {
    draw({ points: [points[0]] });
    const chart = screen.getByRole("img", { name: "readings" });
    expect(chart.querySelectorAll("circle")).toHaveLength(1);
    expect(chart.querySelector("line[data-limit]")).toBeNull();
  });

  it("says so when there are no readings", () => {
    draw({ points: [], label: "freezerTemp readings" });
    expect(screen.getByText("No freezerTemp readings yet")).toBeInTheDocument();
    expect(screen.queryByRole("img")).not.toBeInTheDocument();
  });

  it("keeps two readings on one day apart", () => {
    const errors = vi.spyOn(console, "error").mockImplementation(() => {});
    try {
      draw({ points: [points[0]!, { date: "2027-01-01", value: -17 }], limit: -18, label: "freezerTemp readings" });
      expect(screen.getByRole("img", { name: "freezerTemp readings" }).querySelectorAll("circle")).toHaveLength(2);
      expect(within(screen.getByRole("table")).getAllByRole("row")).toHaveLength(3);
      expect(errors.mock.calls.flat().join(" ")).not.toMatch(/same key/);
    } finally {
      errors.mockRestore();
    }
  });
});
