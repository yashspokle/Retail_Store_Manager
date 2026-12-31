import React, { useEffect, useState, useCallback } from 'react';
import { Plus, Search, Edit2, Tag, Layers } from 'lucide-react';
import { api, formatInr, getErrorMessage } from '../../services/api';
import { useAuth } from '../../hooks/useAuth';
import { useToast } from '../../components/Toast';
import { Modal } from '../../components/Modal';
import type {
  CategoryDto,
  ProductDto,
  PageResponse,
  BarcodeType,
} from '../../types';

export const ProductsPage: React.FC = () => {
  const { hasRole } = useAuth();
  const canEdit = hasRole('OWNER', 'MANAGER');
  const { showToast } = useToast();

  const [categories, setCategories] = useState<CategoryDto[]>([]);
  const [products, setProducts] = useState<ProductDto[]>([]);
  const [selectedCat, setSelectedCat] = useState<string>('');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);

  // Create Product Modal
  const [productModalOpen, setProductModalOpen] = useState(false);
  const [pName, setPName] = useState('');
  const [pCatId, setPCatId] = useState('');
  const [pBrand, setPBrand] = useState('');
  const [pFabric, setPFabric] = useState('');
  const [pHsn, setPHsn] = useState('');
  const [pDesc, setPDesc] = useState('');
  const [vSku, setVSku] = useState('');
  const [vColour, setVColour] = useState('');
  const [vSize, setVSize] = useState('');
  const [vDesign, setVDesign] = useState('');
  const [vPurchase, setVPurchase] = useState('0');
  const [vSelling, setVSelling] = useState('');
  const [vGst, setVGst] = useState('5');
  const [vStock, setVStock] = useState('1');
  const [vBarcode, setVBarcode] = useState('');
  const [vBarcodeType, setVBarcodeType] = useState<BarcodeType>('EAN_13');

  // Add Variant Modal
  const [variantModalProduct, setVariantModalProduct] = useState<ProductDto | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [catRes, prodRes] = await Promise.all([
        api.get<CategoryDto[]>('/categories'),
        api.get<PageResponse<ProductDto>>(
          `/products?page=0&size=50${selectedCat ? `&categoryId=${selectedCat}` : ''}${
            search ? `&search=${encodeURIComponent(search)}` : ''
          }`
        ),
      ]);
      setCategories(catRes.data);
      if (!pCatId && catRes.data.length > 0) setPCatId(catRes.data[0].id);
      setProducts(prodRes.data.content);
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to load products'), 'error');
    } finally {
      setLoading(false);
    }
  }, [selectedCat, search, showToast, pCatId]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleCreateProduct = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await api.post('/products', {
        categoryId: pCatId,
        name: pName,
        brand: pBrand || null,
        fabric: pFabric || null,
        hsnCode: pHsn || null,
        description: pDesc || null,
        active: true,
        variants: [
          {
            sku: vSku,
            colour: vColour || null,
            size: vSize || null,
            designCode: vDesign || null,
            purchasePrice: Number(vPurchase) || 0,
            sellingPrice: Number(vSelling),
            gstRate: Number(vGst) || 0,
            taxExempt: Number(vGst) === 0,
            initialStock: Number(vStock) || 0,
            lowStockThreshold: 5,
            initialBarcode: vBarcode.trim() || null,
            initialBarcodeType: vBarcodeType,
          },
        ],
      });
      showToast('Product and initial variant created');
      setProductModalOpen(false);
      setPName('');
      setVSku('');
      setVSelling('');
      setVBarcode('');
      loadData();
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to create product'), 'error');
    }
  };

  const handleAddVariant = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!variantModalProduct) return;
    try {
      await api.post(`/products/${variantModalProduct.id}/variants`, {
        sku: vSku,
        colour: vColour || null,
        size: vSize || null,
        designCode: vDesign || null,
        purchasePrice: Number(vPurchase) || 0,
        sellingPrice: Number(vSelling),
        gstRate: Number(vGst) || 0,
        taxExempt: Number(vGst) === 0,
        initialStock: Number(vStock) || 0,
        lowStockThreshold: 5,
        initialBarcode: vBarcode.trim() || null,
        initialBarcodeType: vBarcodeType,
      });
      showToast(`Variant ${vSku} added to ${variantModalProduct.name}`);
      setVariantModalProduct(null);
      setVSku('');
      setVSelling('');
      setVBarcode('');
      loadData();
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to add variant'), 'error');
    }
  };

  const toggleProductActive = async (p: ProductDto) => {
    try {
      await api.patch(`/products/${p.id}/status`, { active: !p.active });
      showToast(`${p.name} ${!p.active ? 'activated' : 'deactivated'}`);
      loadData();
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to update status'), 'error');
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-3xl font-serif font-bold text-maroon">Products & Variants</h1>
          <p className="text-sm text-gray-600">
            Ethnic wear catalogue with colour, size, design code, HSN & variant-wise stock
          </p>
        </div>
        {canEdit && (
          <button
            type="button"
            onClick={() => setProductModalOpen(true)}
            className="px-4 py-2.5 rounded-xl bg-maroon text-white text-sm font-semibold hover:bg-maroon-dark border border-gold flex items-center gap-2 shadow-ethnic"
          >
            <Plus className="w-4 h-4 text-gold-light" /> Add Product
          </button>
        )}
      </div>

      {/* Filters */}
      <div className="bg-white rounded-2xl border border-gold/40 p-4 flex flex-wrap gap-3 items-center shadow-ethnic">
        <div className="relative flex-1 min-w-[220px]">
          <Search className="w-4 h-4 text-gray-400 absolute left-3 top-3" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search by product name, brand, or fabric..."
            className="w-full pl-9 pr-3 py-2 rounded-xl border border-gold/50 text-sm"
          />
        </div>
        <select
          value={selectedCat}
          onChange={(e) => setSelectedCat(e.target.value)}
          className="px-3 py-2 rounded-xl border border-gold/50 text-sm bg-ivory-light"
        >
          <option value="">All Categories</option>
          {categories.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </select>
      </div>

      {loading ? (
        <div className="p-8 text-center text-maroon">Loading catalogue...</div>
      ) : (
        <div className="space-y-4">
          {products.map((p) => (
            <div
              key={p.id}
              className="bg-white rounded-2xl border border-gold/50 overflow-hidden shadow-ethnic"
            >
              <div className="p-4 bg-ivory/40 border-b border-gold/30 flex flex-wrap items-center justify-between gap-3">
                <div>
                  <div className="flex items-center gap-2.5">
                    <h3 className="text-xl font-serif font-bold text-maroon">{p.name}</h3>
                    <span className="px-2.5 py-0.5 rounded-full text-[11px] font-semibold bg-gold/25 text-maroon">
                      {p.categoryName}
                    </span>
                    <span
                      className={`px-2 py-0.5 rounded-full text-[10px] font-bold ${
                        p.active ? 'bg-teal/15 text-teal-dark' : 'bg-gray-200 text-gray-600'
                      }`}
                    >
                      {p.active ? 'ACTIVE' : 'INACTIVE'}
                    </span>
                  </div>
                  <p className="text-xs text-gray-600 mt-0.5">
                    {p.brand ? `Brand: ${p.brand} • ` : ''}
                    {p.fabric ? `Fabric: ${p.fabric} • ` : ''}
                    {p.hsnCode ? `HSN: ${p.hsnCode}` : ''}
                  </p>
                </div>

                {canEdit && (
                  <div className="flex items-center gap-2">
                    <button
                      type="button"
                      onClick={() => {
                        setVariantModalProduct(p);
                        setVSku('');
                        setVSelling('');
                        setVBarcode('');
                      }}
                      className="px-3 py-1.5 rounded-lg bg-teal text-white text-xs font-semibold hover:bg-teal-dark flex items-center gap-1"
                    >
                      <Layers className="w-3.5 h-3.5" /> + Variant
                    </button>
                    <button
                      type="button"
                      onClick={() => toggleProductActive(p)}
                      className="px-3 py-1.5 rounded-lg border border-gold/60 text-xs font-semibold text-maroon hover:bg-ivory"
                    >
                      {p.active ? 'Deactivate' : 'Activate'}
                    </button>
                  </div>
                )}
              </div>

              <div className="overflow-x-auto p-4">
                <table className="w-full text-xs text-left">
                  <thead>
                    <tr className="border-b border-gold/30 text-maroon uppercase">
                      <th className="py-2">SKU</th>
                      <th className="py-2">Colour / Size / Design</th>
                      <th className="py-2">Barcodes</th>
                      <th className="py-2 text-right">Purchase</th>
                      <th className="py-2 text-right">Selling Price</th>
                      <th className="py-2 text-right">GST</th>
                      <th className="py-2 text-right">Stock</th>
                    </tr>
                  </thead>
                  <tbody>
                    {p.variants.map((v) => (
                      <tr key={v.id} className="border-b border-ivory-dark/60">
                        <td className="py-2 font-mono font-bold text-maroon">{v.sku}</td>
                        <td className="py-2">
                          {v.colour || '-'} / {v.size || '-'}
                          {v.designCode ? ` (${v.designCode})` : ''}
                        </td>
                        <td className="py-2">
                          {v.barcodes.length === 0 ? (
                            <span className="text-gray-400">None</span>
                          ) : (
                            <div className="flex flex-wrap gap-1">
                              {v.barcodes.map((b) => (
                                <span
                                  key={b.id}
                                  className="px-2 py-0.5 rounded bg-ivory font-mono text-[10px] border border-gold/40"
                                >
                                  <Tag className="w-2.5 h-2.5 inline mr-1" />
                                  {b.barcodeValue}
                                </span>
                              ))}
                            </div>
                          )}
                        </td>
                        <td className="py-2 text-right text-gray-500">{formatInr(v.purchasePrice)}</td>
                        <td className="py-2 text-right font-bold">{formatInr(v.sellingPrice)}</td>
                        <td className="py-2 text-right">{v.taxExempt ? 'Exempt' : `${v.gstRate}%`}</td>
                        <td
                          className={`py-2 text-right font-bold ${
                            v.quantityOnHand <= v.lowStockThreshold ? 'text-coral-dark' : 'text-teal-dark'
                          }`}
                        >
                          {v.quantityOnHand}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          ))}
        </div>
      )}

      {/* Create Product Modal */}
      <Modal
        open={productModalOpen}
        onClose={() => setProductModalOpen(false)}
        title="Add New Ethnic Product & First Variant"
      >
        <form onSubmit={handleCreateProduct} className="space-y-4 text-sm">
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-bold text-maroon mb-1">Product Name *</label>
              <input
                type="text"
                required
                value={pName}
                onChange={(e) => setPName(e.target.value)}
                placeholder="e.g. Banarasi Silk Saree"
                className="w-full px-3 py-2 rounded-xl border border-gold/50"
              />
            </div>
            <div>
              <label className="block text-xs font-bold text-maroon mb-1">Category *</label>
              <select
                value={pCatId}
                onChange={(e) => setPCatId(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-gold/50 bg-white"
              >
                {categories.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.name}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-xs font-bold text-maroon mb-1">Brand / Weaver</label>
              <input
                type="text"
                value={pBrand}
                onChange={(e) => setPBrand(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-gold/50"
              />
            </div>
            <div>
              <label className="block text-xs font-bold text-maroon mb-1">Fabric</label>
              <input
                type="text"
                value={pFabric}
                onChange={(e) => setPFabric(e.target.value)}
                placeholder="Katan Silk, Organza, Cotton..."
                className="w-full px-3 py-2 rounded-xl border border-gold/50"
              />
            </div>
            <div>
              <label className="block text-xs font-bold text-maroon mb-1">HSN Code</label>
              <input
                type="text"
                value={pHsn}
                onChange={(e) => setPHsn(e.target.value)}
                placeholder="e.g. 5007"
                className="w-full px-3 py-2 rounded-xl border border-gold/50"
              />
            </div>
            <div>
              <label className="block text-xs font-bold text-maroon mb-1">Description</label>
              <input
                type="text"
                value={pDesc}
                onChange={(e) => setPDesc(e.target.value)}
                className="w-full px-3 py-2 rounded-xl border border-gold/50"
              />
            </div>
          </div>

          <div className="pt-3 border-t border-gold/30">
            <h4 className="font-bold text-maroon text-xs uppercase mb-2">Initial Variant</h4>
            <div className="grid grid-cols-2 md:grid-cols-3 gap-3">
              <input
                type="text"
                required
                value={vSku}
                onChange={(e) => setVSku(e.target.value)}
                placeholder="SKU * (e.g. BSS-RED)"
                className="px-3 py-2 rounded-xl border border-gold/50"
              />
              <input
                type="text"
                value={vColour}
                onChange={(e) => setVColour(e.target.value)}
                placeholder="Colour"
                className="px-3 py-2 rounded-xl border border-gold/50"
              />
              <input
                type="text"
                value={vSize}
                onChange={(e) => setVSize(e.target.value)}
                placeholder="Size (Free, M, L)"
                className="px-3 py-2 rounded-xl border border-gold/50"
              />
              <input
                type="number"
                step="0.01"
                value={vPurchase}
                onChange={(e) => setVPurchase(e.target.value)}
                placeholder="Purchase ₹"
                className="px-3 py-2 rounded-xl border border-gold/50"
              />
              <input
                type="number"
                required
                step="0.01"
                value={vSelling}
                onChange={(e) => setVSelling(e.target.value)}
                placeholder="Selling ₹ *"
                className="px-3 py-2 rounded-xl border border-gold/50"
              />
              <input
                type="number"
                step="0.01"
                value={vGst}
                onChange={(e) => setVGst(e.target.value)}
                placeholder="GST %"
                className="px-3 py-2 rounded-xl border border-gold/50"
              />
              <input
                type="number"
                min="0"
                value={vStock}
                onChange={(e) => setVStock(e.target.value)}
                placeholder="Opening Stock"
                className="px-3 py-2 rounded-xl border border-gold/50"
              />
              <input
                type="text"
                value={vBarcode}
                onChange={(e) => setVBarcode(e.target.value)}
                placeholder="Manufacturer Barcode"
                className="px-3 py-2 rounded-xl border border-gold/50 font-mono"
              />
              <select
                value={vBarcodeType}
                onChange={(e) => setVBarcodeType(e.target.value as BarcodeType)}
                className="px-3 py-2 rounded-xl border border-gold/50 bg-white"
              >
                <option value="EAN_13">EAN-13</option>
                <option value="EAN_8">EAN-8</option>
                <option value="UPC_A">UPC-A</option>
                <option value="CODE_128">Code 128</option>
              </select>
            </div>
          </div>

          <button
            type="submit"
            className="w-full py-2.5 rounded-xl bg-maroon text-white font-semibold hover:bg-maroon-dark"
          >
            Save Product & Variant
          </button>
        </form>
      </Modal>

      {/* Add Variant Modal */}
      <Modal
        open={Boolean(variantModalProduct)}
        onClose={() => setVariantModalProduct(null)}
        title={`Add Variant — ${variantModalProduct?.name || ''}`}
      >
        <form onSubmit={handleAddVariant} className="space-y-3 text-sm">
          <div className="grid grid-cols-2 gap-3">
            <input
              type="text"
              required
              value={vSku}
              onChange={(e) => setVSku(e.target.value)}
              placeholder="SKU *"
              className="px-3 py-2 rounded-xl border border-gold/50"
            />
            <input
              type="text"
              value={vColour}
              onChange={(e) => setVColour(e.target.value)}
              placeholder="Colour"
              className="px-3 py-2 rounded-xl border border-gold/50"
            />
            <input
              type="text"
              value={vSize}
              onChange={(e) => setVSize(e.target.value)}
              placeholder="Size"
              className="px-3 py-2 rounded-xl border border-gold/50"
            />
            <input
              type="text"
              value={vDesign}
              onChange={(e) => setVDesign(e.target.value)}
              placeholder="Design Code"
              className="px-3 py-2 rounded-xl border border-gold/50"
            />
            <input
              type="number"
              step="0.01"
              value={vPurchase}
              onChange={(e) => setVPurchase(e.target.value)}
              placeholder="Purchase Price ₹"
              className="px-3 py-2 rounded-xl border border-gold/50"
            />
            <input
              type="number"
              required
              step="0.01"
              value={vSelling}
              onChange={(e) => setVSelling(e.target.value)}
              placeholder="Selling Price ₹ *"
              className="px-3 py-2 rounded-xl border border-gold/50"
            />
            <input
              type="number"
              step="0.01"
              value={vGst}
              onChange={(e) => setVGst(e.target.value)}
              placeholder="GST %"
              className="px-3 py-2 rounded-xl border border-gold/50"
            />
            <input
              type="number"
              min="0"
              value={vStock}
              onChange={(e) => setVStock(e.target.value)}
              placeholder="Opening Stock"
              className="px-3 py-2 rounded-xl border border-gold/50"
            />
            <input
              type="text"
              value={vBarcode}
              onChange={(e) => setVBarcode(e.target.value)}
              placeholder="Barcode (preserves leading 0)"
              className="px-3 py-2 rounded-xl border border-gold/50 font-mono"
            />
            <select
              value={vBarcodeType}
              onChange={(e) => setVBarcodeType(e.target.value as BarcodeType)}
              className="px-3 py-2 rounded-xl border border-gold/50 bg-white"
            >
              <option value="EAN_13">EAN-13</option>
              <option value="EAN_8">EAN-8</option>
              <option value="UPC_A">UPC-A</option>
              <option value="CODE_128">Code 128</option>
            </select>
          </div>
          <button
            type="submit"
            className="w-full py-2.5 rounded-xl bg-teal text-white font-semibold hover:bg-teal-dark"
          >
            Add Variant
          </button>
        </form>
      </Modal>
    </div>
  );
};
