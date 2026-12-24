import { MantineProvider } from "@mantine/core";
import { Notifications } from "@mantine/notifications";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { http, HttpResponse } from "msw";
import { MemoryRouter, Route, Routes, useLocation } from "react-router";
import { describe, expect, it, vi } from "vitest";
import type { OrderView } from "../api/types";
import { server } from "../test/server";
import { NewOrderForm } from "./NewOrderForm";

function Where() {
  return <p data-testid="where">{useLocation().pathname}</p>;
}

const created = { id: "new-order-1" } as OrderView;

function renderForm(props: { customerId?: string } = {}, post?: () => Response) {
  const posted: unknown[] = [];
  const onDone = vi.fn();
  server.use(
    http.get("/api/parties", () =>
      HttpResponse.json([
        { id: "v1", kind: "ORGANIZATION", name: "Acme Ltd", description: null, addresses: [], roles: [] },
        { id: "p1", kind: "PERSON", name: "Ada Lovelace", description: null, addresses: [], roles: [] },
      ]),
    ),
    http.get("/api/products", () =>
      HttpResponse.json([{ id: "widget", name: "Widget", description: null, prices: [] }]),
    ),
    http.post("/api/orders", async ({ request }) => {
      posted.push(await request.json());
      return post?.() ?? HttpResponse.json(created, { status: 201 });
    }),
  );
  render(
    <MantineProvider>
      <Notifications />
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter initialEntries={["/orders"]}>
          <Where />
          <Routes>
            <Route path="*" element={<NewOrderForm onDone={onDone} {...props} />} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    </MantineProvider>,
  );
  return { posted, onDone };
}

async function choose(label: string, option: string) {
  const input = screen.getByRole("combobox", { name: label });
  await userEvent.click(input);
  // Each select keeps its own listbox in the page, so look in the one this input controls.
  const listbox = await waitFor(() => {
    const id = input.getAttribute("aria-controls");
    const found = id ? document.getElementById(id) : null;
    if (!found) throw new Error("listbox not open");
    return found;
  });
  await userEvent.click(await within(listbox).findByText(option));
}

describe("NewOrderForm", () => {
  it("posts the legacy request shape and opens the new order", async () => {
    const { posted, onDone } = renderForm();
    await choose("Vendor", "Acme Ltd");
    await choose("Customer", "Ada Lovelace");
    await choose("Product", "Widget");
    await userEvent.clear(screen.getByLabelText("Quantity"));
    await userEvent.type(screen.getByLabelText("Quantity"), "3");
    await userEvent.clear(screen.getByLabelText("VAT rate"));
    await userEvent.type(screen.getByLabelText("VAT rate"), "0.2");
    await userEvent.type(screen.getByLabelText("Sales channel"), "web");
    await userEvent.click(screen.getByRole("button", { name: "Place order" }));
    await waitFor(() => expect(screen.getByTestId("where")).toHaveTextContent("/orders/new-order-1"));
    expect(posted).toEqual([
      {
        kind: "SALES",
        salesChannel: "web",
        parties: { VENDOR: "v1", PAYMENT_RECEIVER: "v1", ORDER_INITIATOR: "p1", PURCHASER: "p1" },
        orderReceiver: "p1",
        lines: [{ productType: "widget", quantity: 3, taxes: [{ type: "VAT", rate: "0.2" }] }],
      },
    ]);
    expect(onDone).toHaveBeenCalled();
  });

  it("needs a vendor, a customer, a product and a quantity of at least one", async () => {
    const { posted } = renderForm();
    await screen.findByRole("combobox", { name: "Vendor" });
    await userEvent.clear(screen.getByLabelText("Quantity"));
    await userEvent.click(screen.getByRole("button", { name: "Place order" }));
    expect(await screen.findByText("Choose the vendor")).toBeInTheDocument();
    expect(screen.getByText("Choose the customer")).toBeInTheDocument();
    expect(screen.getByText("Choose the product")).toBeInTheDocument();
    expect(screen.getByText("Enter a quantity of at least 1")).toBeInTheDocument();
    expect(posted).toEqual([]);
  });

  it("prefills the customer", async () => {
    renderForm({ customerId: "p1" });
    await waitFor(() => expect(screen.getByRole("combobox", { name: "Customer" })).toHaveValue("Ada Lovelace"));
  });

  it("shows the server's problem", async () => {
    renderForm({ customerId: "p1" }, () =>
      HttpResponse.json({ title: "Bad Request", detail: "The vendor has no address" }, { status: 400 }),
    );
    await choose("Vendor", "Acme Ltd");
    await choose("Product", "Widget");
    await userEvent.click(screen.getByRole("button", { name: "Place order" }));
    expect(await screen.findByText("The vendor has no address")).toBeInTheDocument();
    expect(screen.getByTestId("where")).toHaveTextContent("/orders");
    expect(screen.getByTestId("where")).not.toHaveTextContent("/orders/");
  });
});
