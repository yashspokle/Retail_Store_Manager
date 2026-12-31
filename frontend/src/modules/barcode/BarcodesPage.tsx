import React, { useEffect, useState, useCallback } from 'react';
import { Barcode, Plus, Trash2, ScanBarcode } from 'lucide-react';
import { api, formatInr, getErrorMessage } from '../../services/api';
import { useToast } from '../../components/Toast';
import type { ProductDto, PageResponse, BarcodeType, BarcodeScanResult, CategoryDto } from '../../types';

export const BarcodesPage: React.FC = () => {
  const { showToast } = useToast();
  const [products, setProducts] = useState<ProductDto[]>([]);
  const [categories, setCategories] = useState<CategoryDto[]>([]);
  const [selectedVariantId, setSelectedVariantId] = useState('');
  const [barcodeValue, setBarcodeValue] = useState('');
  const [barcodeType, setBarcodeType] = useState<BarcodeType>('EAN_13');
  const [mySellingPrice, setMySellingPrice] = useState('');
  const [testCode, setTestCode] = useState('');
  const [testResult, setTestResult] = useState<BarcodeScanResult | null>(null);

  // Quick New Product + Barcode + My Price state
  const [qBarcode, setQBarcode] = useState('');
  const [qBarcodeType, setQBarcodeType] = useState<BarcodeType>('CODE_128');
  const [qName, setQName] = useState('');
  const [qCatId, setQCatId] = useState('');
  const [qPrice, setQPrice] = useState('');
  const [qStock, setQStock] = useState('1');

  const loadProducts = useCallback(async () => {
    try {
      const [prodRes, catRes] = await Promise.all([
        api.get<PageResponse<ProductDto>>('/products?page=0&size=100'),
        api.get<CategoryDto[]>('/categories'),
      ]);
      setProducts(prodRes.data.content);
      setCategories(catRes.data);
      if (!qCatId && catRes.data.length > 0) setQCatId(catRes.data[0].id);
      const firstVariant = prodRes.data.content.flatMap((p) => p.variants)[0];
      if (!selectedVariantId && firstVariant) {
        setSelectedVariantId(firstVariant.id);
        setMySellingPrice(String(firstVariant.sellingPrice));
      }
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to load variants'), 'error');
    }
  }, [selectedVariantId, qCatId, showToast]);

  useEffect(() => {
    loadProducts();
  }, [loadProducts]);

  const handleAssignBarcode = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const parsedPrice = mySellingPrice ? Number(mySellingPrice) : null;
      await api.post('/barcodes', {
        variantId: selectedVariantId,
        barcodeValue: barcodeValue.trim(),
        barcodeType,
        primary: false,
        overrideSellingPrice: parsedPrice && parsedPrice > 0 ? parsedPrice : null,
      });
      showToast(`Barcode ${barcodeValue} mapped${parsedPrice ? ` at ${formatInr(parsedPrice)}` : ''}`);
      setBarcodeValue('');
      loadProducts();
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to map barcode'), 'error');
    }
  };

  const handleQuickCreateWithBarcode = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const code = qBarcode.trim();
      const autoSku = `SS-${code.slice(-8).toUpperCase()}`;
      await api.post('/products', {
        categoryId: qCatId,
        name: qName.trim(),
        active: true,
        variants: [
          {
            sku: autoSku,
            purchasePrice: 0,
            sellingPrice: Number(qPrice),
            gstRate: 5,
            taxExempt: false,
            initialStock: Number(qStock) || 1,
            lowStockThreshold: 3,
            initialBarcode: code,
            initialBarcodeType: qBarcodeType,
          },
        ],
      });
      showToast(`Created "${qName}" with barcode ${code} at ${formatInr(Number(qPrice))}`);
      setQBarcode('');
      setQName('');
      setQPrice('');
      setQStock('1');
      loadProducts();
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to create product with barcode'), 'error');
    }
  };

  const handleDeleteBarcode = async (id: string) => {
    try {
      await api.delete(`/barcodes/${id}`);
      showToast('Barcode removed');
      loadProducts();
    } catch (err) {
      showToast(getErrorMessage(err, 'Failed to delete barcode'), 'error');
    }
  };

  const handleTestScan = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const res = await api.get<BarcodeScanResult>(`/barcodes/${encodeURIComponent(testCode.trim())}`);
      setTestResult(res.data);
    } catch (err) {
      setTestResult(null);
      showToast(getErrorMessage(err, 'Scan lookup failed'), 'error');
    }
  };

  const allVariants = products.flatMap((p) =>
    p.variants.map((v) => ({ ...v, productName: p.name }))
  );

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-3xl font-serif font-bold text-maroon">Barcode Management</h1>
        <p className="text-sm text-gray-600">
          Map manufacturer barcodes (EAN-13, EAN-8, UPC-A, Code 128) with leading-zero preservation
        </p>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <form
          onSubmit={handleAssignBarcode}
          className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic space-y-4"
        >
          <h2 className="text-xl font-serif font-bold text-maroon flex items-center gap-2">
            <Plus className="w-5 h-5 text-gold-dark" /> Assign Manufacturer Barcode
          </h2>
          <div>
            <label className="block text-xs font-bold text-maroon mb-1">Target Product Variant</label>
            <select
              value={selectedVariantId}
              onChange={(e) => {
                const vId = e.target.value;
                setSelectedVariantId(vId);
                const found = allVariants.find((v) => v.id === vId);
                if (found) setMySellingPrice(String(found.sellingPrice));
              }}
              className="w-full px-3 py-2 rounded-xl border border-gold/50 text-sm bg-ivory-light"
            >
              {allVariants.map((v) => (
                <option key={v.id} value={v.id}>
                  {v.productName} — {v.sku} ({formatInr(v.sellingPrice)})
                </option>
              ))}
            </select>
          </div>
          <div className="grid grid-cols-3 gap-3">
            <div>
              <label className="block text-xs font-bold text-maroon mb-1">Barcode String *</label>
              <input
                type="text"
                required
                value={barcodeValue}
                onChange={(e) => setBarcodeValue(e.target.value)}
                placeholder="e.g. 0890123450001"
                className="w-full px-3 py-2 rounded-xl border border-gold/50 font-mono text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-bold text-maroon mb-1">Symbology</label>
              <select
                value={barcodeType}
                onChange={(e) => setBarcodeType(e.target.value as BarcodeType)}
                className="w-full px-3 py-2 rounded-xl border border-gold/50 text-sm bg-white"
              >
                <option value="EAN_13">EAN-13 (13 digits)</option>
                <option value="EAN_8">EAN-8 (8 digits)</option>
                <option value="UPC_A">UPC-A (12 digits)</option>
                <option value="CODE_128">Code 128</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-bold text-maroon mb-1">My Price (₹)</label>
              <input
                type="number"
                min="0.01"
                step="0.01"
                value={mySellingPrice}
                onChange={(e) => setMySellingPrice(e.target.value)}
                placeholder="Set store price"
                className="w-full px-3 py-2 rounded-xl border border-gold/50 text-sm font-semibold"
              />
            </div>
          </div>
          <button
            type="submit"
            className="px-5 py-2.5 rounded-xl bg-maroon text-white text-sm font-semibold hover:bg-maroon-dark"
          >
            Save Barcode &amp; My Price
          </button>
        </form>

        <form
          onSubmit={handleQuickCreateWithBarcode}
          className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic space-y-3"
        >
          <h2 className="text-xl font-serif font-bold text-maroon flex items-center gap-2">
            <Plus className="w-5 h-5 text-teal" /> Quick Add Item with Barcode &amp; My Price
          </h2>
          <p className="text-xs text-gray-500">
            Scan a tag with a different MRP printed on it, give it a name, and set your own shop price.
          </p>
          <div className="grid grid-cols-2 gap-3 text-sm">
            <input
              type="text"
              required
              value={qBarcode}
              onChange={(e) => setQBarcode(e.target.value)}
              placeholder="Scan / Enter Barcode *"
              className="px-3 py-2 rounded-xl border border-gold/50 font-mono"
            />
            <select
              value={qBarcodeType}
              onChange={(e) => setQBarcodeType(e.target.value as BarcodeType)}
              className="px-3 py-2 rounded-xl border border-gold/50 bg-white"
            >
              <option value="CODE_128">Code 128 / Any Tag</option>
              <option value="EAN_13">EAN-13 (13 digits)</option>
              <option value="EAN_8">EAN-8 (8 digits)</option>
              <option value="UPC_A">UPC-A (12 digits)</option>
            </select>
            <input
              type="text"
              required
              value={qName}
              onChange={(e) => setQName(e.target.value)}
              placeholder="Product Name *"
              className="px-3 py-2 rounded-xl border border-gold/50"
            />
            <select
              value={qCatId}
              onChange={(e) => setQCatId(e.target.value)}
              className="px-3 py-2 rounded-xl border border-gold/50 bg-white"
            >
              {categories.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
            </select>
            <input
              type="number"
              required
              min="0.01"
              step="0.01"
              value={qPrice}
              onChange={(e) => setQPrice(e.target.value)}
              placeholder="My Selling Price (₹) *"
              className="px-3 py-2 rounded-xl border border-gold/50 font-semibold"
            />
            <input
              type="number"
              required
              min="0"
              value={qStock}
              onChange={(e) => setQStock(e.target.value)}
              placeholder="Stock Qty"
              className="px-3 py-2 rounded-xl border border-gold/50"
            />
          </div>
          <button
            type="submit"
            className="px-5 py-2.5 rounded-xl bg-teal text-white text-sm font-semibold hover:bg-teal-dark"
          >
            Create Product &amp; Map Barcode
          </button>
        </form>

        <div className="lg:col-span-2 bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic space-y-4">
          <h2 className="text-xl font-serif font-bold text-maroon flex items-center gap-2">
            <ScanBarcode className="w-5 h-5 text-teal" /> Verify Scanner Lookup
          </h2>
          <form onSubmit={handleTestScan} className="flex gap-2">
            <input
              type="text"
              value={testCode}
              onChange={(e) => setTestCode(e.target.value)}
              placeholder="Scan or type barcode to verify..."
              className="flex-1 px-3 py-2 rounded-xl border border-gold/50 font-mono text-sm"
            />
            <button
              type="submit"
              className="px-4 py-2 rounded-xl bg-teal text-white text-sm font-semibold hover:bg-teal-dark"
            >
              Test Scan
            </button>
          </form>
          {testResult && (
            <div className="p-3.5 rounded-xl bg-ivory border border-gold/50 text-xs space-y-1">
              <div className="font-bold text-sm text-maroon">{testResult.productName}</div>
              <div>
                SKU: <span className="font-mono">{testResult.sku}</span> • {testResult.colour || '-'} •{' '}
                {testResult.size || '-'}
              </div>
              <div>
                Price: <strong>{formatInr(testResult.sellingPrice)}</strong> • Stock:{' '}
                <strong>{testResult.quantityOnHand}</strong>
              </div>
            </div>
          )}
        </div>
      </div>

      <div className="bg-white rounded-2xl border border-gold/50 p-5 shadow-ethnic overflow-x-auto">
        <h2 className="text-xl font-serif font-bold text-maroon mb-3">All Mapped Barcodes</h2>
        <table className="w-full text-xs text-left">
          <thead>
            <tr className="border-b border-gold/40 text-maroon uppercase">
              <th className="py-2">Barcode Value</th>
              <th className="py-2">Format</th>
              <th className="py-2">Product</th>
              <th className="py-2">SKU / Variant</th>
              <th className="py-2 text-right">Action</th>
            </tr>
          </thead>
          <tbody>
            {allVariants.flatMap((v) =>
              v.barcodes.map((b) => (
                <tr key={b.id} className="border-b border-ivory-dark/70">
                  <td className="py-2 font-mono font-bold text-maroon">
                    <Barcode className="w-3.5 h-3.5 inline mr-1.5 text-gold-dark" />
                    {b.barcodeValue}
                  </td>
                  <td className="py-2">{b.barcodeType}</td>
                  <td className="py-2 font-medium">{v.productName}</td>
                  <td className="py-2">
                    {v.sku} ({v.colour || '-'})
                  </td>
                  <td className="py-2 text-right">
                    <button
                      type="button"
                      onClick={() => handleDeleteBarcode(b.id)}
                      className="p-1.5 text-coral-dark hover:bg-coral/15 rounded-lg"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
};
