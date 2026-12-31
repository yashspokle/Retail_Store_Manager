import React, { useState, useEffect, useRef, useMemo } from 'react';
import {
  ScanBarcode,
  Search,
  Trash2,
  Plus,
  Minus,
  UserPlus,
  UserCheck,
  Sparkles,
  CreditCard,
  Printer,
  CheckCircle2,
  AlertCircle,
} from 'lucide-react';
import { api, formatInr, getErrorMessage } from '../../services/api';
import { useAuth } from '../../hooks/useAuth';
import { useStoreSettings } from '../../hooks/useStoreSettings';
import { useToast } from '../../components/Toast';
import { Modal } from '../../components/Modal';
import { InvoicePreviewModal } from '../../components/InvoicePreviewModal';
import type {
  BarcodeScanResult,
  BarcodeType,
  CategoryDto,
  PosVariantSearchDto,
  CustomerDto,
  CustomerDiscountEligibilityDto,
  PageResponse,
  PaymentMethod,
  ProductDto,
  SaleDto,
} from '../../types';

interface CartItem {
  lineKey: string;
  variantId?: string;
  isManual?: boolean;
  productName: string;
  sku: string;
  colour?: string;
  size?: string;
  catalogPrice?: number;
  sellingPrice: number;
  gstRate: number;
  taxExempt: boolean;
  availableStock: number;
  barcodeScanned?: string;
  quantity: number;
  itemDiscountAmount: number;
}

interface PaymentRow {
  paymentMethod: PaymentMethod;
  amount: string;
  transactionReference: string;
}

