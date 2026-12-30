import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import { AuthProvider } from "./auth/AuthContext";
import { Layout } from "./components/Layout";
import { ProtectedRoute } from "./components/ProtectedRoute";
import { AuditLogPage } from "./pages/AuditLogPage";
import { BranchOfficesPage } from "./pages/BranchOfficesPage";
import { CategoriesPage } from "./pages/CategoriesPage";
import { ChangePasswordPage } from "./pages/ChangePasswordPage";
import { DashboardPage } from "./pages/DashboardPage";
import { LoginPage } from "./pages/LoginPage";
import { ReturnsPage } from "./pages/ReturnsPage";
import { StockLotsPage } from "./pages/StockLotsPage";
import { StockMovementsPage } from "./pages/StockMovementsPage";
import { TransfersPage } from "./pages/TransfersPage";
import { UnitsPage } from "./pages/UnitsPage";
import { UsersPage } from "./pages/UsersPage";
import { VendorsPage } from "./pages/VendorsPage";

export function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route element={<ProtectedRoute />}>
            <Route element={<Layout />}>
              <Route path="/" element={<DashboardPage />} />
              <Route path="/stock-lots" element={<StockLotsPage />} />
              <Route path="/transfers" element={<TransfersPage />} />
              <Route path="/returns" element={<ReturnsPage />} />
              <Route path="/stock-movements" element={<StockMovementsPage />} />
              <Route path="/categories" element={<CategoriesPage />} />
              <Route path="/vendors" element={<VendorsPage />} />
              <Route path="/branch-offices" element={<BranchOfficesPage />} />
              <Route path="/units" element={<UnitsPage />} />
              <Route path="/change-password" element={<ChangePasswordPage />} />
              <Route element={<ProtectedRoute allowedRoles={["ADMIN"]} />}>
                <Route path="/users" element={<UsersPage />} />
                <Route path="/audit-log" element={<AuditLogPage />} />
              </Route>
            </Route>
          </Route>
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}
