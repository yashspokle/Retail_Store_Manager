import React from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider, useAuth } from '../hooks/useAuth';
import { StoreSettingsProvider } from '../hooks/useStoreSettings';
import { ToastProvider } from '../components/Toast';
import { MainLayout } from '../layouts/MainLayout';
import { LoginPage } from '../modules/auth/LoginPage';
import { DashboardPage } from '../modules/dashboard/DashboardPage';
import { BillingPosPage } from '../modules/billing/BillingPosPage';
import { ProductsPage } from '../modules/products/ProductsPage';
import { BarcodesPage } from '../modules/barcode/BarcodesPage';
import { InventoryPage } from '../modules/inventory/InventoryPage';
import { CustomersPage } from '../modules/customers/CustomersPage';
import { LoyaltyPage } from '../modules/discounts/LoyaltyPage';
import { InvoicesPage } from '../modules/invoices/InvoicesPage';
import { ReturnsPage } from '../modules/returns/ReturnsPage';
import { ReportsPage } from '../modules/reports/ReportsPage';
import { SettingsPage } from '../modules/settings/SettingsPage';
import type { UserRole } from '../types';

const RequireAuth: React.FC<{ children: React.ReactNode; roles?: UserRole[] }> = ({
  children,
  roles,
}) => {
  const { user, loading } = useAuth();
  if (loading) {
    return (
      <div className="min-h-screen flex items-center justify-center ethnic-paisley-bg text-maroon font-serif text-xl">
        Loading Showroom Session...
      </div>
    );
  }
  if (!user) return <Navigate to="/login" replace />;
  if (roles && !roles.includes(user.role)) {
    return <Navigate to={user.role === 'CASHIER' ? '/billing' : '/dashboard'} replace />;
  }
  return <>{children}</>;
};

const RootRedirect: React.FC = () => {
  const { user } = useAuth();
  if (!user) return <Navigate to="/login" replace />;
  return <Navigate to={user.role === 'CASHIER' ? '/billing' : '/dashboard'} replace />;
};

export const App: React.FC = () => {
  return (
    <BrowserRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
      <ToastProvider>
        <AuthProvider>
          <StoreSettingsProvider>
            <Routes>
              <Route path="/login" element={<LoginPage />} />
              <Route
                path="/"
                element={
                  <RequireAuth>
                    <MainLayout />
                  </RequireAuth>
                }
              >
                <Route index element={<RootRedirect />} />
                <Route
                  path="dashboard"
                  element={
                    <RequireAuth roles={['OWNER', 'MANAGER']}>
                      <DashboardPage />
                    </RequireAuth>
                  }
                />
                <Route path="billing" element={<BillingPosPage />} />
                <Route path="products" element={<ProductsPage />} />
                <Route
                  path="barcodes"
                  element={
                    <RequireAuth roles={['OWNER', 'MANAGER']}>
                      <BarcodesPage />
                    </RequireAuth>
                  }
                />
                <Route path="inventory" element={<InventoryPage />} />
                <Route path="customers" element={<CustomersPage />} />
                <Route
                  path="loyalty"
                  element={
                    <RequireAuth roles={['OWNER', 'MANAGER']}>
                      <LoyaltyPage />
                    </RequireAuth>
                  }
                />
                <Route path="invoices" element={<InvoicesPage />} />
                <Route
                  path="returns"
                  element={
                    <RequireAuth roles={['OWNER', 'MANAGER']}>
                      <ReturnsPage />
                    </RequireAuth>
                  }
                />
                <Route
                  path="reports"
                  element={
                    <RequireAuth roles={['OWNER', 'MANAGER']}>
                      <ReportsPage />
                    </RequireAuth>
                  }
                />
                <Route
                  path="settings"
                  element={
                    <RequireAuth roles={['OWNER']}>
                      <SettingsPage />
                    </RequireAuth>
                  }
                />
              </Route>
              <Route path="*" element={<Navigate to="/" replace />} />
            </Routes>
          </StoreSettingsProvider>
        </AuthProvider>
      </ToastProvider>
    </BrowserRouter>
  );
};

export default App;
