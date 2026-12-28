import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { orderFixture, renderWithOrder } from "../test/orders";
import { TermsEditor } from "./TermsEditor";

describe("TermsEditor", () => {
  it("saves the terms", async () => {
    const { posted } = renderWithOrder(<TermsEditor order={orderFixture()} />);
    await userEvent.type(screen.getByLabelText("Terms and conditions"), "Payment within 30 days");
    await userEvent.click(screen.getByRole("button", { name: "Save terms" }));
    await waitFor(() => expect(posted[0].body).toEqual({ type: "AMEND_TERMS", terms: "Payment within 30 days" }));
  });

  it("clears the terms when emptied", async () => {
    const { posted } = renderWithOrder(<TermsEditor order={orderFixture({ termsAndConditions: "Net 30" })} />);
    await userEvent.clear(screen.getByLabelText("Terms and conditions"));
    await userEvent.click(screen.getByRole("button", { name: "Save terms" }));
    await waitFor(() => expect(posted[0].body).toEqual({ type: "AMEND_TERMS" }));
  });

  it("shows the terms read-only unless the order is open", () => {
    renderWithOrder(<TermsEditor order={orderFixture({ status: "CLOSED", termsAndConditions: "Net 30" })} />);
    expect(screen.getByText("Net 30")).toBeInTheDocument();
    expect(screen.queryByRole("button")).not.toBeInTheDocument();
  });
});
