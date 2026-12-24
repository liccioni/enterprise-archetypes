import "@mantine/core/styles.css";
import "@mantine/notifications/styles.css";
import { MantineProvider, Title } from "@mantine/core";
import { Notifications } from "@mantine/notifications";
import { Navigate, Route, Routes } from "react-router";
import { About } from "./components/About";
import { Shell } from "./layout/Shell";
import { PartiesPage } from "./parties/PartiesPage";
import { PartyPage } from "./parties/PartyPage";

/** A section's screen until its task fills it in. */
function Placeholder({ title }: { title: string }) {
  return <Title order={2}>{title}</Title>;
}

/** The back office: the routes inside the shell. The router itself comes from the caller (main.tsx, or a test). */
export default function App() {
  return (
    <MantineProvider defaultColorScheme="light">
      <Notifications />
      <Routes>
        <Route element={<Shell footer={<About />} />}>
          <Route index element={<Navigate to="/parties" replace />} />
          <Route path="parties" element={<PartiesPage />} />
          <Route path="parties/:id" element={<PartyPage />} />
          <Route path="products" element={<Placeholder title="Products & prices" />} />
          <Route path="products/:id" element={<Placeholder title="Product" />} />
          <Route path="orders" element={<Placeholder title="Orders" />} />
          <Route path="orders/:id" element={<Placeholder title="Order" />} />
          <Route path="rules" element={<Placeholder title="Rules" />} />
        </Route>
      </Routes>
    </MantineProvider>
  );
}
