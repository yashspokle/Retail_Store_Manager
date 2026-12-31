import React, { useEffect, useState, useCallback } from 'react';
import { RotateCcw, Search } from 'lucide-react';
import { api, formatInr, getErrorMessage } from '../../services/api';
import { useToast } from '../../components/Toast';
import type { SaleDto, SalesReturnDto, PageResponse, PaymentMethod } from '../../types';

export const ReturnsPage: React.FC = () => {
  const { showToast } = useToast();
  const [invoiceSearch, setInvoiceSearch] = useState('');
  const [foundSale, setFoundSale] = useState<SaleDto | null>(null);
  const [selectedItems, setSelectedItems] = useState<
    Record<string, { qty: number; condition: 'RESALABLE' | 'DAMAGED'; inspected: boolean }>
  >({});
  const [refundMethod, setRefundMethod] = useState<PaymentMethod>('CASH');
  const [reason, setReason] = useState('');
  const [returnsList, setReturnsList] = useState<SalesReturnDto[]>([]);

  const loadReturns = useCallback(async () => {
    try {
      const res = await api.get<PageResponse<SalesReturnDto>>('/returns?page=0&size=25');
      setReturnsList(res.data.content);
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to load returns'), 'error');
    }
  }, [showToast]);

  useEffect(() => {
    loadReturns();
  }, [loadReturns]);

  const handleFindInvoice = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!invoiceSearch.trim()) return;
    try {
      const res = await api.get<SaleDto>(`/sales/by-invoice/${encodeURIComponent(invoiceSearch.trim())}`);
      setFoundSale(res.data);
      const init: Record<string, { qty: number; condition: 'RESALABLE' | 'DAMAGED'; inspected: boolean }> = {};
      res.data.items.forEach((it) => {
        init[it.id] = { qty: 0, condition: 'RESALABLE', inspected: true };
      });
      setSelectedItems(init);
    } catch (err) {
      setFoundSale(null);
      showToast(getErrorMessage(err, 'Invoice not found'), 'error');
    }
  };

  const handleProcessReturn = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!foundSale) return;
    const itemsPayload = Object.entries(selectedItems)
      .filter(([, v]) => v.qty > 0)
      .map(([saleItemId, v]) => ({
        saleItemId,
        quantity: v.qty,
        stockCondition: v.condition,
        inspected: v.inspected,
      }));

    if (itemsPayload.length === 0) {
      showToast('Specify return quantity for at least one item', 'error');
      return;
    }

    try {
      const res = await api.post<SalesReturnDto>('/returns', {
        originalSaleId: foundSale.id,
        refundMethod,
        reason,
        items: itemsPayload,
      });
      showToast(`Return ${res.data.returnNumber} processed (${formatInr(res.data.totalRefundAmount)})`);
      setFoundSale(null);
      setInvoiceSearch('');
      setReason('');
      loadReturns();
    } catch (err) {
      showToast(getErrorMessage(err, 'Return failed'), 'error');
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-3xl font-serif font-bold text-maroon">Returns & Exchanges</h1>
        <p className="text-sm text-gray-600">
          Inspect returned garments: only resalable inspected items are restocked
        </p>
      </div>

      <div className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic space-y-4">
        <form onSubmit={handleFindInvoice} className="flex flex-wrap gap-2 items-center">
          <div className="relative flex-1 min-w-[240px]">
            <Search className="w-4 h-4 text-gray-400 absolute left-3 top-3" />
            <input
              type="text"
              value={invoiceSearch}
              onChange={(e) => setInvoiceSearch(e.target.value)}
              placeholder="Enter original invoice number (e.g. ETH-000001)"
              className="w-full pl-9 pr-3 py-2 rounded-xl border border-gold/50 text-sm"
            />
          </div>
          <button
            type="submit"
            className="px-4 py-2 rounded-xl bg-teal text-white text-sm font-semibold hover:bg-teal-dark"
          >
            Find Original Bill
          </button>
        </form>

        {foundSale && (
          <form onSubmit={handleProcessReturn} className="space-y-4 pt-3 border-t border-gold/30 text-xs">
            <div className="font-bold text-sm text-maroon">
              Invoice {foundSale.invoiceNumber} • {foundSale.customerName || 'Walk-in'} • Net:{' '}
              {formatInr(foundSale.netPayableAmount)}
            </div>

            <table className="w-full text-left">
              <thead>
                <tr className="border-b border-gold/40 text-maroon uppercase">
                  <th className="py-2">Product / SKU</th>
                  <th className="py-2 text-right">Billed Qty</th>
                  <th className="py-2 text-right">Return Qty</th>
                  <th className="py-2">Inspection Condition</th>
                </tr>
              </thead>
              <tbody>
                {foundSale.items.map((item) => {
                  const sel = selectedItems[item.id] || {
                    qty: 0,
                    condition: 'RESALABLE',
                    inspected: true,
                  };
                  return (
                    <tr key={item.id} className="border-b border-ivory-dark">
                      <td className="py-2">
                        <span className="font-semibold">{item.productName}</span> ({item.sku})
                      </td>
                      <td className="py-2 text-right">{item.quantity}</td>
                      <td className="py-2 text-right">
                        <input
                          type="number"
                          min={0}
                          max={item.quantity}
                          value={sel.qty}
                          onChange={(e) =>
                            setSelectedItems((prev) => ({
                              ...prev,
                              [item.id]: { ...sel, qty: Number(e.target.value) || 0 },
                            }))
                          }
                          className="w-20 px-2 py-1 rounded border border-gold/50 text-right"
                        />
                      </td>
                      <td className="py-2">
                        <select
                          value={sel.condition}
                          onChange={(e) =>
                            setSelectedItems((prev) => ({
                              ...prev,
                              [item.id]: {
                                ...sel,
                                condition: e.target.value as 'RESALABLE' | 'DAMAGED',
                              },
                            }))
                          }
                          className="px-2 py-1 rounded border border-gold/50 bg-white"
                        >
                          <option value="RESALABLE">RESALABLE (Inspected & Restock)</option>
                          <option value="DAMAGED">DAMAGED (Do Not Restock)</option>
                        </select>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>

            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
              <select
                value={refundMethod}
                onChange={(e) => setRefundMethod(e.target.value as PaymentMethod)}
                className="px-3 py-2 rounded-xl border border-gold/50 bg-white"
              >
                <option value="CASH">Refund via CASH</option>
                <option value="UPI">Refund via UPI</option>
                <option value="CARD">Refund via CARD</option>
                <option value="BANK_TRANSFER">Refund via BANK</option>
              </select>
              <input
                type="text"
                required
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                placeholder="Return reason *"
                className="sm:col-span-2 px-3 py-2 rounded-xl border border-gold/50"
              />
            </div>

            <button
              type="submit"
              className="px-5 py-2.5 rounded-xl bg-maroon text-white font-semibold hover:bg-maroon-dark flex items-center gap-2"
            >
              <RotateCcw className="w-4 h-4" /> Process Return & Refund
            </button>
          </form>
        )}
      </div>

      <div className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic overflow-x-auto">
        <h2 className="text-xl font-serif font-bold text-maroon mb-3">Return History</h2>
        <table className="w-full text-xs text-left">
          <thead>
            <tr className="border-b border-gold/40 text-maroon uppercase">
              <th className="py-2">Return #</th>
              <th className="py-2">Original Bill</th>
              <th className="py-2">Date</th>
              <th className="py-2">Method</th>
              <th className="py-2 text-right">Refund Amount</th>
              <th className="py-2">Reason</th>
            </tr>
          </thead>
          <tbody>
            {returnsList.map((r) => (
              <tr key={r.id} className="border-b border-ivory-dark/70">
                <td className="py-2 font-mono font-bold text-maroon">{r.returnNumber}</td>
                <td className="py-2 font-mono">{r.originalInvoiceNumber}</td>
                <td className="py-2">{new Date(r.createdAt).toLocaleString('en-IN')}</td>
                <td className="py-2">{r.refundMethod}</td>
                <td className="py-2 text-right font-bold text-coral-dark">
                  {formatInr(r.totalRefundAmount)}
                </td>
                <td className="py-2 text-gray-600">{r.reason}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
