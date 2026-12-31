import React, { useEffect, useState, useCallback } from 'react';
import { Printer, Search, Ban } from 'lucide-react';
import { api, formatInr, getErrorMessage } from '../../services/api';
import { useAuth } from '../../hooks/useAuth';
import { useToast } from '../../components/Toast';
import { InvoicePreviewModal } from '../../components/InvoicePreviewModal';
import type { SaleDto, PageResponse } from '../../types';

export const InvoicesPage: React.FC = () => {
  const { hasRole } = useAuth();
  const canCancel = hasRole('OWNER', 'MANAGER');
  const { showToast } = useToast();

  const [sales, setSales] = useState<SaleDto[]>([]);
  const [search, setSearch] = useState('');
  const [previewInvoiceId, setPreviewInvoiceId] = useState<string | null>(null);

  const loadSales = useCallback(async () => {
    try {
      const res = await api.get<PageResponse<SaleDto>>(
        `/sales?page=0&size=50${search ? `&search=${encodeURIComponent(search)}` : ''}`
      );
      setSales(res.data.content);
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to load invoices'), 'error');
    }
  }, [search, showToast]);

  useEffect(() => {
    loadSales();
  }, [loadSales]);

  const handleCancelSale = async (sale: SaleDto) => {
    const reason = window.prompt(`Enter cancellation reason for ${sale.invoiceNumber}:`);
    if (!reason || !reason.trim()) return;
    try {
      await api.post(`/sales/${sale.id}/cancel`, { reason });
      showToast(`Invoice ${sale.invoiceNumber} cancelled and stock restored`);
      loadSales();
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to cancel invoice'), 'error');
    }
  };

  return (
    <div className="space-y-5">
      <div>
        <h1 className="text-3xl font-serif font-bold text-maroon">Sales & Invoices</h1>
        <p className="text-sm text-gray-600">
          Reprint immutable A4 & 80mm thermal invoice snapshots or process cancellations
        </p>
      </div>

      <div className="bg-white rounded-2xl border border-gold/40 p-4 shadow-ethnic">
        <div className="relative max-w-md">
          <Search className="w-4 h-4 text-gray-400 absolute left-3 top-3" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search by invoice number (e.g. ETH-000001)..."
            className="w-full pl-9 pr-3 py-2 rounded-xl border border-gold/50 text-sm"
          />
        </div>
      </div>

      <div className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic overflow-x-auto">
        <table className="w-full text-xs text-left">
          <thead>
            <tr className="border-b border-gold/40 text-maroon uppercase">
              <th className="py-2">Invoice #</th>
              <th className="py-2">Date</th>
              <th className="py-2">Customer</th>
              <th className="py-2">Status</th>
              <th className="py-2 text-right">Discount</th>
              <th className="py-2 text-right">Tax</th>
              <th className="py-2 text-right">Net Payable</th>
              <th className="py-2 text-right">Actions</th>
            </tr>
          </thead>
          <tbody>
            {sales.map((s) => (
              <tr key={s.id} className="border-b border-ivory-dark/70">
                <td className="py-2.5 font-mono font-bold text-maroon">{s.invoiceNumber}</td>
                <td className="py-2.5">{new Date(s.saleDate).toLocaleString('en-IN')}</td>
                <td className="py-2.5">
                  {s.customerName || 'Walk-in'}
                  {s.customerMobile ? ` (${s.customerMobile})` : ''}
                </td>
                <td className="py-2.5">
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-ivory text-maroon">
                    {s.status}
                  </span>
                </td>
                <td className="py-2.5 text-right">{formatInr(s.totalDiscountAmount)}</td>
                <td className="py-2.5 text-right">{formatInr(s.totalTaxAmount)}</td>
                <td className="py-2.5 text-right font-bold">{formatInr(s.netPayableAmount)}</td>
                <td className="py-2.5 text-right space-x-2">
                  {s.invoiceId && (
                    <button
                      type="button"
                      onClick={() => setPreviewInvoiceId(s.invoiceId!)}
                      className="px-2.5 py-1 rounded-lg bg-teal text-white font-semibold hover:bg-teal-dark inline-flex items-center gap-1"
                    >
                      <Printer className="w-3 h-3" /> Print / PDF
                    </button>
                  )}
                  {canCancel && s.status === 'COMPLETED' && (
                    <button
                      type="button"
                      onClick={() => handleCancelSale(s)}
                      className="px-2.5 py-1 rounded-lg border border-coral text-coral-dark font-semibold hover:bg-coral/10 inline-flex items-center gap-1"
                    >
                      <Ban className="w-3 h-3" /> Cancel
                    </button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <InvoicePreviewModal
        invoiceId={previewInvoiceId}
        open={Boolean(previewInvoiceId)}
        onClose={() => setPreviewInvoiceId(null)}
      />
    </div>
  );
};
