import React, { useEffect, useState, useCallback } from 'react';
import { Download } from 'lucide-react';
import {
  ResponsiveContainer,
  BarChart,
  Bar,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  PieChart,
  Pie,
  Cell,
} from 'recharts';
import { api, formatInr, getErrorMessage } from '../../services/api';
import { useAuth } from '../../hooks/useAuth';
import { useToast } from '../../components/Toast';
import type {
  DailyReportDto,
  WeeklyReportDto,
  MonthlyReportDto,
  YearlyReportDto,
  BreakdownReportDto,
} from '../../types';

const PIE_COLORS = ['#781F3B', '#D6A642', '#147D78', '#D76B55', '#571429'];

export const ReportsPage: React.FC = () => {
  const { hasRole } = useAuth();
  const isOwner = hasRole('OWNER');
  const { showToast } = useToast();

  const todayStr = new Date().toISOString().slice(0, 10);
  const [tab, setTab] = useState<'DAILY' | 'WEEKLY' | 'MONTHLY' | 'YEARLY' | 'BREAKDOWN'>('DAILY');
  const [date, setDate] = useState(todayStr);
  const [year, setYear] = useState(new Date().getFullYear());
  const [month, setMonth] = useState(new Date().getMonth() + 1);

  const [daily, setDaily] = useState<DailyReportDto | null>(null);
  const [weekly, setWeekly] = useState<WeeklyReportDto | null>(null);
  const [monthly, setMonthly] = useState<MonthlyReportDto | null>(null);
  const [yearly, setYearly] = useState<YearlyReportDto | null>(null);
  const [breakdown, setBreakdown] = useState<BreakdownReportDto | null>(null);

  const loadReport = useCallback(async () => {
    try {
      if (tab === 'DAILY') {
        const res = await api.get<DailyReportDto>(`/reports/daily?date=${date}`);
        setDaily(res.data);
      } else if (tab === 'WEEKLY') {
        const res = await api.get<WeeklyReportDto>(`/reports/weekly?startDate=${date}`);
        setWeekly(res.data);
      } else if (tab === 'MONTHLY') {
        const res = await api.get<MonthlyReportDto>(`/reports/monthly?year=${year}&month=${month}`);
        setMonthly(res.data);
      } else if (tab === 'YEARLY' && isOwner) {
        const res = await api.get<YearlyReportDto>(`/reports/yearly?year=${year}`);
        setYearly(res.data);
      } else if (tab === 'BREAKDOWN') {
        const res = await api.get<BreakdownReportDto>('/reports/breakdown');
        setBreakdown(res.data);
      }
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to load report'), 'error');
    }
  }, [tab, date, year, month, isOwner, showToast]);

  useEffect(() => {
    loadReport();
  }, [loadReport]);

  const handleExport = async (format: 'CSV' | 'PDF') => {
    const type = tab === 'BREAKDOWN' ? 'DAILY' : tab;
    try {
      const res = await api.get(
        `/reports/export?type=${type}&format=${format}&date=${date}&startDate=${date}&year=${year}&month=${month}`,
        { responseType: 'blob' }
      );
      const url = URL.createObjectURL(new Blob([res.data]));
      const a = document.createElement('a');
      a.href = url;
      a.download = `report-${type.toLowerCase()}.${format.toLowerCase()}`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      showToast(getErrorMessage(err, 'Export failed'), 'error');
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-3xl font-serif font-bold text-maroon">Reports & Sales Analytics</h1>
          <p className="text-sm text-gray-600">
            SQL-aggregated financial, category, employee, customer & inventory valuation reports
          </p>
        </div>

        <div className="flex gap-2">
          <button
            type="button"
            onClick={() => handleExport('CSV')}
            className="px-3.5 py-2 rounded-xl bg-teal text-white text-xs font-semibold hover:bg-teal-dark flex items-center gap-1.5"
          >
            <Download className="w-3.5 h-3.5" /> Export Excel/CSV
          </button>
          <button
            type="button"
            onClick={() => handleExport('PDF')}
            className="px-3.5 py-2 rounded-xl bg-maroon text-white text-xs font-semibold hover:bg-maroon-dark flex items-center gap-1.5"
          >
            <Download className="w-3.5 h-3.5" /> Export PDF
          </button>
        </div>
      </div>

      {/* Tabs & Date Controls */}
      <div className="bg-white rounded-2xl border border-gold/40 p-4 flex flex-wrap items-center justify-between gap-3 shadow-ethnic">
        <div className="flex flex-wrap gap-2">
          {(['DAILY', 'WEEKLY', 'MONTHLY', ...(isOwner ? ['YEARLY'] : []), 'BREAKDOWN'] as const).map(
            (t) => (
              <button
                key={t}
                type="button"
                onClick={() => setTab(t as typeof tab)}
                className={`px-3.5 py-1.5 rounded-xl text-xs font-bold border ${
                  tab === t
                    ? 'bg-maroon text-white border-maroon'
                    : 'bg-ivory-light text-maroon border-gold/50'
                }`}
              >
                {t}
              </button>
            )
          )}
        </div>

        <div className="flex items-center gap-2 text-xs">
          {(tab === 'DAILY' || tab === 'WEEKLY') && (
            <input
              type="date"
              value={date}
              onChange={(e) => setDate(e.target.value)}
              className="px-3 py-1.5 rounded-xl border border-gold/50"
            />
          )}
          {(tab === 'MONTHLY' || tab === 'YEARLY') && (
            <>
              <input
                type="number"
                value={year}
                onChange={(e) => setYear(Number(e.target.value))}
                className="w-24 px-3 py-1.5 rounded-xl border border-gold/50"
              />
              {tab === 'MONTHLY' && (
                <select
                  value={month}
                  onChange={(e) => setMonth(Number(e.target.value))}
                  className="px-3 py-1.5 rounded-xl border border-gold/50 bg-white"
                >
                  {Array.from({ length: 12 }, (_, i) => i + 1).map((m) => (
                    <option key={m} value={m}>
                      Month {m}
                    </option>
                  ))}
                </select>
              )}
            </>
          )}
        </div>
      </div>

      {tab === 'DAILY' && daily && (
        <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
          {[
            ['Total Invoices', daily.totalInvoices],
            ['Gross Sales', formatInr(daily.grossSales)],
            ['Discounts', formatInr(daily.discounts)],
            ['Tax Collected', formatInr(daily.taxCollected)],
            ['Net Sales', formatInr(daily.netSales)],
            ['Cash Collections', formatInr(daily.cashCollections)],
            ['UPI Collections', formatInr(daily.upiCollections)],
            ['Card Collections', formatInr(daily.cardCollections)],
            ['Products Sold', daily.productsSold],
            ['Returns Count', daily.returnsCount],
            ['Refunds Total', formatInr(daily.refundsTotal)],
            ['Net After Refunds', formatInr(daily.netAfterRefunds)],
          ].map(([k, v]) => (
            <div key={String(k)} className="bg-white rounded-2xl border border-gold/40 p-4 shadow-ethnic">
              <div className="text-[11px] font-bold uppercase text-maroon/70">{k}</div>
              <div className="text-xl font-bold text-[#2A181D] mt-1">{v}</div>
            </div>
          ))}
        </div>
      )}

      {tab === 'WEEKLY' && weekly && (
        <div className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic space-y-4">
          <div className="flex flex-wrap gap-6 text-sm">
            <div>Weekly Revenue: <strong className="text-maroon">{formatInr(weekly.weeklyRevenue)}</strong></div>
            <div>Transactions: <strong>{weekly.totalTransactions}</strong></div>
            <div>New Customers: <strong>{weekly.newCustomers}</strong></div>
            <div>Returning Customers: <strong>{weekly.returningCustomers}</strong></div>
            <div>Discounts: <strong>{formatInr(weekly.discountExpenditure)}</strong></div>
          </div>
          <div className="h-72">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={weekly.dailySeries}>
                <CartesianGrid strokeDasharray="3 3" stroke="#EFE0CA" />
                <XAxis dataKey="label" tick={{ fontSize: 11 }} />
                <YAxis tick={{ fontSize: 11 }} />
                <Tooltip formatter={(v: number) => formatInr(v)} />
                <Bar dataKey="revenue" fill="#781F3B" radius={[6, 6, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>
      )}

      {tab === 'MONTHLY' && monthly && (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <div className="lg:col-span-2 bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic">
            <h3 className="text-lg font-serif font-bold text-maroon mb-2">
              Monthly Daily Trend — {formatInr(monthly.monthlyRevenue)} ({monthly.totalTransactions} bills)
            </h3>
            <div className="h-72">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={monthly.dailyTrends}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#EFE0CA" />
                  <XAxis dataKey="label" tick={{ fontSize: 10 }} />
                  <YAxis tick={{ fontSize: 10 }} />
                  <Tooltip formatter={(v: number) => formatInr(v)} />
                  <Bar dataKey="revenue" fill="#147D78" radius={[4, 4, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          </div>

          <div className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic">
            <h3 className="text-lg font-serif font-bold text-maroon mb-2">Payment Distribution</h3>
            <div className="h-72">
              <ResponsiveContainer width="100%" height="100%">
                <PieChart>
                  <Pie
                    data={monthly.paymentDistribution}
                    dataKey="amount"
                    nameKey="method"
                    outerRadius={85}
                    label
                  >
                    {monthly.paymentDistribution.map((_, i) => (
                      <Cell key={i} fill={PIE_COLORS[i % PIE_COLORS.length]} />
                    ))}
                  </Pie>
                  <Tooltip formatter={(v: number) => formatInr(v)} />
                </PieChart>
              </ResponsiveContainer>
            </div>
          </div>
        </div>
      )}

      {tab === 'YEARLY' && yearly && (
        <div className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic space-y-4">
          <div className="flex flex-wrap gap-6 text-sm">
            <div>Yearly Revenue ({yearly.year}): <strong className="text-maroon">{formatInr(yearly.yearlyRevenue)}</strong></div>
            <div>Transactions: <strong>{yearly.totalTransactions}</strong></div>
            <div>Tax Collected: <strong>{formatInr(yearly.totalTax)}</strong></div>
            <div>Refunds: <strong>{formatInr(yearly.totalRefunds)}</strong></div>
          </div>
          <div className="h-72">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={yearly.monthlyTrends}>
                <CartesianGrid strokeDasharray="3 3" stroke="#EFE0CA" />
                <XAxis dataKey="label" />
                <YAxis />
                <Tooltip formatter={(v: number) => formatInr(v)} />
                <Bar dataKey="revenue" fill="#D6A642" radius={[6, 6, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>
      )}

      {tab === 'BREAKDOWN' && breakdown && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6 text-xs">
          <div className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic">
            <h3 className="text-lg font-serif font-bold text-maroon mb-3">Inventory Valuation</h3>
            <div className="grid grid-cols-2 gap-3">
              <div>Total Active SKUs: <strong>{breakdown.inventoryValuation.totalSkus}</strong></div>
              <div>Total Stock Units: <strong>{breakdown.inventoryValuation.totalUnitsInStock}</strong></div>
              <div>Cost Valuation: <strong>{formatInr(breakdown.inventoryValuation.totalCostValuation)}</strong></div>
              <div>Retail Valuation: <strong className="text-teal-dark">{formatInr(breakdown.inventoryValuation.totalRetailValuation)}</strong></div>
            </div>
          </div>

          <div className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic">
            <h3 className="text-lg font-serif font-bold text-maroon mb-3">Category-wise Sales (30d)</h3>
            {breakdown.categoryWiseSales.map((c) => (
              <div key={c.categoryName} className="flex justify-between py-1.5 border-b border-ivory-dark">
                <span className="font-semibold">{c.categoryName} ({c.unitsSold} units)</span>
                <span className="font-bold text-maroon">{formatInr(c.revenue)}</span>
              </div>
            ))}
          </div>

          <div className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic">
            <h3 className="text-lg font-serif font-bold text-maroon mb-3">Employee-wise Sales (30d)</h3>
            {breakdown.employeeWiseSales.map((e) => (
              <div key={e.employeeId} className="flex justify-between py-1.5 border-b border-ivory-dark">
                <span>{e.employeeName} ({e.invoicesCount} bills)</span>
                <span className="font-bold">{formatInr(e.totalSales)}</span>
              </div>
            ))}
          </div>

          <div className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic">
            <h3 className="text-lg font-serif font-bold text-maroon mb-3">Top Customer Spending</h3>
            {breakdown.topCustomerSpending.map((c) => (
              <div key={c.customerId} className="flex justify-between py-1.5 border-b border-ivory-dark">
                <span>{c.customerName} ({c.completedVisits} visits)</span>
                <span className="font-bold text-teal-dark">{formatInr(c.totalSpent)}</span>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
};