export const BillingPosPage: React.FC = () => {
  const { hasRole } = useAuth();
  const { settings } = useStoreSettings();
  const { showToast } = useToast();
  const canOverrideDiscount = hasRole('OWNER', 'MANAGER');

  const barcodeInputRef = useRef<HTMLInputElement>(null);
  const [barcodeInput, setBarcodeInput] = useState('');
  const [scanFeedback, setScanFeedback] = useState<{ ok: boolean; msg: string; unknownCode?: string } | null>(null);

  const [searchQuery, setSearchQuery] = useState('');
  const [searchResults, setSearchResults] = useState<PosVariantSearchDto[]>([]);

  // Manual unbarcoded item entry
  const [manualItemName, setManualItemName] = useState('');
  const [manualItemPrice, setManualItemPrice] = useState('');
  const [manualItemQty, setManualItemQty] = useState('1');
  const [manualItemGst, setManualItemGst] = useState('0');

  // Quick-register unknown barcode modal (Owner / Manager)
  const [quickMapModalOpen, setQuickMapModalOpen] = useState(false);
  const [categories, setCategories] = useState<CategoryDto[]>([]);
  const [qmBarcode, setQmBarcode] = useState('');
  const [qmBarcodeType, setQmBarcodeType] = useState<BarcodeType>('CODE_128');
  const [qmName, setQmName] = useState('');
  const [qmCatId, setQmCatId] = useState('');
  const [qmPrice, setQmPrice] = useState('');
  const [qmStock, setQmStock] = useState('5');

  const [cart, setCart] = useState<CartItem[]>([]);
  const [interState, setInterState] = useState(false);

  // Customer & Loyalty
  const [customerLookup, setCustomerLookup] = useState('');
  const [customerMatches, setCustomerMatches] = useState<CustomerDto[]>([]);
  const [selectedCustomer, setSelectedCustomer] = useState<CustomerDto | null>(null);
  const [loyaltyEligibility, setLoyaltyEligibility] = useState<CustomerDiscountEligibilityDto | null>(null);
  const [registerModalOpen, setRegisterModalOpen] = useState(false);
  const [newCustName, setNewCustName] = useState('');
  const [newCustMobile, setNewCustMobile] = useState('');
  const [newCustEmail, setNewCustEmail] = useState('');

  // Manual Discount Override
  const [useManualOverride, setUseManualOverride] = useState(false);
  const [manualDiscountPct, setManualDiscountPct] = useState('');
  const [manualDiscountReason, setManualDiscountReason] = useState('');

  // Split Payments
  const [payments, setPayments] = useState<PaymentRow[]>([
    { paymentMethod: 'CASH', amount: '', transactionReference: '' },
  ]);
  const [notes, setNotes] = useState('');
  const [idempotencyKey, setIdempotencyKey] = useState(() => crypto.randomUUID());
  const [submitting, setSubmitting] = useState(false);

  // Completed Invoice Preview
  const [completedInvoiceId, setCompletedInvoiceId] = useState<string | null>(null);
  const [invoiceModalOpen, setInvoiceModalOpen] = useState(false);

  // Auto-focus barcode input on page open and F2 shortcut
  useEffect(() => {
    barcodeInputRef.current?.focus();
    if (canOverrideDiscount) {
      api
        .get<CategoryDto[]>('/categories')
        .then((res) => {
          setCategories(res.data);
          if (res.data.length > 0) setQmCatId(res.data[0].id);
        })
        .catch(() => {});
    }
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'F2') {
        e.preventDefault();
        barcodeInputRef.current?.focus();
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, []);

  // Debounced manual product search
  useEffect(() => {
    const q = searchQuery.trim();
    if (!q) {
      setSearchResults([]);
      return;
    }
    const timer = setTimeout(() => {
      api
        .get<PosVariantSearchDto[]>(`/products/variants/search?q=${encodeURIComponent(q)}`)
        .then((res) => setSearchResults(res.data))
        .catch(() => setSearchResults([]));
    }, 220);
    return () => clearTimeout(timer);
  }, [searchQuery]);

  const addVariantToCart = (item: {
    variantId: string;
    productName: string;
    sku: string;
    colour?: string;
    size?: string;
    sellingPrice: number;
    gstRate: number;
    taxExempt: boolean;
    quantityOnHand: number;
    barcode?: string;
  }) => {
    if (item.quantityOnHand <= 0) {
      setScanFeedback({ ok: false, msg: `${item.productName} (${item.sku}) is out of stock.` });
      return;
    }
    setCart((prev) => {
      const existing = prev.find((c) => c.variantId === item.variantId);
      if (existing) {
        if (existing.quantity >= item.quantityOnHand) {
          setScanFeedback({
            ok: false,
            msg: `Max available stock (${item.quantityOnHand}) reached for ${item.sku}.`,
          });
          return prev;
        }
        return prev.map((c) =>
          c.variantId === item.variantId ? { ...c, quantity: c.quantity + 1 } : c
        );
      }
      return [
        ...prev,
        {
          lineKey: item.variantId,
          variantId: item.variantId,
          isManual: false,
          productName: item.productName,
          sku: item.sku,
          colour: item.colour,
          size: item.size,
          catalogPrice: Number(item.sellingPrice),
          sellingPrice: Number(item.sellingPrice),
          gstRate: Number(item.gstRate),
          taxExempt: item.taxExempt,
          availableStock: item.quantityOnHand,
          barcodeScanned: item.barcode,
          quantity: 1,
          itemDiscountAmount: 0,
        },
      ];
    });
    setScanFeedback({
      ok: true,
      msg: `Added ${item.productName} (${item.sku}) — ${formatInr(item.sellingPrice)}`,
    });
  };

  const handleAddManualItem = (e: React.FormEvent) => {
    e.preventDefault();
    const name = manualItemName.trim();
    const price = Number(manualItemPrice);
    const qty = Math.max(1, Number(manualItemQty) || 1);
    const gst = Math.max(0, Number(manualItemGst) || 0);
    if (!name || !price || price <= 0) {
      showToast('Enter item name and a valid positive price', 'error');
      return;
    }
    setCart((prev) => [
      ...prev,
      {
        lineKey: `manual-${crypto.randomUUID()}`,
        isManual: true,
        productName: name,
        sku: 'MANUAL',
        sellingPrice: price,
        gstRate: gst,
        taxExempt: gst === 0,
        availableStock: 9999,
        quantity: qty,
        itemDiscountAmount: 0,
      },
    ]);
    setManualItemName('');
    setManualItemPrice('');
    setManualItemQty('1');
    setScanFeedback({ ok: true, msg: `Added manual item "${name}" — ${formatInr(price)}` });
    barcodeInputRef.current?.focus();
  };

  const handleQuickMapBarcodeAndAdd = async (e: React.FormEvent) => {
    e.preventDefault();
    const code = qmBarcode.trim();
    const price = Number(qmPrice);
    const stock = Math.max(1, Number(qmStock) || 1);
    try {
      const autoSku = `SS-${code.slice(-8).toUpperCase()}`;
      const res = await api.post<ProductDto>('/products', {
        categoryId: qmCatId,
        name: qmName.trim(),
        active: true,
        variants: [
          {
            sku: autoSku,
            purchasePrice: 0,
            sellingPrice: price,
            gstRate: 5,
            taxExempt: false,
            initialStock: stock,
            lowStockThreshold: 3,
            initialBarcode: code,
            initialBarcodeType: qmBarcodeType,
          },
        ],
      });
      const v = res.data.variants[0];
      addVariantToCart({
        variantId: v.id,
        productName: res.data.name,
        sku: v.sku,
        colour: v.colour,
        size: v.size,
        sellingPrice: v.sellingPrice,
        gstRate: v.gstRate,
        taxExempt: v.taxExempt,
        quantityOnHand: v.quantityOnHand,
        barcode: code,
      });
      setQuickMapModalOpen(false);
      setQmName('');
      setQmPrice('');
      showToast(`Saved "${res.data.name}" (${code}) at ${formatInr(price)}`);
      barcodeInputRef.current?.focus();
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to register barcode'), 'error');
    }
  };

  const handleBarcodeScanSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const code = barcodeInput.trim();
    if (!code) return;
    setBarcodeInput('');
    try {
      const res = await api.get<BarcodeScanResult>(`/barcodes/${encodeURIComponent(code)}`);
      addVariantToCart({
        ...res.data,
        barcode: res.data.barcodeValue,
      });
    } catch (err) {
      const msg = getErrorMessage(err, `Unknown barcode: ${code}`);
      setScanFeedback({ ok: false, msg, unknownCode: code });
      showToast(msg, 'error');
    } finally {
      barcodeInputRef.current?.focus();
    }
  };

  // Debounced customer search (by name or mobile)
  useEffect(() => {
    const q = customerLookup.trim();
    if (!q || selectedCustomer) {
      setCustomerMatches([]);
      return;
    }
    const timer = setTimeout(() => {
      api
        .get<PageResponse<CustomerDto>>(`/customers?search=${encodeURIComponent(q)}&page=0&size=8`)
        .then((res) => setCustomerMatches(res.data.content))
        .catch(() => setCustomerMatches([]));
    }, 220);
    return () => clearTimeout(timer);
  }, [customerLookup, selectedCustomer]);

  const selectCustomer = async (cust: CustomerDto) => {
    setSelectedCustomer(cust);
    setCustomerLookup('');
    setCustomerMatches([]);
    try {
      const discRes = await api.get<CustomerDiscountEligibilityDto>(`/customers/${cust.id}/discount`);
      setLoyaltyEligibility(discRes.data);
      showToast(`Selected ${cust.name} (${discRes.data.completedVisits} visits)`);
    } catch {
      setLoyaltyEligibility({
        customerId: cust.id,
        customerName: cust.name,
        completedVisits: cust.completedVisits,
        eligibleDiscountPct: 0,
      });
    }
    barcodeInputRef.current?.focus();
  };

  const lookupCustomer = async () => {
    const q = customerLookup.trim();
    if (!q) return;
    try {
      const res = await api.get<PageResponse<CustomerDto>>(
        `/customers?search=${encodeURIComponent(q)}&page=0&size=8`
      );
      const matches = res.data.content;
      const exactMobile = matches.find((c) => c.mobileNumber === q.replace(/[\s-]/g, ''));
      if (exactMobile) {
        await selectCustomer(exactMobile);
        return;
      }
      if (matches.length === 1) {
        await selectCustomer(matches[0]);
        return;
      }
      if (matches.length > 1) {
        setCustomerMatches(matches);
        return;
      }
      // No match found: pre-fill registration modal appropriately
      if (/^[0-9+\-\s]{5,}$/.test(q)) {
        setNewCustMobile(q);
        setNewCustName('');
      } else {
        setNewCustName(q);
        setNewCustMobile('');
      }
      setRegisterModalOpen(true);
    } catch (err) {
      showToast(getErrorMessage(err, 'Customer lookup failed'), 'error');
    }
  };

  const handleQuickRegisterCustomer = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const res = await api.post<CustomerDto>('/customers', {
        name: newCustName,
        mobileNumber: newCustMobile,
        email: newCustEmail || null,
      });
      setSelectedCustomer(res.data);
      setLoyaltyEligibility({
        customerId: res.data.id,
        customerName: res.data.name,
        completedVisits: 0,
        eligibleDiscountPct: 0,
      });
      setRegisterModalOpen(false);
      setNewCustName('');
      setNewCustEmail('');
      showToast(`Customer ${res.data.name} registered`);
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to register customer'), 'error');
    }
  };

  // Preview estimate (authoritative calculation happens on backend during checkout)
  const preview = useMemo(() => {
    const gstEnabled = Boolean(settings?.gstEnabled);
    const inclusive = (settings?.defaultPricingMode || 'INCLUSIVE') === 'INCLUSIVE';
    const discPct = useManualOverride
      ? Math.min(100, Math.max(0, Number(manualDiscountPct) || 0))
      : Number(loyaltyEligibility?.eligibleDiscountPct || 0);

    let gross = 0;
    let itemDisc = 0;
    let billDisc = 0;
    let tax = 0;
    let net = 0;

    for (const item of cart) {
      const lineGross = item.sellingPrice * item.quantity;
      const lineAfterItem = Math.max(0, lineGross - item.itemDiscountAmount);
      const lineBillDisc = (lineAfterItem * discPct) / 100;
      const lineNet = Math.max(0, lineAfterItem - lineBillDisc);

      gross += lineGross;
      itemDisc += item.itemDiscountAmount;
      billDisc += lineBillDisc;

      if (gstEnabled && !item.taxExempt && item.gstRate > 0) {
        if (inclusive) {
          const taxable = lineNet / (1 + item.gstRate / 100);
          tax += lineNet - taxable;
          net += lineNet;
        } else {
          const t = (lineNet * item.gstRate) / 100;
          tax += t;
          net += lineNet + t;
        }
      } else {
        net += lineNet;
      }
    }

    return {
      gross,
      totalDiscount: itemDisc + billDisc,
      discPct,
      tax,
      net: Math.round(net * 100) / 100,
    };
  }, [cart, settings, useManualOverride, manualDiscountPct, loyaltyEligibility]);

  // Keep single payment row synced conveniently when user hasn't split payments
  useEffect(() => {
    if (payments.length === 1 && cart.length > 0) {
      setPayments([{ ...payments[0], amount: preview.net.toFixed(2) }]);
    } else if (cart.length === 0 && payments.length === 1) {
      setPayments([{ paymentMethod: 'CASH', amount: '', transactionReference: '' }]);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [preview.net, cart.length]);

  const totalEnteredPayment = payments.reduce((sum, p) => sum + (Number(p.amount) || 0), 0);

  const handleCompleteSale = async () => {
    if (cart.length === 0) {
      showToast('Scan or add at least one item to bill.', 'error');
      return;
    }
    if (settings && !settings.allowAnonymousBilling && !selectedCustomer) {
      showToast('Store policy requires selecting or registering a customer.', 'error');
      return;
    }
    if (useManualOverride && !manualDiscountReason.trim()) {
      showToast('Enter a reason for the manual discount override.', 'error');
      return;
    }
    if (totalEnteredPayment + 0.01 < preview.net) {
      showToast('Entered payment is less than payable amount.', 'error');
      return;
    }

    setSubmitting(true);
    try {
      const payload = {
        idempotencyKey,
        customerId: selectedCustomer?.id || null,
        interState,
        manualDiscountPct: useManualOverride ? Number(manualDiscountPct) : null,
        manualDiscountReason: useManualOverride ? manualDiscountReason.trim() : null,
        notes: notes.trim() || null,
        items: cart.map((c) => ({
          variantId: c.variantId || null,
          quantity: c.quantity,
          itemDiscountAmount: c.itemDiscountAmount,
          barcodeScanned: c.barcodeScanned || null,
          manualItemName: c.isManual ? c.productName : null,
          customUnitPrice:
            c.isManual || (c.catalogPrice !== undefined && c.sellingPrice !== c.catalogPrice)
              ? c.sellingPrice
              : null,
          manualGstRate: c.isManual ? c.gstRate : null,
        })),
        payments: payments.map((p) => ({
          paymentMethod: p.paymentMethod,
          amount: Number(p.amount),
          transactionReference: p.transactionReference.trim() || null,
          awaitProviderCallback: false,
          simulateFailure: false,
        })),
      };

      const res = await api.post<SaleDto>('/sales', payload, {
        headers: { 'Idempotency-Key': idempotencyKey },
      });

      showToast(`Invoice ${res.data.invoiceNumber} completed!`);
      if (res.data.invoiceId) {
        setCompletedInvoiceId(res.data.invoiceId);
        setInvoiceModalOpen(true);
      }

      // Reset cart for next customer
      setCart([]);
      setSelectedCustomer(null);
      setLoyaltyEligibility(null);
      setCustomerLookup('');
      setCustomerMatches([]);
      setUseManualOverride(false);
      setManualDiscountPct('');
      setManualDiscountReason('');
      setNotes('');
      setPayments([{ paymentMethod: 'CASH', amount: '', transactionReference: '' }]);
      setIdempotencyKey(crypto.randomUUID());
      setScanFeedback(null);
      barcodeInputRef.current?.focus();
    } catch (err) {
      showToast(getErrorMessage(err, 'Checkout failed'), 'error');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h1 className="text-3xl font-serif font-bold text-maroon">Counter Billing POS</h1>
          <p className="text-xs text-gray-600">
            Barcode-first checkout • Press <kbd className="px-1.5 py-0.5 bg-ivory rounded border border-gold/60 font-mono">F2</kbd> anytime to focus scanner
          </p>
        </div>
        {cart.length > 0 && (
          <button
            type="button"
            onClick={() => {
              setCart([]);
              setScanFeedback(null);
              barcodeInputRef.current?.focus();
            }}
            className="px-3 py-1.5 rounded-lg text-xs font-semibold border border-coral text-coral-dark hover:bg-coral/10"
          >
            Clear Cart
          </button>
        )}
      </div>

      {/* 3-Column POS Layout */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
        {/* LEFT SECTION: Barcode Scanner + Product Search */}
        <div className="lg:col-span-3 space-y-4">
          <div className="bg-white rounded-2xl border-2 border-gold/60 p-4 shadow-ethnic">
            <label className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-maroon mb-2">
              <ScanBarcode className="w-4 h-4 text-gold-dark" />
              <span>Scan Barcode (USB / Wireless)</span>
            </label>
            <form onSubmit={handleBarcodeScanSubmit} className="space-y-2">
              <input
                ref={barcodeInputRef}
                type="text"
                value={barcodeInput}
                onChange={(e) => setBarcodeInput(e.target.value)}
                placeholder="Scan or type barcode & Enter"
                className="w-full px-3.5 py-3 rounded-xl border-2 border-maroon/40 bg-ivory-light font-mono text-sm focus:outline-none focus:border-maroon"
              />
              <button
                type="submit"
                className="w-full py-2.5 rounded-xl bg-maroon text-white text-xs font-bold uppercase tracking-wider hover:bg-maroon-dark transition"
              >
                Lookup & Add Item
              </button>
            </form>

            {scanFeedback && (
              <div
                className={`mt-3 p-2.5 rounded-xl text-xs font-medium space-y-2 ${
                  scanFeedback.ok
                    ? 'bg-teal/10 text-teal-dark border border-teal/30'
                    : 'bg-coral/15 text-maroon border border-coral'
                }`}
              >
                <div className="flex items-start gap-2">
                  {scanFeedback.ok ? (
                    <CheckCircle2 className="w-4 h-4 shrink-0 mt-0.5" />
                  ) : (
                    <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" />
                  )}
                  <span>{scanFeedback.msg}</span>
                </div>
                {!scanFeedback.ok && scanFeedback.unknownCode && canOverrideDiscount && (
                  <button
                    type="button"
                    onClick={() => {
                      const code = scanFeedback.unknownCode!;
                      setQmBarcode(code);
                      setQmBarcodeType(
                        /^\d{13}$/.test(code)
                          ? 'EAN_13'
                          : /^\d{8}$/.test(code)
                          ? 'EAN_8'
                          : /^\d{12}$/.test(code)
                          ? 'UPC_A'
                          : 'CODE_128'
                      );
                      setQuickMapModalOpen(true);
                    }}
                    className="w-full py-1.5 rounded-lg bg-maroon text-white text-[11px] font-bold hover:bg-maroon-dark"
                  >
                    + Register &quot;{scanFeedback.unknownCode}&quot; &amp; Set My Price
                  </button>
                )}
              </div>
            )}
          </div>

          <form
            onSubmit={handleAddManualItem}
            className="bg-white rounded-2xl border border-gold/40 p-4 shadow-ethnic space-y-2.5"
          >
            <div className="text-xs font-bold uppercase tracking-wider text-maroon">
              Unbarcoded / Custom Item
            </div>
            <input
              type="text"
              value={manualItemName}
              onChange={(e) => setManualItemName(e.target.value)}
              placeholder="Item name (e.g. Blouse Piece)"
              className="w-full px-3 py-2 rounded-xl border border-gold/50 text-xs"
            />
            <div className="grid grid-cols-3 gap-1.5">
              <input
                type="number"
                min="0.01"
                step="0.01"
                value={manualItemPrice}
                onChange={(e) => setManualItemPrice(e.target.value)}
                placeholder="My Price ₹"
                className="col-span-2 px-2.5 py-2 rounded-xl border border-gold/50 text-xs font-semibold"
              />
              <input
                type="number"
                min="1"
                value={manualItemQty}
                onChange={(e) => setManualItemQty(e.target.value)}
                placeholder="Qty"
                className="px-2.5 py-2 rounded-xl border border-gold/50 text-xs text-center"
              />
            </div>
            {settings?.gstEnabled && (
              <input
                type="number"
                min="0"
                max="28"
                step="0.5"
                value={manualItemGst}
                onChange={(e) => setManualItemGst(e.target.value)}
                placeholder="GST % (0 if exempt)"
                className="w-full px-2.5 py-1.5 rounded-xl border border-gold/50 text-xs"
              />
            )}
            <button
              type="submit"
              className="w-full py-2 rounded-xl bg-teal text-white text-xs font-bold hover:bg-teal-dark transition"
            >
              + Add Custom Item to Bill
            </button>
          </form>

          <div className="bg-white rounded-2xl border border-gold/40 p-4 shadow-ethnic">
            <label className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-maroon mb-2">
              <Search className="w-4 h-4 text-teal" />
              <span>Manual Product Search</span>
            </label>
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Name, SKU, colour, design..."
              className="w-full px-3 py-2 rounded-xl border border-gold/50 text-sm focus:outline-none focus:ring-2 focus:ring-teal"
            />
            <div className="mt-3 space-y-2 max-h-72 overflow-y-auto">
              {searchResults.map((v) => (
                <button
                  key={v.variantId}
                  type="button"
                  onClick={() => {
                    addVariantToCart({ ...v, barcode: v.primaryBarcode });
                    barcodeInputRef.current?.focus();
                  }}
                  className="w-full text-left p-2.5 rounded-xl border border-ivory-dark hover:border-gold hover:bg-ivory-light transition"
                >
                  <div className="flex justify-between items-start gap-2">
                    <span className="font-semibold text-xs text-maroon">{v.productName}</span>
                    <span className="font-bold text-xs text-teal-dark shrink-0">
                      {formatInr(v.sellingPrice)}
                    </span>
                  </div>
                  <div className="text-[11px] text-gray-500 mt-0.5">
                    {v.sku} {v.colour ? `• ${v.colour}` : ''} {v.size ? `• ${v.size}` : ''} • Stock: {v.quantityOnHand}
                  </div>
                </button>
              ))}
              {searchQuery && searchResults.length === 0 && (
                <p className="text-xs text-gray-400 text-center py-3">No matching active variants</p>
              )}
            </div>
          </div>
        </div>

        {/* CENTRE SECTION: Cart */}
        <div className="lg:col-span-5 bg-white rounded-2xl border border-gold/50 p-4 shadow-ethnic min-h-[420px]">
          <div className="flex items-center justify-between pb-3 mb-3 border-b border-gold/30">
            <h2 className="text-xl font-serif font-bold text-maroon">
              Current Bill Items ({cart.reduce((s, i) => s + i.quantity, 0)})
            </h2>
            <span className="text-xs text-gray-500">Prices locked by server</span>
          </div>

          {cart.length === 0 ? (
            <div className="py-20 text-center text-gray-400">
              <ScanBarcode className="w-12 h-12 mx-auto mb-2 text-gold" />
              <p className="text-sm font-medium text-maroon/70">
                Ready for fast scanning
              </p>
              <p className="text-xs mt-1">Scan a garment tag or search on the left</p>
            </div>
          ) : (
            <div className="space-y-3">
              {cart.map((item) => {
                const lineTotal = Math.max(0, item.sellingPrice * item.quantity - item.itemDiscountAmount);
                return (
                  <div
                    key={item.lineKey}
                    className="p-3 rounded-xl border border-ivory-dark bg-ivory-light/40 flex flex-col gap-2"
                  >
                    <div className="flex items-start justify-between gap-2">
                      <div>
                        <div className="font-semibold text-sm text-maroon flex items-center gap-1.5">
                          <span>{item.productName}</span>
                          {item.isManual && (
                            <span className="px-1.5 py-0.5 rounded bg-gold/30 text-[10px] font-bold text-maroon">
                              CUSTOM
                            </span>
                          )}
                        </div>
                        <div className="text-xs text-gray-500">
                          {item.isManual ? 'Unbarcoded manual item' : `SKU: ${item.sku}`}
                          {item.colour ? ` • ${item.colour}` : ''}
                          {item.size ? ` • ${item.size}` : ''}
                          {!item.isManual ? ` • Avail: ${item.availableStock}` : ''}
                        </div>
                      </div>
                      <button
                        type="button"
                        onClick={() => setCart((prev) => prev.filter((x) => x.lineKey !== item.lineKey))}
                        className="p-1.5 text-coral-dark hover:bg-coral/15 rounded-lg"
                      >
                        <Trash2 className="w-4 h-4" />
                      </button>
                    </div>

                    <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
                      <div className="flex items-center gap-1.5">
                        <button
                          type="button"
                          onClick={() =>
                            setCart((prev) =>
                              prev.map((x) =>
                                x.lineKey === item.lineKey && x.quantity > 1
                                  ? { ...x, quantity: x.quantity - 1 }
                                  : x
                              )
                            )
                          }
                          className="w-7 h-7 rounded-lg border border-gold/60 bg-white flex items-center justify-center hover:bg-ivory"
                        >
                          <Minus className="w-3.5 h-3.5" />
                        </button>
                        <span className="w-8 text-center font-bold text-sm">{item.quantity}</span>
                        <button
                          type="button"
                          onClick={() =>
                            setCart((prev) =>
                              prev.map((x) =>
                                x.lineKey === item.lineKey && x.quantity < x.availableStock
                                  ? { ...x, quantity: x.quantity + 1 }
                                  : x
                              )
                            )
                          }
                          className="w-7 h-7 rounded-lg border border-gold/60 bg-white flex items-center justify-center hover:bg-ivory"
                        >
                          <Plus className="w-3.5 h-3.5" />
                        </button>
                        {(canOverrideDiscount || item.isManual) ? (
                          <div className="flex items-center gap-1 text-xs ml-1">
                            <span className="text-gray-500">× ₹</span>
                            <input
                              type="number"
                              min="0.01"
                              step="0.01"
                              value={item.sellingPrice}
                              onChange={(e) => {
                                const val = Math.max(0.01, Number(e.target.value) || 0);
                                setCart((prev) =>
                                  prev.map((x) =>
                                    x.lineKey === item.lineKey ? { ...x, sellingPrice: val } : x
                                  )
                                );
                              }}
                              className="w-20 px-1.5 py-1 rounded-lg border border-gold/60 bg-white text-right text-xs font-semibold"
                              title="Edit unit price for this bill"
                            />
                          </div>
                        ) : (
                          <span className="text-xs text-gray-500 ml-1">× {formatInr(item.sellingPrice)}</span>
                        )}
                      </div>

                      {canOverrideDiscount && (
                        <div className="flex items-center gap-1 text-xs">
                          <span className="text-gray-500">Item Disc ₹:</span>
                          <input
                            type="number"
                            min={0}
                            max={item.sellingPrice * item.quantity}
                            value={item.itemDiscountAmount || ''}
                            onChange={(e) => {
                              const val = Math.max(0, Number(e.target.value) || 0);
                              setCart((prev) =>
                                prev.map((x) =>
                                  x.lineKey === item.lineKey ? { ...x, itemDiscountAmount: val } : x
                                )
                              );
                            }}
                            className="w-20 px-2 py-1 rounded-lg border border-gold/50 bg-white text-right text-xs"
                          />
                        </div>
                      )}

                      <div className="font-bold text-sm text-maroon ml-auto">
                        {formatInr(lineTotal)}
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>

        {/* RIGHT SECTION: Customer, Loyalty, Totals & Split Payment */}
        <div className="lg:col-span-4 space-y-4">
          {/* Customer Lookup */}
          <div className="bg-white rounded-2xl border border-gold/50 p-4 shadow-ethnic">
            <div className="flex items-center justify-between mb-2">
              <span className="text-xs font-bold uppercase tracking-wider text-maroon">
                Customer & Loyalty
              </span>
              <button
                type="button"
                onClick={() => setRegisterModalOpen(true)}
                className="text-xs font-semibold text-teal hover:underline flex items-center gap-1"
              >
                <UserPlus className="w-3.5 h-3.5" /> New Customer
              </button>
            </div>

            {!selectedCustomer ? (
              <div className="space-y-2">
                <div className="flex gap-2">
                  <input
                    type="text"
                    value={customerLookup}
                    onChange={(e) => setCustomerLookup(e.target.value)}
                    onKeyDown={(e) => e.key === 'Enter' && lookupCustomer()}
                    placeholder="Search by customer name or mobile..."
                    className="flex-1 px-3 py-2 rounded-xl border border-gold/50 text-sm focus:outline-none focus:ring-2 focus:ring-maroon"
                  />
                  <button
                    type="button"
                    onClick={lookupCustomer}
                    className="px-3.5 py-2 rounded-xl bg-teal text-white text-xs font-bold hover:bg-teal-dark"
                  >
                    Find
                  </button>
                </div>
                {customerMatches.length > 0 && (
                  <div className="max-h-44 overflow-y-auto rounded-xl border border-gold/50 divide-y divide-ivory-dark bg-ivory-light/50">
                    {customerMatches.map((c) => (
                      <button
                        key={c.id}
                        type="button"
                        onClick={() => selectCustomer(c)}
                        className="w-full text-left px-3 py-2 hover:bg-ivory flex items-center justify-between gap-2 text-xs transition"
                      >
                        <div>
                          <div className="font-semibold text-maroon">{c.name}</div>
                          <div className="text-gray-500 font-mono">{c.mobileNumber}</div>
                        </div>
                        <span className="px-2 py-0.5 rounded-full bg-gold/25 text-maroon font-semibold shrink-0">
                          {c.completedVisits} visits
                        </span>
                      </button>
                    ))}
                  </div>
                )}
              </div>
            ) : (
              <div className="p-3 rounded-xl bg-ivory border border-gold/60 space-y-1">
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-1.5 font-bold text-sm text-maroon">
                    <UserCheck className="w-4 h-4 text-teal" />
                    <span>{selectedCustomer.name}</span>
                  </div>
                  <button
                    type="button"
                    onClick={() => {
                      setSelectedCustomer(null);
                      setLoyaltyEligibility(null);
                    }}
                    className="text-xs text-coral-dark hover:underline"
                  >
                    Change
                  </button>
                </div>
                <div className="text-xs text-gray-600">
                  Mobile: {selectedCustomer.mobileNumber} • Completed Visits:{' '}
                  <strong>{loyaltyEligibility?.completedVisits ?? selectedCustomer.completedVisits}</strong>
                </div>
                <div className="flex items-center gap-1.5 text-xs font-semibold text-teal-dark pt-0.5">
                  <Sparkles className="w-3.5 h-3.5 text-gold-dark" />
                  <span>
                    Eligible Loyalty Discount: {loyaltyEligibility?.eligibleDiscountPct ?? 0}%
                    {loyaltyEligibility?.matchedRuleName ? ` (${loyaltyEligibility.matchedRuleName})` : ''}
                  </span>
                </div>
              </div>
            )}

            {/* Manual Override (Owner / Manager only) */}
            {canOverrideDiscount && (
              <div className="mt-3 pt-3 border-t border-ivory-dark">
                <label className="flex items-center gap-2 text-xs font-semibold text-maroon cursor-pointer">
                  <input
                    type="checkbox"
                    checked={useManualOverride}
                    onChange={(e) => setUseManualOverride(e.target.checked)}
                    className="rounded text-maroon"
                  />
                  <span>Apply Manual Discount Override (Audited)</span>
                </label>
                {useManualOverride && (
                  <div className="mt-2 grid grid-cols-3 gap-2">
                    <input
                      type="number"
                      min={0}
                      max={100}
                      step="0.5"
                      value={manualDiscountPct}
                      onChange={(e) => setManualDiscountPct(e.target.value)}
                      placeholder="Disc %"
                      className="px-2.5 py-1.5 rounded-lg border border-gold/60 text-xs"
                    />
                    <input
                      type="text"
                      value={manualDiscountReason}
                      onChange={(e) => setManualDiscountReason(e.target.value)}
                      placeholder="Mandatory override reason"
                      className="col-span-2 px-2.5 py-1.5 rounded-lg border border-gold/60 text-xs"
                    />
                  </div>
                )}
              </div>
            )}
          </div>

          {/* Summary & Split Payment */}
          <div className="bg-white rounded-2xl border-2 border-maroon/30 p-4 shadow-ethnic space-y-3">
            <div className="space-y-1.5 text-sm">
              <div className="flex justify-between text-gray-600">
                <span>Subtotal (Gross)</span>
                <span>{formatInr(preview.gross)}</span>
              </div>
              <div className="flex justify-between text-teal-dark font-medium">
                <span>Discount ({preview.discPct}%)</span>
                <span>- {formatInr(preview.totalDiscount)}</span>
              </div>
              {settings?.gstEnabled && (
                <>
                  <div className="flex justify-between text-gray-600 text-xs">
                    <span>Estimated GST ({settings.defaultPricingMode})</span>
                    <span>{formatInr(preview.tax)}</span>
                  </div>
                  <label className="flex items-center gap-2 text-xs text-gray-600">
                    <input
                      type="checkbox"
                      checked={interState}
                      onChange={(e) => setInterState(e.target.checked)}
                    />
                    <span>Inter-State Supply (Apply IGST)</span>
                  </label>
                </>
              )}
              <div className="flex justify-between text-xl font-bold text-maroon border-t-2 border-gold pt-2">
                <span>Payable</span>
                <span>{formatInr(preview.net)}</span>
              </div>
            </div>

            {/* Split Payments */}
            <div className="pt-2 border-t border-ivory-dark space-y-2">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold uppercase tracking-wider text-maroon flex items-center gap-1">
                  <CreditCard className="w-3.5 h-3.5" /> Payment Method(s)
                </span>
                <button
                  type="button"
                  onClick={() => {
                    const remaining = Math.max(0, preview.net - totalEnteredPayment);
                    setPayments((prev) => [
                      ...prev,
                      {
                        paymentMethod: 'UPI',
                        amount: remaining > 0 ? remaining.toFixed(2) : '',
                        transactionReference: '',
                      },
                    ]);
                  }}
                  className="text-xs font-semibold text-teal hover:underline"
                >
                  + Split Payment
                </button>
              </div>

              {payments.map((row, idx) => (
                <div key={idx} className="grid grid-cols-12 gap-1.5 items-center">
                  <select
                    value={row.paymentMethod}
                    onChange={(e) =>
                      setPayments((prev) =>
                        prev.map((x, i) =>
                          i === idx ? { ...x, paymentMethod: e.target.value as PaymentMethod } : x
                        )
                      )
                    }
                    className="col-span-4 px-2 py-2 rounded-lg border border-gold/50 text-xs bg-ivory-light"
                  >
                    <option value="CASH">CASH</option>
                    <option value="UPI">UPI</option>
                    <option value="CARD">CARD</option>
                    <option value="BANK_TRANSFER">BANK</option>
                    {settings?.creditPaymentEnabled && <option value="CREDIT">CREDIT</option>}
                  </select>
                  <input
                    type="number"
                    min="0.01"
                    step="0.01"
                    value={row.amount}
                    onChange={(e) =>
                      setPayments((prev) =>
                        prev.map((x, i) => (i === idx ? { ...x, amount: e.target.value } : x))
                      )
                    }
                    placeholder="Amount"
                    className="col-span-4 px-2 py-2 rounded-lg border border-gold/50 text-xs"
                  />
                  <input
                    type="text"
                    value={row.transactionReference}
                    onChange={(e) =>
                      setPayments((prev) =>
                        prev.map((x, i) =>
                          i === idx ? { ...x, transactionReference: e.target.value } : x
                        )
                      )
                    }
                    placeholder="Ref #"
                    className="col-span-3 px-2 py-2 rounded-lg border border-gold/50 text-xs"
                  />
                  {payments.length > 1 && (
                    <button
                      type="button"
                      onClick={() => setPayments((prev) => prev.filter((_, i) => i !== idx))}
                      className="col-span-1 text-coral-dark text-xs font-bold"
                    >
                      ×
                    </button>
                  )}
                </div>
              ))}
            </div>

            <input
              type="text"
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              placeholder="Optional alteration / bill note"
              className="w-full px-3 py-2 rounded-xl border border-gold/40 text-xs"
            />

            <button
              type="button"
              disabled={submitting || cart.length === 0}
              onClick={handleCompleteSale}
              className="w-full py-3.5 rounded-xl bg-maroon text-white font-bold text-sm hover:bg-maroon-dark border-2 border-gold shadow-ethnic transition flex items-center justify-center gap-2 disabled:opacity-50"
            >
              <Printer className="w-4 h-4 text-gold-light" />
              <span>{submitting ? 'Processing Bill...' : 'Complete Payment & Print Bill'}</span>
            </button>
          </div>
        </div>
      </div>

      <Modal
        open={quickMapModalOpen}
        onClose={() => setQuickMapModalOpen(false)}
        title="Register Barcode & Set My Price"
        subtitle="Creates the item with your store selling price and adds it to this bill"
        maxWidth="max-w-md"
      >
        <form onSubmit={handleQuickMapBarcodeAndAdd} className="space-y-3 text-sm">
          <div className="grid grid-cols-2 gap-2">
            <div>
              <label className="block text-xs font-bold text-maroon mb-1">Barcode *</label>
              <input
                type="text"
                required
                value={qmBarcode}
                onChange={(e) => setQmBarcode(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-gold/60 font-mono text-xs"
              />
            </div>
            <div>
              <label className="block text-xs font-bold text-maroon mb-1">Symbology</label>
              <select
                value={qmBarcodeType}
                onChange={(e) => setQmBarcodeType(e.target.value as BarcodeType)}
                className="w-full px-3 py-2 rounded-xl border border-gold/60 bg-white text-xs"
              >
                <option value="CODE_128">Code 128</option>
                <option value="EAN_13">EAN-13</option>
                <option value="EAN_8">EAN-8</option>
                <option value="UPC_A">UPC-A</option>
              </select>
            </div>
          </div>
          <div>
            <label className="block text-xs font-bold text-maroon mb-1">Product Name *</label>
            <input
              type="text"
              required
              value={qmName}
              onChange={(e) => setQmName(e.target.value)}
              placeholder="e.g. Kanjeevaram Silk Saree"
              className="w-full px-3 py-2 rounded-xl border border-gold/60"
            />
          </div>
          <div className="grid grid-cols-2 gap-2">
            <div>
              <label className="block text-xs font-bold text-maroon mb-1">Category</label>
              <select
                value={qmCatId}
                onChange={(e) => setQmCatId(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-gold/60 bg-white text-xs"
              >
                {categories.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-xs font-bold text-maroon mb-1">My Price (₹) *</label>
              <input
                type="number"
                required
                min="0.01"
                step="0.01"
                value={qmPrice}
                onChange={(e) => setQmPrice(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-gold/60 font-semibold"
              />
            </div>
          </div>
          <div>
            <label className="block text-xs font-bold text-maroon mb-1">Opening Stock</label>
            <input
              type="number"
              required
              min="1"
              value={qmStock}
              onChange={(e) => setQmStock(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-gold/60"
            />
          </div>
          <button
            type="submit"
            className="w-full py-2.5 rounded-xl bg-maroon text-white font-semibold hover:bg-maroon-dark"
          >
            Save &amp; Add to Bill
          </button>
        </form>
      </Modal>

      {/* Quick Customer Registration Modal */}
      <Modal
        open={registerModalOpen}
        onClose={() => setRegisterModalOpen(false)}
        title="Register New Customer"
        maxWidth="max-w-md"
      >
        <form onSubmit={handleQuickRegisterCustomer} className="space-y-4">
          <div>
            <label className="block text-xs font-bold text-maroon mb-1">Full Name *</label>
            <input
              type="text"
              required
              value={newCustName}
              onChange={(e) => setNewCustName(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-gold/60 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-bold text-maroon mb-1">Mobile Number *</label>
            <input
              type="text"
              required
              value={newCustMobile}
              onChange={(e) => setNewCustMobile(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-gold/60 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-bold text-maroon mb-1">Email (optional)</label>
            <input
              type="email"
              value={newCustEmail}
              onChange={(e) => setNewCustEmail(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-gold/60 text-sm"
            />
          </div>
          <button
            type="submit"
            className="w-full py-2.5 rounded-xl bg-maroon text-white font-semibold text-sm hover:bg-maroon-dark"
          >
            Save & Select Customer
          </button>
        </form>
      </Modal>

      <InvoicePreviewModal
        invoiceId={completedInvoiceId}
        open={invoiceModalOpen}
        onClose={() => {
          setInvoiceModalOpen(false);
          barcodeInputRef.current?.focus();
        }}
      />
    </div>
  );
};
