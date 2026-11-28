import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import { AdminPage } from "./pages/AdminPage";
import { CustomerAppPage } from "./pages/CustomerAppPage";
import { DisplayPage } from "./pages/DisplayPage";
import { DriverPage } from "./pages/DriverPage";
import { HomePage } from "./pages/HomePage";
import { KitchenPage } from "./pages/KitchenPage";
import { PosPage } from "./pages/PosPage";
import { TotemPage } from "./pages/TotemPage";

export function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<HomePage />} />
        <Route path="/app" element={<CustomerAppPage />} />
        <Route path="/totem" element={<TotemPage />} />
        <Route path="/display" element={<DisplayPage />} />
        <Route path="/kitchen" element={<KitchenPage />} />
        <Route path="/pos" element={<PosPage />} />
        <Route path="/driver" element={<DriverPage />} />
        <Route path="/admin" element={<AdminPage />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  );
}
