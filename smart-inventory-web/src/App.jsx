import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import { getToken } from "./api";
import Layout from "./Layout";
import LoginPage from "./pages/LoginPage";
import DashboardPage from "./pages/DashboardPage";
import CategoriesPage from "./pages/CategoriesPage";
import VendorsPage from "./pages/VendorsPage";
import OfficesPage from "./pages/OfficesPage";
import UnitsPage from "./pages/UnitsPage";
import ItemsPage from "./pages/ItemsPage";
import StockPage from "./pages/StockPage";
import TransfersPage from "./pages/TransfersPage";
import ReturnsPage from "./pages/ReturnsPage";
import PasswordPage from "./pages/PasswordPage";

function RequireAuth({ children }) {
  if (!getToken()) {
    return <Navigate to="/login" replace />;
  }
  return children;
}

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route
          path="/"
          element={
            <RequireAuth>
              <Layout />
            </RequireAuth>
          }
        >
          <Route index element={<DashboardPage />} />
          <Route path="categories" element={<CategoriesPage />} />
          <Route path="vendors" element={<VendorsPage />} />
          <Route path="offices" element={<OfficesPage />} />
          <Route path="units" element={<UnitsPage />} />
          <Route path="items" element={<ItemsPage />} />
          <Route path="stock" element={<StockPage />} />
          <Route path="transfers" element={<TransfersPage />} />
          <Route path="returns" element={<ReturnsPage />} />
          <Route path="password" element={<PasswordPage />} />
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  );
}
