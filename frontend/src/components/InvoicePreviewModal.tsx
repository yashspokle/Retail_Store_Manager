import React, { useEffect, useState } from 'react';
import { Printer, Download, FileText, Receipt } from 'lucide-react';
import { api, formatInr, getErrorMessage } from '../services/api';
import type { InvoiceDto } from '../types';
import { Modal } from './Modal';
import { useToast } from './Toast';

interface InvoicePreviewModalProps {
  invoiceId: string | null;
  open: boolean;
  onClose: () => void;
}

export const InvoicePreviewModal: React.FC<InvoicePreviewModalProps> = ({
  invoiceId,
  open,
  onClose,
}) => {
  const [invoice, setInvoice] = useState<InvoiceDto | null>(null);
  const [format, setFormat] = useState<'A4' | 'THERMAL_80MM'>('A4');
  const [loading, setLoading] = useState(false);
  const { showToast } = useToast();

  useEffect(() => {
    if (!open || !invoiceId) return;
    setLoading(true);
    api
      .get<InvoiceDto>(`/invoices/${invoiceId}`)
      .then((res) => setInvoice(res.data))
      .catch((err) => showToast(getErrorMessage(err, 'Failed to load invoice'), 'error'))
      .finally(() => setLoading(false));
  }, [open, invoiceId, showToast]);

  const handleDownloadPdf = async (fmt: 'A4' | 'THERMAL_80MM') => {
    if (!invoiceId) return;
    try {
      const res = await api.get(`/invoices/${invoiceId}/pdf?format=${fmt}`, {
        responseType: 'blob',
      });
      const url = URL.createObjectURL(new Blob([res.data], { type: 'application/pdf' }));
      const link = document.createElement('a');
      link.href = url;
      link.download = `${invoice?.invoiceNumber || 'invoice'}-${fmt}.pdf`;
      link.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      showToast(getErrorMessage(err, 'PDF download failed'), 'error');
    }
  };

  const s = invoice?.snapshot;

  return (
    <Modal
      open={open}
      onClose={onClose}
      title={`Invoice ${invoice?.invoiceNumber || ''}`}
      subtitle="Snapshot-preserved invoice for A4 and 80mm thermal printing"
      maxWidth="max-w-4xl"
    >
      <div className="flex flex-wrap items-center justify-between gap-3 mb-4 pb-3 border-b border-gold/30 no-print">
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => setFormat('A4')}
            className={`flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-sm font-semibold border ${
              format === 'A4'
                ? 'bg-maroon text-white border-maroon'
                : 'bg-ivory-light text-maroon border-gold/50'
            }`}
          >
            <FileText className="w-4 h-4" /> A4 Tax/Retail Invoice
          </button>
          <button
            type="button"
            onClick={() => setFormat('THERMAL_80MM')}
            className={`flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-sm font-semibold border ${
              format === 'THERMAL_80MM'
                ? 'bg-maroon text-white border-maroon'
                : 'bg-ivory-light text-maroon border-gold/50'
            }`}
          >
            <Receipt className="w-4 h-4" /> 80mm Thermal Receipt
          </button>
        </div>

        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => window.print()}
            className="flex items-center gap-1.5 px-4 py-2 rounded-lg bg-teal text-white text-sm font-semibold hover:bg-teal-dark transition"
          >
            <Printer className="w-4 h-4" /> Print ({format === 'A4' ? 'A4' : '80mm'})
          </button>
          <button
            type="button"
            onClick={() => handleDownloadPdf(format)}
            className="flex items-center gap-1.5 px-4 py-2 rounded-lg bg-gold text-[#2A181D] text-sm font-semibold hover:bg-gold-light transition"
          >
            <Download className="w-4 h-4" /> Download PDF
          </button>
        </div>
      </div>

      {loading && <div className="py-12 text-center text-gray-500">Loading invoice snapshot...</div>}

      {!loading && s && format === 'A4' && (
        <div
          id="printable-invoice"
          className="border border-gold/60 rounded-xl overflow-hidden bg-white text-sm"
        >
          <div className="bg-maroon text-white p-5 flex justify-between items-start border-b-4 border-gold">
            <div>
              <h2 className="text-2xl font-serif font-bold text-gold-light">{s.shopName}</h2>
              {s.tagline && <p className="text-xs italic text-ivory/90">{s.tagline}</p>}
              {s.shopAddress && <p className="text-xs text-ivory/80 mt-1">{s.shopAddress}</p>}
              <p className="text-xs text-gold-light mt-1">
                {s.shopPhone ? `Ph: ${s.shopPhone}` : ''}{' '}
                {s.gstEnabled && s.gstin ? `| GSTIN: ${s.gstin}` : ''}
              </p>
            </div>
            <div className="text-right">
              <div className="text-xs font-bold uppercase tracking-widest text-gold-light">
                {s.gstEnabled ? 'TAX INVOICE' : 'RETAIL INVOICE'}
              </div>
              <div className="text-lg font-bold mt-0.5">{s.invoiceNumber}</div>
              <div className="text-xs text-ivory/80">
                {new Date(s.issuedAt).toLocaleString('en-IN')}
              </div>
              <div className="text-xs text-ivory/80">Cashier: {s.cashierName}</div>
            </div>
          </div>

          <div className="grid grid-cols-2 gap-4 p-4 bg-ivory/40 border-b border-gold/30 text-xs">
            <div>
              <div className="font-bold text-maroon uppercase">Billed To</div>
              <div className="font-semibold text-sm mt-0.5">{s.customerName || 'Walk-in Customer'}</div>
              {s.customerMobile && <div>Mobile: {s.customerMobile}</div>}
              {s.customerAddress && <div className="text-gray-600">{s.customerAddress}</div>}
            </div>
            <div className="text-right">
              <div className="font-bold text-maroon uppercase">Supply & Tax Info</div>
              <div>Pricing: {s.pricingMode}</div>
              <div>Supply: {s.interState ? 'Inter-State (IGST)' : 'Intra-State (CGST + SGST)'}</div>
              <div>GST: {s.gstEnabled ? 'Enabled' : 'Non-GST / Exempt'}</div>
            </div>
          </div>

          <div className="p-4 overflow-x-auto">
            <table className="w-full text-left border-collapse text-xs">
              <thead>
                <tr className="bg-maroon text-white">
                  <th className="p-2">#</th>
                  <th className="p-2">Product & Variant</th>
                  <th className="p-2">HSN</th>
                  <th className="p-2 text-right">Qty</th>
                  <th className="p-2 text-right">Rate</th>
                  <th className="p-2 text-right">Disc.</th>
                  <th className="p-2 text-right">GST</th>
                  <th className="p-2 text-right">Amount</th>
                </tr>
              </thead>
              <tbody>
                {s.items.map((item, idx) => (
                  <tr key={idx} className="border-b border-ivory-dark">
                    <td className="p-2">{idx + 1}</td>
                    <td className="p-2">
                      <div className="font-semibold">{item.productName}</div>
                      <div className="text-gray-500">
                        SKU: {item.sku}
                        {item.colour ? ` • ${item.colour}` : ''}
                        {item.size ? ` • ${item.size}` : ''}
                      </div>
                    </td>
                    <td className="p-2">{item.hsnCode || '-'}</td>
                    <td className="p-2 text-right">{item.quantity}</td>
                    <td className="p-2 text-right">{formatInr(item.unitPrice)}</td>
                    <td className="p-2 text-right">{formatInr(item.itemDiscount)}</td>
                    <td className="p-2 text-right">{s.gstEnabled ? `${item.gstRate}%` : '0%'}</td>
                    <td className="p-2 text-right font-semibold">{formatInr(item.lineTotal)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4 p-4 border-t border-gold/30 text-xs">
            <div>
              <div className="font-bold text-maroon uppercase">Amount in Words</div>
              <div className="font-semibold text-gray-800 mt-0.5">{s.amountInWords}</div>
              <div className="font-bold text-maroon uppercase mt-3">Payment Details</div>
              {s.payments.map((p, i) => (
                <div key={i} className="mt-0.5">
                  {p.method}: <span className="font-semibold">{formatInr(p.amount)}</span> ({p.status})
                  {p.reference ? ` • Ref: ${p.reference}` : ''}
                </div>
              ))}
            </div>
            <div className="bg-ivory/50 p-3 rounded-lg border border-gold/40 space-y-1">
              <div className="flex justify-between">
                <span>Gross Total</span>
                <span>{formatInr(s.grossAmount)}</span>
              </div>
              {s.totalDiscountAmount > 0 && (
                <div className="flex justify-between text-teal-dark font-medium">
                  <span>Discounts</span>
                  <span>- {formatInr(s.totalDiscountAmount)}</span>
                </div>
              )}
              <div className="flex justify-between">
                <span>Taxable Value</span>
                <span>{formatInr(s.taxableAmount)}</span>
              </div>
              {s.gstEnabled && (
                s.igstAmount > 0 ? (
                  <div className="flex justify-between">
                    <span>IGST</span>
                    <span>{formatInr(s.igstAmount)}</span>
                  </div>
                ) : (
                  <>
                    <div className="flex justify-between">
                      <span>CGST</span>
                      <span>{formatInr(s.cgstAmount)}</span>
                    </div>
                    <div className="flex justify-between">
                      <span>SGST</span>
                      <span>{formatInr(s.sgstAmount)}</span>
                    </div>
                  </>
                )
              )}
              <div className="flex justify-between text-base font-bold text-maroon border-t border-gold pt-1.5 mt-1.5">
                <span>Net Payable</span>
                <span>{formatInr(s.netPayableAmount)}</span>
              </div>
            </div>
          </div>

          <div className="px-4 py-3 bg-ivory/30 border-t border-gold/30 text-[11px] text-gray-600 space-y-1">
            {s.returnPolicy && <div><strong>Return Policy:</strong> {s.returnPolicy}</div>}
            {s.termsAndConditions && <div><strong>Terms:</strong> {s.termsAndConditions}</div>}
            {s.receiptFooterMessage && (
              <div className="text-center font-semibold text-maroon pt-1">{s.receiptFooterMessage}</div>
            )}
          </div>
        </div>
      )}

      {!loading && s && format === 'THERMAL_80MM' && (
        <div
          id="printable-invoice"
          className="thermal-80mm mx-auto w-[310px] border border-gray-300 bg-white p-4 font-mono text-[11px] leading-snug text-black"
        >
          <div className="text-center border-b border-dashed border-black pb-2 mb-2">
            <div className="font-bold text-sm">{s.shopName}</div>
            {s.shopAddress && <div className="text-[10px]">{s.shopAddress}</div>}
            {s.shopPhone && <div className="text-[10px]">Tel: {s.shopPhone}</div>}
            {s.gstEnabled && s.gstin && <div className="font-bold text-[10px]">GSTIN: {s.gstin}</div>}
          </div>

          <div className="border-b border-dashed border-black pb-2 mb-2 space-y-0.5">
            <div className="font-bold">Bill: {s.invoiceNumber}</div>
            <div>Date: {new Date(s.issuedAt).toLocaleString('en-IN')}</div>
            <div>Cashier: {s.cashierName}</div>
            <div>
              Cust: {s.customerName || 'Walk-in'}
              {s.customerMobile ? ` (${s.customerMobile})` : ''}
            </div>
          </div>

          <table className="w-full mb-2">
            <thead>
              <tr className="border-b border-dashed border-black">
                <th className="text-left py-1">Item</th>
                <th className="text-right py-1">Qty</th>
                <th className="text-right py-1">Amt</th>
              </tr>
            </thead>
            <tbody>
              {s.items.map((item, idx) => (
                <tr key={idx} className="border-b border-dotted border-gray-300">
                  <td className="py-1 pr-1">
                    {item.productName}
                    <div className="text-[9px] text-gray-600">{item.sku} @ {item.unitPrice.toFixed(2)}</div>
                  </td>
                  <td className="text-right py-1">{item.quantity}</td>
                  <td className="text-right py-1">{item.lineTotal.toFixed(2)}</td>
                </tr>
              ))}
            </tbody>
          </table>

          <div className="border-t border-dashed border-black pt-2 space-y-0.5">
            <div className="flex justify-between">
              <span>Gross:</span>
              <span>{formatInr(s.grossAmount)}</span>
            </div>
            {s.totalDiscountAmount > 0 && (
              <div className="flex justify-between">
                <span>Discount:</span>
                <span>-{formatInr(s.totalDiscountAmount)}</span>
              </div>
            )}
            {s.gstEnabled && (
              <div className="flex justify-between">
                <span>Tax (GST):</span>
                <span>{formatInr(s.totalTaxAmount)}</span>
              </div>
            )}
            <div className="flex justify-between font-bold text-xs border-t border-black pt-1 mt-1">
              <span>NET PAYABLE:</span>
              <span>{formatInr(s.netPayableAmount)}</span>
            </div>
          </div>

          <div className="border-t border-dashed border-black mt-2 pt-2 space-y-0.5">
            {s.payments.map((p, i) => (
              <div key={i} className="flex justify-between">
                <span>{p.method} ({p.status})</span>
                <span>{formatInr(p.amount)}</span>
              </div>
            ))}
          </div>

          <div className="border-t border-dashed border-black mt-2 pt-2 text-center text-[10px]">
            {s.returnPolicy && <p className="mb-1">{s.returnPolicy}</p>}
            <p className="font-bold">{s.receiptFooterMessage || 'Thank you for shopping with us!'}</p>
          </div>
        </div>
      )}
    </Modal>
  );
};
