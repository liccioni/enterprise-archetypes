import { MantineProvider } from "@mantine/core";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter } from "react-router";
import { describe, expect, it } from "vitest";
import type { SlotView, StockView } from "../api/types";
import { slotTime } from "../lib/format";
import { server } from "../test/server";
import { SlotsCard } from "./SlotsCard";

const stock: StockView = {
  tracked: true,
  kind: "SERVICE",
  available: 1,
  reserved: 1,
  onOrder: 0,
  needsRestock: false,
  reorderLevel: null,
  heldBack: 1,
  releasedBy: "Puts a slot on sale 14 days before it starts",
  instances: [],
  waitingList: [],
};

const slot = (serial: string, over: Partial<SlotView> = {}): SlotView => ({
  serial,
  scheduledStart: "2027-01-05T10:00:00Z",
  scheduledEnd: "2027-01-05T12:00:00Z",
  status: "SCHEDULED",
  start: null,
  end: null,
  booking: null,
  onSale: true,
  ...over,
});

const slots: SlotView[] = [
  slot("INSTALL-1-0001", { booking: { reservationId: "r1", orderId: "order-1" }, onSale: false }),
  slot("INSTALL-1-0002"),
  slot("INSTALL-1-0003", {
    scheduledStart: "2027-01-25T10:00:00Z",
    scheduledEnd: "2027-01-25T12:00:00Z",
    onSale: false,
  }),
  slot("INSTALL-1-0004", { status: "EXECUTING", onSale: false }),
  slot("INSTALL-1-0005", { status: "COMPLETED", onSale: false }),
];

function renderCard(shown: StockView = stock) {
  const posted: { path: string; body: unknown }[] = [];
  server.use(
    http.get("/api/products/INSTALL-1/stock", () => HttpResponse.json(shown)),
    http.get("/api/products/INSTALL-1/slots", () => HttpResponse.json(slots)),
    http.post("/api/products/INSTALL-1/slots", async ({ request }) => {
      posted.push({ path: "slots", body: await request.json() });
      return HttpResponse.json([slot("INSTALL-1-0006")]);
    }),
    http.post("/api/products/INSTALL-1/slots/:serial/events", async ({ request, params }) => {
      posted.push({ path: String(params.serial), body: await request.json() });
      return HttpResponse.json(slot(String(params.serial)));
    }),
  );
  render(
    <MantineProvider>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter>
          <SlotsCard productId="INSTALL-1" />
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
  return posted;
}

const row = async (serial: string) => (await screen.findByText(serial)).closest("tr")!;

describe("SlotsCard", () => {
  it("counts the slots and says what releases them", async () => {
    renderCard();
    expect(await screen.findByText("On sale 1 · Held back 1 · Booked 1")).toBeInTheDocument();
    expect(screen.getByText("Released by: Puts a slot on sale 14 days before it starts")).toBeInTheDocument();
  });

  it("shows the horizon the API reports, not a fixed 14 days", async () => {
    renderCard({ ...stock, releasedBy: "Puts a slot on sale 30 days before it starts" });
    expect(await screen.findByText("Released by: Puts a slot on sale 30 days before it starts")).toBeInTheDocument();
  });

  it("lists each slot's time, booking and sale", async () => {
    renderCard();
    const booked = await row("INSTALL-1-0001");
    expect(within(booked).getByText(slotTime("2027-01-05T10:00:00Z", "2027-01-05T12:00:00Z"))).toBeInTheDocument();
    expect(within(booked).getByRole("link", { name: "Booked" })).toHaveAttribute("href", "/orders/order-1");
    expect(within(await row("INSTALL-1-0002")).getByText("On sale")).toBeInTheDocument();
    expect(within(await row("INSTALL-1-0003")).getByText("Held back")).toBeInTheDocument();
  });

  it("offers only the steps each slot can take", async () => {
    renderCard();
    const names = (r: HTMLElement) =>
      within(r)
        .queryAllByRole("button")
        .map((b) => b.textContent);
    expect(names(await row("INSTALL-1-0002"))).toEqual(["Reschedule", "Start", "Cancel"]);
    expect(names(await row("INSTALL-1-0004"))).toEqual(["Complete", "Cancel"]);
    expect(names(await row("INSTALL-1-0005"))).toEqual([]);
  });

  it("starts a slot", async () => {
    const posted = renderCard();
    await userEvent.click(within(await row("INSTALL-1-0002")).getByRole("button", { name: "Start" }));
    await waitFor(() => expect(posted).toEqual([{ path: "INSTALL-1-0002", body: { type: "START" } }]));
  });

  it("reschedules a slot keeping its length", async () => {
    const posted = renderCard();
    await userEvent.click(within(await row("INSTALL-1-0002")).getByRole("button", { name: "Reschedule" }));
    const input = within(await row("INSTALL-1-0002")).getByLabelText("New start");
    await userEvent.clear(input);
    await userEvent.type(input, "2027-02-01T09:00");
    await userEvent.click(within(await row("INSTALL-1-0002")).getByRole("button", { name: "Save" }));
    const start = new Date("2027-02-01T09:00").toISOString();
    const end = new Date(new Date("2027-02-01T09:00").getTime() + 2 * 3600_000).toISOString();
    await waitFor(() => expect(posted).toEqual([{ path: "INSTALL-1-0002", body: { type: "RESCHEDULE", start, end } }]));
  });

  it("adds one two-hour slot by default", async () => {
    const posted = renderCard();
    await userEvent.click(await screen.findByRole("button", { name: "Add slots" }));
    await waitFor(() => expect(posted).toHaveLength(1));
    expect(posted[0]).toMatchObject({ path: "slots", body: { minutes: 120, count: 1 } });
    const body = posted[0]!.body as { start: string; everyMinutes?: number };
    expect(new Date(body.start).toISOString()).toBe(body.start);
    expect(body.everyMinutes).toBeUndefined();
  });

  it("lists the orders waiting for a slot, first first", async () => {
    renderCard({
      ...stock,
      waitingList: [
        { requestId: "r7", requester: "Bob Jones", number: 2, received: "2026-12-28T09:00:00Z" },
        { requestId: "r8", requester: "Carol Smith", number: 1, received: "2026-12-28T10:00:00Z" },
      ],
    });
    const waiting = await screen.findByRole("list", { name: "Waiting for a slot" });
    expect(
      within(waiting)
        .getAllByRole("listitem")
        .map((li) => li.textContent),
    ).toEqual(["Bob Jones wants 2 slots", "Carol Smith wants 1 slot"]);
  });

  it("shows no waiting list when nobody waits", async () => {
    renderCard();
    await screen.findByText(/On sale 1/);
    expect(screen.queryByRole("list", { name: "Waiting for a slot" })).not.toBeInTheDocument();
  });
});
