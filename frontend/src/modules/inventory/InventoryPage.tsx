import React, { useEffect, useState, useCallback } from 'react';
import { Boxes, AlertTriangle, History, ArrowUpDown } from 'lucide-react';
import { api, formatInr, getErrorMessage } from '../../services/api';
import { useAuth } from '../../hooks/useAuth';
import { useToast } from '../../components/Toast';
import { Modal } from '../../components/Modal';
import type {
  InventoryItemDto,
  InventoryMovementDto,
  MovementType,
  PageResponse,
} from '../../types';

export const InventoryPage: React.FC = () => {
  const { hasRole } = useAuth();
  const canAdjust = hasRole('OWNER', 'MANAGER');
  const { showToast } = useToast();

  const [tab, setTab] = useState<'STOCK' | 'MOVEMENTS'>('STOCK');
  const [items, setItems] = useState<InventoryItemDto[]>([]);
  const [movements, setMovements] = useState<InventoryMovementDto[]>([]);
  const [lowStockOnly, setLowStockOnly] = useState(false);
  const [search, setSearch] = useState('');

  // Adjustment Modal
  const [adjustItem, setAdjustItem] = useState<InventoryItemDto | null>(null);
  const [movementType, setMovementType] = useState<MovementType>('PURCHASE');
  const [quantityDelta, setQuantityDelta] = useState('10');
  const [reason, setReason] = useState('');
  const [batchNumber, setBatchNumber] = useState('');
  const [supplierName, setSupplierName] = useState('');

  const loadInventory = useCallback(async () => {
    try {
      const res = await api.get<PageResponse<InventoryItemDto>>(
        `/inventory?lowStockOnly=${lowStockOnly}&page=0&size=100${
          search ? `&search=${encodeURIComponent(search)}` : ''
        }`
      );
      setItems(res.data.content);
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to load inventory'), 'error');
    }
  }, [lowStockOnly, search, showToast]);

  const loadMovements = useCallback(async () => {
    if (!canAdjust) return;
    try {
      const res = await api.get<PageResponse<InventoryMovementDto>>('/inventory/movements?page=0&size=50');
      setMovements(res.data.content);
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to load movements'), 'error');
    }
  }, [canAdjust, showToast]);

  useEffect(() => {
    if (tab === 'STOCK') loadInventory();
    else loadMovements();
  }, [tab, loadInventory, loadMovements]);

  const handleAdjustSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!adjustItem) return;
    try {
      await api.post('/inventory/adjustments', {
        variantId: adjustItem.variantId,
        movementType,
        quantityDelta: Number(quantityDelta),
        reason,
        batchNumber: batchNumber || null,
        supplierName: supplierName || null,
      });
      showToast(`Stock updated for ${adjustItem.sku}`);
      setAdjustItem(null);
      setReason('');
      setBatchNumber('');
      setSupplierName('');
      loadInventory();
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to update stock'), 'error');
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-3xl font-serif font-bold text-maroon">Inventory & Stock Movements</h1>
          <p className="text-sm text-gray-600">
            Variant-wise stock balances separated from immutable movement ledger
          </p>
        </div>

        <div className="flex gap-2">
          <button
            type="button"
            onClick={() => setTab('STOCK')}
            className={`px-4 py-2 rounded-xl text-sm font-semibold flex items-center gap-1.5 border ${
              tab === 'STOCK'
                ? 'bg-maroon text-white border-maroon'
                : 'bg-white text-maroon border-gold/50'
            }`}
          >
            <Boxes className="w-4 h-4" /> Stock Balances
          </button>
          {canAdjust && (
            <button
              type="button"
              onClick={() => setTab('MOVEMENTS')}
              className={`px-4 py-2 rounded-xl text-sm font-semibold flex items-center gap-1.5 border ${
                tab === 'MOVEMENTS'
                  ? 'bg-maroon text-white border-maroon'
                  : 'bg-white text-maroon border-gold/50'
              }`}
            >
              <History className="w-4 h-4" /> Movement History
            </button>
          )}
        </div>
      </div>

      {tab === 'STOCK' && (
        <>
          <div className="bg-white rounded-2xl border border-gold/40 p-4 flex flex-wrap items-center gap-3 shadow-ethnic">
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search SKU, product name, colour..."
              className="flex-1 min-w-[220px] px-3 py-2 rounded-xl border border-gold/50 text-sm"
            />
            <label className="flex items-center gap-2 text-xs font-bold text-maroon cursor-pointer">
              <input
                type="checkbox"
                checked={lowStockOnly}
                onChange={(e) => setLowStockOnly(e.target.checked)}
              />
              <AlertTriangle className="w-4 h-4 text-coral-dark" />
              <span>Low-Stock Alerts Only</span>
            </label>
          </div>

          <div className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic overflow-x-auto">
            <table className="w-full text-xs text-left">
              <thead>
                <tr className="border-b border-gold/40 text-maroon uppercase">
                  <th className="py-2">Product</th>
                  <th className="py-2">SKU</th>
                  <th className="py-2">Variant</th>
                  <th className="py-2 text-right">Selling Price</th>
                  <th className="py-2 text-right">On Hand</th>
                  <th className="py-2 text-right">Damaged</th>
                  <th className="py-2 text-right">Threshold</th>
                  {canAdjust && <th className="py-2 text-right">Action</th>}
                </tr>
              </thead>
              <tbody>
                {items.map((item) => (
                  <tr key={item.id} className="border-b border-ivory-dark/70">
                    <td className="py-2.5 font-semibold text-maroon">{item.productName}</td>
                    <td className="py-2.5 font-mono">{item.sku}</td>
                    <td className="py-2.5">
                      {item.colour || '-'} / {item.size || '-'}
                    </td>
                    <td className="py-2.5 text-right">{formatInr(item.sellingPrice)}</td>
                    <td
                      className={`py-2.5 text-right font-bold ${
                        item.lowStock ? 'text-coral-dark' : 'text-teal-dark'
                      }`}
                    >
                      {item.quantityOnHand}
                    </td>
                    <td className="py-2.5 text-right text-gray-500">{item.damagedQuantity}</td>
                    <td className="py-2.5 text-right text-gray-500">{item.lowStockThreshold}</td>
                    {canAdjust && (
                      <td className="py-2.5 text-right">
                        <button
                          type="button"
                          onClick={() => {
                            setAdjustItem(item);
                            setMovementType('PURCHASE');
                            setQuantityDelta('10');
                          }}
                          className="px-3 py-1 rounded-lg bg-ivory text-maroon font-semibold border border-gold/60 hover:bg-gold/25 inline-flex items-center gap-1"
                        >
                          <ArrowUpDown className="w-3 h-3" /> Update Stock
                        </button>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </>
      )}

      {tab === 'MOVEMENTS' && (
        <div className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-gold/40 text-maroon uppercase">
                <th className="py-2">Time</th>
                <th className="py-2">Type</th>
                <th className="py-2">Product / SKU</th>
                <th className="py-2 text-right">Change</th>
                <th className="py-2 text-right">Balance After</th>
                <th className="py-2">Reason</th>
              </tr>
            </thead>
            <tbody>
              {movements.map((m) => (
                <tr key={m.id} className="border-b border-ivory-dark/70">
                  <td className="py-2 text-gray-500">
                    {new Date(m.createdAt).toLocaleString('en-IN')}
                  </td>
                  <td className="py-2">
                    <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-ivory text-maroon">
                      {m.movementType}
                    </span>
                  </td>
                  <td className="py-2">
                    <span className="font-semibold">{m.productName}</span> ({m.sku})
                  </td>
                  <td
                    className={`py-2 text-right font-bold ${
                      m.quantityDelta >= 0 ? 'text-teal-dark' : 'text-coral-dark'
                    }`}
                  >
                    {m.quantityDelta >= 0 ? `+${m.quantityDelta}` : m.quantityDelta}
                  </td>
                  <td className="py-2 text-right font-semibold">{m.balanceAfter}</td>
                  <td className="py-2 text-gray-600">{m.reason}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <Modal
        open={Boolean(adjustItem)}
        onClose={() => setAdjustItem(null)}
        title={`Adjust Stock — ${adjustItem?.sku || ''}`}
        subtitle={adjustItem?.productName}
        maxWidth="max-w-md"
      >
        <form onSubmit={handleAdjustSubmit} className="space-y-3 text-sm">
          <div>
            <label className="block text-xs font-bold text-maroon mb-1">Movement Type</label>
            <select
              value={movementType}
              onChange={(e) => setMovementType(e.target.value as MovementType)}
              className="w-full px-3 py-2 rounded-xl border border-gold/50 bg-white"
            >
              <option value="PURCHASE">PURCHASE (Stock-In)</option>
              <option value="ADJUSTMENT">ADJUSTMENT (+/-)</option>
              <option value="DAMAGE">DAMAGE (Write-off)</option>
              <option value="TRANSFER">TRANSFER</option>
            </select>
          </div>
          <div>
            <label className="block text-xs font-bold text-maroon mb-1">Quantity Delta</label>
            <input
              type="number"
              required
              value={quantityDelta}
              onChange={(e) => setQuantityDelta(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-gold/50"
            />
          </div>
          {movementType === 'PURCHASE' && (
            <div className="grid grid-cols-2 gap-2">
              <input
                type="text"
                value={batchNumber}
                onChange={(e) => setBatchNumber(e.target.value)}
                placeholder="Batch # (optional)"
                className="px-3 py-2 rounded-xl border border-gold/50"
              />
              <input
                type="text"
                value={supplierName}
                onChange={(e) => setSupplierName(e.target.value)}
                placeholder="Supplier / Weaver"
                className="px-3 py-2 rounded-xl border border-gold/50"
              />
            </div>
          )}
          <div>
            <label className="block text-xs font-bold text-maroon mb-1">Reason *</label>
            <input
              type="text"
              required
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder="e.g. Festive stock arrival or Physical audit"
              className="w-full px-3 py-2 rounded-xl border border-gold/50"
            />
          </div>
          <button
            type="submit"
            className="w-full py-2.5 rounded-xl bg-maroon text-white font-semibold hover:bg-maroon-dark"
          >
            Confirm Stock Movement
          </button>
        </form>
      </Modal>
    </div>
  );
};
