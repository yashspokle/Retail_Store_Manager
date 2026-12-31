import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  IndianRupee,
  ReceiptText,
  ShoppingBag,
  Users,
  AlertTriangle,
  ArrowRight,
} from 'lucide-react';
import {
  ResponsiveContainer,
  AreaChart,
  Area,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  BarChart,
  Bar,
} from 'recharts';
import { api, formatInr, getErrorMessage } from '../../services/api';
import type {
  DailyReportDto,
  WeeklyReportDto,
  InventoryItemDto,
  SaleDto,
  PageResponse,
} from '../../types';
import { StatCard } from '../../components/StatCard';
import { useToast } from '../../components/Toast';

export const DashboardPage: React.FC = () => {
  const [daily, setDaily] = useState<DailyReportDto | null>(null);
  const [weekly, setWeekly] = useState<WeeklyReportDto | null>(null);
  const [lowStock, setLowStock] = useState<InventoryItemDto[]>([]);
  const [recentSales, setRecentSales] = useState<SaleDto[]>([]);
  const [loading, setLoading] = useState(true);
  const { showToast } = useToast();

  useEffect(() => {
    setLoading(true);
    Promise.all([
      api.get<DailyReportDto>('/reports/daily'),
      api.get<WeeklyReportDto>('/reports/weekly'),
      api.get<InventoryItemDto[]>('/inventory/low-stock'),
      api.get<PageResponse<SaleDto>>('/sales?page=0&size=8'),
    ])
      .then(([d, w, ls, s]) => {
        setDaily(d.data);
        setWeekly(w.data);
        setLowStock(ls.data);
        setRecentSales(s.data.content);
      })
      .catch((err) => showToast(getErrorMessage(err, 'Failed to load dashboard'), 'error'))
      .finally(() => setLoading(false));
  }, [showToast]);

  if (loading) {
    return <div className="p-8 text-center text-maroon font-medium">Loading showroom analytics...</div>;
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-3xl font-serif font-bold text-maroon">Showroom Overview</h1>
          <p className="text-sm text-gray-600">Real-time billing, collections, loyalty & inventory alerts</p>
        </div>
        <Link
          to="/billing"
          className="px-5 py-2.5 rounded-xl bg-maroon text-white font-semibold text-sm hover:bg-maroon-dark border border-gold shadow-ethnic flex items-center gap-2"
        >
          <span>Open Billing Counter</span>
          <ArrowRight className="w-4 h-4 text-gold-light" />
        </Link>
      </div>

      {/* KPI Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-5 gap-4">
        <StatCard
          label="Today's Revenue"
          value={formatInr(daily?.netSales)}
          sublabel={`Cash ${formatInr(daily?.cashCollections)} • UPI ${formatInr(daily?.upiCollections)}`}
          icon={<IndianRupee className="w-5 h-5" />}
          accent="maroon"
        />
        <StatCard
          label="Total Bills Today"
          value={daily?.totalInvoices ?? 0}
          sublabel={`Returns: ${daily?.returnsCount ?? 0} (${formatInr(daily?.refundsTotal)})`}
          icon={<ReceiptText className="w-5 h-5" />}
          accent="gold"
        />
        <StatCard
          label="Products Sold"
          value={daily?.productsSold ?? 0}
          sublabel={`Discounts: ${formatInr(daily?.discounts)}`}
          icon={<ShoppingBag className="w-5 h-5" />}
          accent="teal"
        />
        <StatCard
          label="Returning Patrons"
          value={daily?.returningCustomersToday ?? 0}
          sublabel={`Weekly new: ${weekly?.newCustomers ?? 0}`}
          icon={<Users className="w-5 h-5" />}
          accent="gold"
        />
        <StatCard
          label="Low-Stock Alerts"
          value={daily?.lowStockAlertsCount ?? lowStock.length}
          sublabel="Variants at or below threshold"
          icon={<AlertTriangle className="w-5 h-5" />}
          accent="coral"
        />
      </div>

      {/* Charts */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="lg:col-span-2 bg-white rounded-2xl border border-gold/40 p-5 shadow-ethnic">
          <h2 className="text-xl font-serif font-bold text-maroon mb-1">7-Day Sales Trend</h2>
          <p className="text-xs text-gray-500 mb-4">Daily net revenue across all payment modes</p>
          <div className="h-64">
            <ResponsiveContainer width="100%" height="100%">
              <AreaChart data={weekly?.dailySeries || []}>
                <defs>
                  <linearGradient id="maroonGrad" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="5%" stopColor="#781F3B" stopOpacity={0.35} />
                    <stop offset="95%" stopColor="#781F3B" stopOpacity={0.02} />
                  </linearGradient>
                </defs>
                <CartesianGrid strokeDasharray="3 3" stroke="#EFE0CA" />
                <XAxis dataKey="label" tick={{ fontSize: 11 }} />
                <YAxis tick={{ fontSize: 11 }} />
                <Tooltip formatter={(v: number) => formatInr(v)} />
                <Area
                  type="monotone"
                  dataKey="revenue"
                  stroke="#781F3B"
                  strokeWidth={2.5}
                  fill="url(#maroonGrad)"
                />
              </AreaChart>
            </ResponsiveContainer>
          </div>
        </div>

        <div className="bg-white rounded-2xl border border-gold/40 p-5 shadow-ethnic">
          <h2 className="text-xl font-serif font-bold text-maroon mb-1">Top Selling Items (Week)</h2>
          <p className="text-xs text-gray-500 mb-4">Best performing ethnic wear SKUs</p>
          <div className="h-64">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={(weekly?.bestSellingProducts || []).slice(0, 5)} layout="vertical">
                <CartesianGrid strokeDasharray="3 3" stroke="#EFE0CA" />
                <XAxis type="number" tick={{ fontSize: 10 }} />
                <YAxis dataKey="sku" type="category" width={85} tick={{ fontSize: 10 }} />
                <Tooltip formatter={(v: number) => formatInr(v)} />
                <Bar dataKey="totalRevenue" fill="#147D78" radius={[0, 6, 6, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>
      </div>

      {/* Low Stock & Recent Transactions */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="bg-white rounded-2xl border border-gold/40 p-5 shadow-ethnic">
          <div className="flex items-center justify-between mb-3">
            <h2 className="text-xl font-serif font-bold text-maroon">Low-Stock Alerts</h2>
            <Link to="/inventory" className="text-xs font-semibold text-teal hover:underline">
              Manage Stock →
            </Link>
          </div>
          {lowStock.length === 0 ? (
            <p className="text-sm text-gray-500 py-6 text-center">All variants are well-stocked.</p>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-xs text-left">
                <thead>
                  <tr className="border-b border-gold/40 text-maroon uppercase">
                    <th className="py-2">Product</th>
                    <th className="py-2">SKU</th>
                    <th className="py-2 text-right">On Hand</th>
                    <th className="py-2 text-right">Threshold</th>
                  </tr>
                </thead>
                <tbody>
                  {lowStock.slice(0, 7).map((item) => (
                    <tr key={item.id} className="border-b border-ivory-dark/70">
                      <td className="py-2 font-medium">{item.productName}</td>
                      <td className="py-2 text-gray-500">{item.sku}</td>
                      <td className="py-2 text-right font-bold text-coral-dark">{item.quantityOnHand}</td>
                      <td className="py-2 text-right text-gray-500">{item.lowStockThreshold}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>

        <div className="bg-white rounded-2xl border border-gold/40 p-5 shadow-ethnic">
          <div className="flex items-center justify-between mb-3">
            <h2 className="text-xl font-serif font-bold text-maroon">Recent Transactions</h2>
            <Link to="/invoices" className="text-xs font-semibold text-teal hover:underline">
              View All Bills →
            </Link>
          </div>
          {recentSales.length === 0 ? (
            <p className="text-sm text-gray-500 py-6 text-center">No transactions recorded yet.</p>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-xs text-left">
                <thead>
                  <tr className="border-b border-gold/40 text-maroon uppercase">
                    <th className="py-2">Invoice</th>
                    <th className="py-2">Customer</th>
                    <th className="py-2">Status</th>
                    <th className="py-2 text-right">Net</th>
                  </tr>
                </thead>
                <tbody>
                  {recentSales.map((s) => (
                    <tr key={s.id} className="border-b border-ivory-dark/70">
                      <td className="py-2 font-semibold text-maroon">{s.invoiceNumber}</td>
                      <td className="py-2">{s.customerName || 'Walk-in'}</td>
                      <td className="py-2">
                        <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-ivory text-maroon">
                          {s.status}
                        </span>
                      </td>
                      <td className="py-2 text-right font-bold">{formatInr(s.netPayableAmount)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
