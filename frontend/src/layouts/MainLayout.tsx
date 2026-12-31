import React, { useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  LayoutDashboard,
  ScanBarcode,
  ShoppingBag,
  Boxes,
  Barcode,
  Users,
  Sparkles,
  FileText,
  RotateCcw,
  BarChart3,
  Settings,
  LogOut,
  Menu,
  X,
} from 'lucide-react';
import { useAuth } from '../hooks/useAuth';
import { useStoreSettings } from '../hooks/useStoreSettings';
import { PaisleyEmblem } from '../components/EthnicMotifs';
import type { UserRole } from '../types';

interface NavItem {
  to: string;
  label: string;
  icon: React.ReactNode;
  roles: UserRole[];
}

const NAV_ITEMS: NavItem[] = [
  { to: '/dashboard', label: 'Dashboard', icon: <LayoutDashboard className="w-4 h-4" />, roles: ['OWNER', 'MANAGER'] },
  { to: '/billing', label: 'Billing POS', icon: <ScanBarcode className="w-4 h-4" />, roles: ['OWNER', 'MANAGER', 'CASHIER'] },
  { to: '/products', label: 'Products & Variants', icon: <ShoppingBag className="w-4 h-4" />, roles: ['OWNER', 'MANAGER', 'CASHIER'] },
  { to: '/barcodes', label: 'Barcodes', icon: <Barcode className="w-4 h-4" />, roles: ['OWNER', 'MANAGER'] },
  { to: '/inventory', label: 'Inventory', icon: <Boxes className="w-4 h-4" />, roles: ['OWNER', 'MANAGER', 'CASHIER'] },
  { to: '/customers', label: 'Customers & CRM', icon: <Users className="w-4 h-4" />, roles: ['OWNER', 'MANAGER', 'CASHIER'] },
  { to: '/loyalty', label: 'Loyalty & Discounts', icon: <Sparkles className="w-4 h-4" />, roles: ['OWNER', 'MANAGER'] },
  { to: '/invoices', label: 'Sales & Invoices', icon: <FileText className="w-4 h-4" />, roles: ['OWNER', 'MANAGER', 'CASHIER'] },
  { to: '/returns', label: 'Returns & Exchanges', icon: <RotateCcw className="w-4 h-4" />, roles: ['OWNER', 'MANAGER'] },
  { to: '/reports', label: 'Reports & Analytics', icon: <BarChart3 className="w-4 h-4" />, roles: ['OWNER', 'MANAGER'] },
  { to: '/settings', label: 'Settings & Admin', icon: <Settings className="w-4 h-4" />, roles: ['OWNER'] },
];

export const MainLayout: React.FC = () => {
  const { user, logout } = useAuth();
  const { settings } = useStoreSettings();
  const navigate = useNavigate();
  const [sidebarOpen, setSidebarOpen] = useState(false);

  const visibleNav = NAV_ITEMS.filter((item) => user && item.roles.includes(user.role));

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  return (
    <div className="min-h-screen flex ethnic-paisley-bg">
      {/* Mobile overlay */}
      {sidebarOpen && (
        <div
          className="fixed inset-0 bg-black/40 z-30 lg:hidden no-print"
          onClick={() => setSidebarOpen(false)}
        />
      )}

      {/* Sidebar */}
      <aside
        className={`fixed lg:static inset-y-0 left-0 z-40 w-64 bg-maroon text-ivory flex flex-col border-r-2 border-gold shadow-xl transition-transform duration-200 no-print ${
          sidebarOpen ? 'translate-x-0' : '-translate-x-full lg:translate-x-0'
        }`}
      >
        <div className="p-5 border-b border-gold/30 flex items-center justify-between">
          <div className="flex items-center gap-3">
            <PaisleyEmblem className="w-9 h-9 shrink-0" />
            <div>
              <h1 className="font-serif text-lg font-bold text-gold-light leading-tight">
                {settings?.shopName || 'Sneha Sarees'}
              </h1>
              <span className="text-[10px] uppercase tracking-widest text-ivory/75">
                Retail Billing Suite
              </span>
            </div>
          </div>
          <button
            type="button"
            className="lg:hidden text-ivory"
            onClick={() => setSidebarOpen(false)}
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        <nav className="flex-1 overflow-y-auto p-3 space-y-1">
          {visibleNav.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              onClick={() => setSidebarOpen(false)}
              className={({ isActive }) =>
                `flex items-center gap-3 px-3.5 py-2.5 rounded-xl text-sm font-medium transition ${
                  isActive
                    ? 'bg-gold text-[#2A181D] font-bold shadow'
                    : 'text-ivory/90 hover:bg-maroon-light/60 hover:text-white'
                }`
              }
            >
              {item.icon}
              <span>{item.label}</span>
            </NavLink>
          ))}
        </nav>

        <div className="p-4 border-t border-gold/30 bg-maroon-dark/60">
          <div className="flex items-center justify-between gap-2">
            <div className="min-w-0">
              <div className="text-sm font-semibold text-white truncate">{user?.fullName}</div>
              <div className="inline-block mt-0.5 px-2 py-0.5 rounded-full text-[10px] font-bold uppercase tracking-wider bg-gold/20 text-gold-light border border-gold/40">
                {user?.role}
              </div>
            </div>
            <button
              type="button"
              onClick={handleLogout}
              title="Sign Out"
              className="p-2 rounded-lg text-ivory/80 hover:text-white hover:bg-white/10 transition"
            >
              <LogOut className="w-4 h-4" />
            </button>
          </div>
        </div>
      </aside>

      {/* Main Content */}
      <div className="flex-1 flex flex-col min-w-0">
        <header className="bg-white/90 backdrop-blur border-b border-gold/40 px-4 lg:px-6 py-3 flex items-center justify-between sticky top-0 z-20 no-print">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => setSidebarOpen(true)}
              className="lg:hidden p-2 rounded-lg border border-gold/40 text-maroon"
            >
              <Menu className="w-5 h-5" />
            </button>
            <div className="text-xs text-maroon/80 font-medium hidden sm:block">
              {settings?.gstEnabled ? (
                <span className="px-2.5 py-1 rounded-full bg-teal/10 text-teal font-semibold border border-teal/30">
                  GST Active • {settings.gstin} ({settings.defaultPricingMode})
                </span>
              ) : (
                <span className="px-2.5 py-1 rounded-full bg-ivory text-maroon border border-gold/50">
                  GST Not Configured (Configure in Settings)
                </span>
              )}
            </div>
          </div>

          <div className="flex items-center gap-3">
            <NavLink
              to="/billing"
              className="px-4 py-2 rounded-xl bg-maroon text-white text-xs sm:text-sm font-semibold hover:bg-maroon-dark border border-gold/50 transition flex items-center gap-2 shadow-sm"
            >
              <ScanBarcode className="w-4 h-4 text-gold-light" />
              <span>Quick Billing POS</span>
            </NavLink>
          </div>
        </header>

        <main className="flex-1 p-4 lg:p-6 overflow-x-hidden">
          <Outlet />
        </main>
      </div>
    </div>
  );
};
