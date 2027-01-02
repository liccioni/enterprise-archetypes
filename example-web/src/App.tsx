import "@mantine/core/styles.css";
import "@mantine/notifications/styles.css";
import { MantineProvider } from "@mantine/core";
import { Notifications } from "@mantine/notifications";
import { Route, Routes } from "react-router";
import { About } from "./components/About";
import { Shell } from "./layout/Shell";
import { CasePage } from "./cases/CasePage";
import { CasesPage } from "./cases/CasesPage";
import { PartiesPage } from "./parties/PartiesPage";
import { PartyPage } from "./parties/PartyPage";
import { OrderPage } from "./orders/OrderPage";
import { OrdersPage } from "./orders/OrdersPage";
import { OverviewPage } from "./overview/OverviewPage";
import { ProductPage } from "./products/ProductPage";
import { ProductsPage } from "./products/ProductsPage";
import { PlaygroundProvider } from "./rules/PlaygroundProvider";
import { ExchangeRatesPage } from "./money/ExchangeRatesPage";
import { RulesPage } from "./rules/RulesPage";
import { RolesPage } from "./roles/RolesPage";
import { UnitsPage } from "./units/UnitsPage";
import { KitchenOverviewPage } from "./kitchen/KitchenOverviewPage";
import { SitePage } from "./kitchen/SitePage";
import { ChecklistPage } from "./kitchen/ChecklistPage";
import { AlertsPage } from "./kitchen/AlertsPage";
import { theme } from "./theme";

/** The back office: the routes inside the shell. The router itself comes from the caller (main.tsx, or a test). */
export default function App() {
  return (
    <MantineProvider theme={theme} defaultColorScheme="light">
      <Notifications />
      <PlaygroundProvider>
        <Routes>
          <Route element={<Shell footer={<About />} />}>
            <Route index element={<OverviewPage />} />
            <Route path="parties" element={<PartiesPage />} />
            <Route path="parties/:id" element={<PartyPage />} />
            <Route path="roles" element={<RolesPage />} />
            <Route path="products" element={<ProductsPage />} />
            <Route path="products/:id" element={<ProductPage />} />
            <Route path="orders" element={<OrdersPage />} />
            <Route path="orders/:id" element={<OrderPage />} />
            <Route path="cases" element={<CasesPage />} />
            <Route path="cases/:id" element={<CasePage />} />
            <Route path="rules" element={<RulesPage />} />
            <Route path="exchange-rates" element={<ExchangeRatesPage />} />
            <Route path="units" element={<UnitsPage />} />
            <Route path="kitchen" element={<KitchenOverviewPage />} />
            <Route path="kitchen/sites/:id" element={<SitePage />} />
            <Route path="kitchen/checklists/:id" element={<ChecklistPage />} />
            <Route path="kitchen/alerts" element={<AlertsPage />} />
          </Route>
        </Routes>
      </PlaygroundProvider>
    </MantineProvider>
  );
}
