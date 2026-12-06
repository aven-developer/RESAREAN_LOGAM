import React, { useMemo, useState } from 'react';
import {
  ShoppingBag,
  Factory,
  Banknote,
  Building2,
  Pencil,
  Plus,
  Trash2,
  CheckCircle2,
  AlertCircle,
  Boxes,
} from 'lucide-react';
import { CreateTxCartItem, useScrapData } from '../context/DataContext';
import { MaterialPrice, PaymentMethod, TransactionType, TransactionWithItems } from '../types/models';
import { formatRupiah, formatWeight, generateId } from '../utils/format';
import { ReceiptModal } from '../components/ReceiptModal';

export const NewTransactionPage: React.FC = () => {
  const { activeMaterials, suppliers, stockByMaterialName, createTransaction } = useScrapData();

  const [txType, setTxType] = useState<TransactionType>('PURCHASE');
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>('TUNAI');
  const [supplierNameInput, setSupplierNameInput] = useState('');
  const [selectedSupplierId, setSelectedSupplierId] = useState('');
  const [selectedMaterialId, setSelectedMaterialId] = useState('');
  const [customMaterialName, setCustomMaterialName] = useState('');
  const [customMaterialPrice, setCustomMaterialPrice] = useState('');
  const [weightInput, setWeightInput] = useState('');
  const [isEditingPrice, setIsEditingPrice] = useState(false);
  const [customPriceInput, setCustomPriceInput] = useState('');
  const [notes, setNotes] = useState('');
  const [cart, setCart] = useState<CreateTxCartItem[]>([]);

  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [confirmBigTx, setConfirmBigTx] = useState(false);
  const [createdReceipt, setCreatedReceipt] = useState<TransactionWithItems | null>(null);

  const isSale = txType === 'SALE';

  // Saat SALE: hanya tampilkan material aktif yang punya stok > 0 (case-insensitive trimmed)
  const availableMaterials = useMemo(() => {
    if (!isSale) return activeMaterials;
    return activeMaterials.filter((m) => {
      const stock = stockByMaterialName.get(m.name.trim().toLowerCase()) ?? 0;
      return stock > 0;
    });
  }, [isSale, activeMaterials, stockByMaterialName]);

  const selectedMaterial = useMemo(
    () => activeMaterials.find((m) => m.id === selectedMaterialId) || null,
    [activeMaterials, selectedMaterialId]
  );

  const isCustomSelected = selectedMaterialId === '__CUSTOM__';

  const currentUnitPrice = useMemo(() => {
    if (isCustomSelected) return Number(customMaterialPrice) || 0;
    if (!selectedMaterial) return 0;
    if (isEditingPrice) return Number(customPriceInput) || 0;
    return selectedMaterial.currentPrice;
  }, [isCustomSelected, customMaterialPrice, selectedMaterial, isEditingPrice, customPriceInput]);

  const previewWeight = Number(weightInput) || 0;
  const previewSubtotal = Math.round(previewWeight * currentUnitPrice);

  const selectedStockRemaining = useMemo(() => {
    if (!selectedMaterial) return 0;
    const key = selectedMaterial.name.trim().toLowerCase();
    const totalAvail = stockByMaterialName.get(key) ?? 0;
    const inCart = cart
      .filter((c) => !c.isCustom && c.material.name.trim().toLowerCase() === key)
      .reduce((sum, c) => sum + c.weight, 0);
    return Math.max(0, totalAvail - inCart);
  }, [selectedMaterial, stockByMaterialName, cart]);

  const handleTypeChange = (nextType: TransactionType) => {
    setTxType(nextType);
    setSelectedMaterialId('');
    setIsEditingPrice(false);
    setCustomPriceInput('');
    setCart([]);
    setErrorMsg(null);
  };

  const handleMaterialChange = (matId: string) => {
    setSelectedMaterialId(matId);
    setIsEditingPrice(false);
    setErrorMsg(null);
    const found = activeMaterials.find((m) => m.id === matId);
    setCustomPriceInput(found ? String(found.currentPrice) : '');
  };

  const handleAddToCart = () => {
    setErrorMsg(null);
    const weight = Number(weightInput);
    if (!Number.isFinite(weight) || weight <= 0) {
      setErrorMsg('Berat (kg) harus lebih dari 0.');
      return;
    }

    if (isCustomSelected) {
      if (isSale) {
        setErrorMsg('Penjualan ke pabrik hanya diperbolehkan untuk material yang ada di stok gudang.');
        return;
      }
      const name = customMaterialName.trim();
      const price = Number(customMaterialPrice);
      if (!name) {
        setErrorMsg('Masukkan nama material lainnya.');
        return;
      }
      if (!Number.isFinite(price) || price <= 0) {
        setErrorMsg('Harga/kg material lainnya harus lebih dari 0.');
        return;
      }
      const customMat: MaterialPrice = {
        id: `custom_${generateId()}`,
        name,
        unit: 'KG',
        currentPrice: Math.round(price),
        updatedAt: Date.now(),
        isActive: false,
      };
      setCart((prev) => [
        ...prev,
        {
          material: customMat,
          weight,
          pricePerKg: Math.round(price),
          subtotal: Math.round(weight * price),
          isCustom: true,
        },
      ]);
      setCustomMaterialName('');
      setCustomMaterialPrice('');
      setWeightInput('');
      setSelectedMaterialId('');
      return;
    }

    if (!selectedMaterial) {
      setErrorMsg('Pilih jenis material terlebih dahulu.');
      return;
    }

    const price = currentUnitPrice;
    if (!Number.isFinite(price) || price <= 0) {
      setErrorMsg('Harga/kg harus lebih dari 0.');
      return;
    }

    // Validasi ketat stok untuk PENJUALAN PABRIK
    if (isSale) {
      const key = selectedMaterial.name.trim().toLowerCase();
      const availableStock = stockByMaterialName.get(key) ?? 0;
      const alreadyInCart = cart
        .filter((c) => !c.isCustom && c.material.name.trim().toLowerCase() === key)
        .reduce((s, c) => s + c.weight, 0);
      const remaining = availableStock - alreadyInCart;

      if (weight > remaining + 1e-9) {
        setErrorMsg(
          `Stok ${selectedMaterial.name} tidak mencukupi! Stok tersedia: ${formatWeight(availableStock)}, sudah di keranjang: ${formatWeight(alreadyInCart)}, maksimal bisa dijual: ${formatWeight(Math.max(0, remaining))}.`
        );
        return;
      }
    }

    setCart((prev) => [
      ...prev,
      {
        material: selectedMaterial,
        weight,
        pricePerKg: Math.round(price),
        subtotal: Math.round(weight * price),
        isCustom: false,
      },
    ]);
    setWeightInput('');
    setIsEditingPrice(false);
  };

  const totalWeight = useMemo(() => cart.reduce((s, c) => s + c.weight, 0), [cart]);
  const totalPrice = useMemo(() => cart.reduce((s, c) => s + c.subtotal, 0), [cart]);

  const executeSave = async () => {
    setSubmitting(true);
    setErrorMsg(null);
    setConfirmBigTx(false);
    try {
      const result = await createTransaction({
        type: txType,
        paymentMethod,
        supplierId: selectedSupplierId,
        supplierName: supplierNameInput,
        items: cart,
        notes,
      });
      setCreatedReceipt(result);
      // Reset form
      setCart([]);
      setNotes('');
      setSupplierNameInput('');
      setSelectedSupplierId('');
      setSelectedMaterialId('');
      setWeightInput('');
      setIsEditingPrice(false);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Gagal menyimpan transaksi');
    } finally {
      setSubmitting(false);
    }
  };

  const handleSaveClick = () => {
    setErrorMsg(null);
    if (!supplierNameInput.trim()) {
      setErrorMsg(isSale ? 'Nama Pabrik / Pembeli wajib diisi.' : 'Nama Penjual / Pemasok wajib diisi.');
      return;
    }
    if (cart.length === 0) {
      setErrorMsg('Tambahkan minimal 1 item ke keranjang terlebih dahulu.');
      return;
    }
    if (totalPrice > 1_000_000) {
      setConfirmBigTx(true);
      return;
    }
    executeSave();
  };

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-xl sm:text-2xl font-extrabold text-slate-900">Transaksi Baru</h2>
        <p className="text-sm text-slate-500">
          Catat pembelian dari pemasok atau penjualan stok ke pabrik.
        </p>
      </div>

      {errorMsg && (
        <div className="flex items-start gap-2.5 rounded-2xl bg-red-50 border border-red-200 p-4 text-sm text-red-800">
          <AlertCircle className="w-5 h-5 shrink-0 mt-0.5 text-red-600" />
          <span>{errorMsg}</span>
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left Form Column */}
        <div className="lg:col-span-7 space-y-5">
          {/* Tipe Transaksi & Pembayaran */}
          <div className="bg-white rounded-2xl p-5 border border-slate-200/80 shadow-sm space-y-5">
            <div>
              <label className="block text-xs font-bold uppercase tracking-wider text-slate-500 mb-2.5">
                Jenis Transaksi
              </label>
              <div className="grid grid-cols-2 gap-3">
                <button
                  type="button"
                  onClick={() => handleTypeChange('PURCHASE')}
                  className={`p-3.5 rounded-xl border-2 text-left transition flex items-center gap-3 ${
                    !isSale
                      ? 'border-brand bg-brand-soft/60 text-brand'
                      : 'border-slate-200 text-slate-600 hover:border-slate-300'
                  }`}
                >
                  <ShoppingBag className="w-5 h-5 shrink-0" />
                  <div>
                    <p className="font-bold text-sm">Pembelian</p>
                    <p className="text-[11px] opacity-80">Beli dari pemasok (+stok)</p>
                  </div>
                </button>
                <button
                  type="button"
                  onClick={() => handleTypeChange('SALE')}
                  className={`p-3.5 rounded-xl border-2 text-left transition flex items-center gap-3 ${
                    isSale
                      ? 'border-brand bg-brand-soft/60 text-brand'
                      : 'border-slate-200 text-slate-600 hover:border-slate-300'
                  }`}
                >
                  <Factory className="w-5 h-5 shrink-0" />
                  <div>
                    <p className="font-bold text-sm">Jual ke Pabrik</p>
                    <p className="text-[11px] opacity-80">Kirim pabrik (-stok)</p>
                  </div>
                </button>
              </div>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              {/* Supplier / Pabrik */}
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1.5">
                  {isSale ? 'Nama Pabrik / Pembeli' : 'Nama Penjual / Pemasok'}
                </label>
                <input
                  type="text"
                  list="supplier-datalist"
                  value={supplierNameInput}
                  onChange={(e) => {
                    const val = e.target.value;
                    setSupplierNameInput(val);
                    const matched = suppliers.find(
                      (s) => s.name.trim().toLowerCase() === val.trim().toLowerCase()
                    );
                    setSelectedSupplierId(matched ? matched.id : '');
                  }}
                  placeholder={isSale ? 'Ketik / pilih pabrik...' : 'Ketik / pilih pemasok...'}
                  className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand focus:ring-2 focus:ring-brand/20 outline-none"
                />
                <datalist id="supplier-datalist">
                  {suppliers.map((s) => (
                    <option key={s.id} value={s.name} />
                  ))}
                </datalist>
              </div>

              {/* Payment Method */}
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1.5">
                  Metode Pembayaran
                </label>
                <div className="grid grid-cols-2 gap-2">
                  <button
                    type="button"
                    onClick={() => setPaymentMethod('TUNAI')}
                    className={`py-2.5 px-3 rounded-xl border text-sm font-semibold flex items-center justify-center gap-1.5 transition ${
                      paymentMethod === 'TUNAI'
                        ? 'bg-brand text-white border-brand'
                        : 'bg-white text-slate-700 border-slate-300 hover:bg-slate-50'
                    }`}
                  >
                    <Banknote className="w-4 h-4" />
                    <span>Tunai</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => setPaymentMethod('TRANSFER')}
                    className={`py-2.5 px-3 rounded-xl border text-sm font-semibold flex items-center justify-center gap-1.5 transition ${
                      paymentMethod === 'TRANSFER'
                        ? 'bg-brand text-white border-brand'
                        : 'bg-white text-slate-700 border-slate-300 hover:bg-slate-50'
                    }`}
                  >
                    <Building2 className="w-4 h-4" />
                    <span>Transfer</span>
                  </button>
                </div>
              </div>
            </div>
          </div>

          {/* Input Item Material */}
          <div className="bg-white rounded-2xl p-5 border border-slate-200/80 shadow-sm space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="font-bold text-slate-900">Input Barang / Timbangan</h3>
              {isSale && (
                <span className="inline-flex items-center gap-1 text-xs font-semibold text-brand bg-brand-soft px-2.5 py-1 rounded-full">
                  <Boxes className="w-3.5 h-3.5" /> Proteksi Anti Stok Minus Aktif
                </span>
              )}
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1.5">Jenis Material</label>
              <select
                value={selectedMaterialId}
                onChange={(e) => handleMaterialChange(e.target.value)}
                disabled={isSale && availableMaterials.length === 0}
                className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-slate-300 bg-white focus:border-brand focus:ring-2 focus:ring-brand/20 outline-none disabled:bg-slate-100 disabled:text-red-600"
              >
                <option value="">
                  {isSale && availableMaterials.length === 0
                    ? 'Stok kosong untuk dijual ke pabrik'
                    : '-- Pilih Jenis Material --'}
                </option>
                {availableMaterials.map((mat) => {
                  const stock = stockByMaterialName.get(mat.name.trim().toLowerCase()) ?? 0;
                  return (
                    <option key={mat.id} value={mat.id}>
                      {mat.name} — {formatRupiah(mat.currentPrice)}/kg (Stok: {formatWeight(stock)})
                    </option>
                  );
                })}
                {!isSale && <option value="__CUSTOM__">+ Lainnya (Material Custom)</option>}
              </select>
            </div>

            {isCustomSelected && !isSale && (
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 p-3.5 rounded-xl bg-amber-50/70 border border-amber-200">
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1">
                    Nama Material Custom
                  </label>
                  <input
                    type="text"
                    value={customMaterialName}
                    onChange={(e) => setCustomMaterialName(e.target.value)}
                    placeholder="Contoh: Kabel Kupas"
                    className="w-full px-3 py-2 text-sm rounded-lg border border-slate-300 bg-white outline-none focus:border-brand"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1">
                    Harga per kg (Rp)
                  </label>
                  <input
                    type="number"
                    min="0"
                    value={customMaterialPrice}
                    onChange={(e) => setCustomMaterialPrice(e.target.value)}
                    placeholder="Contoh: 85000"
                    className="w-full px-3 py-2 text-sm rounded-lg border border-slate-300 bg-white outline-none focus:border-brand"
                  />
                </div>
              </div>
            )}

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 items-end">
              <div>
                <div className="flex items-center justify-between mb-1.5">
                  <label className="text-xs font-semibold text-slate-700">Berat (kg)</label>
                  {isSale && selectedMaterial && (
                    <button
                      type="button"
                      onClick={() => setWeightInput(String(selectedStockRemaining))}
                      className="text-[11px] font-semibold text-brand hover:underline"
                    >
                      Sisa stok: {formatWeight(selectedStockRemaining)} (Isi Maks)
                    </button>
                  )}
                </div>
                <div className="relative">
                  <input
                    type="number"
                    step="0.01"
                    min="0"
                    max={isSale && selectedMaterial ? selectedStockRemaining : undefined}
                    value={weightInput}
                    onChange={(e) => setWeightInput(e.target.value)}
                    placeholder="0"
                    className="w-full pl-3.5 pr-12 py-2.5 text-sm font-semibold rounded-xl border border-slate-300 focus:border-brand focus:ring-2 focus:ring-brand/20 outline-none"
                  />
                  <span className="absolute right-3.5 top-1/2 -translate-y-1/2 text-xs font-semibold text-slate-400">
                    kg
                  </span>
                </div>
              </div>

              {!isCustomSelected && (
                <div>
                  <div className="flex items-center justify-between mb-1.5">
                    <label className="text-xs font-semibold text-slate-700">Harga / kg</label>
                    {selectedMaterial && (
                      <button
                        type="button"
                        onClick={() => {
                          setIsEditingPrice((prev) => !prev);
                          if (!isEditingPrice) {
                            setCustomPriceInput(String(selectedMaterial.currentPrice));
                          }
                        }}
                        className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-lg border border-brand/40 text-brand text-xs font-semibold hover:bg-brand-soft transition"
                      >
                        <Pencil className="w-3 h-3" />
                        <span>{isEditingPrice ? 'Batal Edit' : 'Edit Harga'}</span>
                      </button>
                    )}
                  </div>
                  {isEditingPrice && selectedMaterial ? (
                    <input
                      type="number"
                      min="0"
                      value={customPriceInput}
                      onChange={(e) => setCustomPriceInput(e.target.value)}
                      className="w-full px-3.5 py-2.5 text-sm font-bold rounded-xl border-2 border-brand outline-none"
                    />
                  ) : (
                    <div className="px-3.5 py-2.5 rounded-xl bg-slate-50 border border-slate-200 text-sm font-bold text-slate-800">
                      {selectedMaterial ? formatRupiah(selectedMaterial.currentPrice) : '—'}
                    </div>
                  )}
                </div>
              )}
            </div>

            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pt-2 border-t border-slate-100">
              <div>
                <span className="text-xs text-slate-500">Subtotal Item</span>
                <p className="text-lg font-extrabold text-brand">{formatRupiah(previewSubtotal)}</p>
              </div>
              <button
                type="button"
                onClick={handleAddToCart}
                className="py-2.5 px-5 rounded-xl border-2 border-brand text-brand hover:bg-brand hover:text-white font-bold text-sm inline-flex items-center justify-center gap-2 transition"
              >
                <Plus className="w-4 h-4" />
                <span>Tambah Item ke Keranjang</span>
              </button>
            </div>
          </div>

          {/* Notes */}
          <div className="bg-white rounded-2xl p-5 border border-slate-200/80 shadow-sm">
            <label className="block text-xs font-semibold text-slate-700 mb-1.5">
              Catatan (Opsional)
            </label>
            <textarea
              rows={2}
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              placeholder="Nomor kendaraan, potongan kadar air, atau keterangan lain..."
              className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand focus:ring-2 focus:ring-brand/20 outline-none"
            />
          </div>
        </div>

        {/* Right Cart Summary Column */}
        <div className="lg:col-span-5">
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-sm p-5 sticky top-6 space-y-4">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="font-bold text-slate-900">Keranjang Transaksi</h3>
              <span className="text-xs font-semibold px-2.5 py-1 rounded-full bg-slate-100 text-slate-700">
                {cart.length} item
              </span>
            </div>

            {cart.length === 0 ? (
              <div className="py-10 text-center text-sm text-slate-400">
                Belum ada item di keranjang. Pilih material dan berat di sebelah kiri.
              </div>
            ) : (
              <div className="divide-y divide-slate-100 max-h-80 overflow-y-auto pr-1">
                {cart.map((item, idx) => (
                  <div key={`${item.material.id}-${idx}`} className="py-3 flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <p className="font-semibold text-sm text-slate-900">
                        {item.material.name}
                        {item.isCustom && (
                          <span className="ml-1.5 text-[10px] px-1.5 py-0.5 rounded bg-amber-100 text-amber-800 font-bold">
                            Custom
                          </span>
                        )}
                      </p>
                      <p className="text-xs text-slate-500">
                        {formatWeight(item.weight)} × {formatRupiah(item.pricePerKg)}/kg
                      </p>
                    </div>
                    <div className="flex items-center gap-2 shrink-0">
                      <span className="font-bold text-sm text-slate-900">
                        {formatRupiah(item.subtotal)}
                      </span>
                      <button
                        type="button"
                        onClick={() => setCart((prev) => prev.filter((_, i) => i !== idx))}
                        className="p-1.5 rounded-lg text-slate-400 hover:text-red-600 hover:bg-red-50"
                        title="Hapus item"
                      >
                        <Trash2 className="w-4 h-4" />
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}

            <div className="border-t border-slate-200 pt-4 space-y-2">
              <div className="flex justify-between text-sm text-slate-600">
                <span>Total Berat</span>
                <span className="font-bold text-slate-900">{formatWeight(totalWeight)}</span>
              </div>
              <div className="flex justify-between items-center">
                <span className="font-bold text-slate-900">Total Nilai</span>
                <span className="text-2xl font-extrabold text-brand">{formatRupiah(totalPrice)}</span>
              </div>
            </div>

            <button
              type="button"
              disabled={submitting || cart.length === 0}
              onClick={handleSaveClick}
              className="w-full py-3 px-4 rounded-xl bg-brand hover:bg-brand-light text-white font-bold text-sm flex items-center justify-center gap-2 shadow-sm transition disabled:opacity-50"
            >
              <CheckCircle2 className="w-4 h-4" />
              <span>
                {submitting
                  ? 'Menyimpan ke Cloud...'
                  : isSale
                  ? 'Simpan Transaksi Penjualan'
                  : 'Simpan & Buat Struk Pembelian'}
              </span>
            </button>
          </div>
        </div>
      </div>

      {/* Confirmation dialog for > Rp 1.000.000 */}
      {confirmBigTx && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4">
          <div className="bg-white rounded-2xl max-w-sm w-full p-6 space-y-4 shadow-xl">
            <h4 className="font-bold text-lg text-slate-900">Konfirmasi Transaksi Besar</h4>
            <p className="text-sm text-slate-600">
              Total transaksi ini sebesar{' '}
              <strong className="text-brand">{formatRupiah(totalPrice)}</strong> ({formatWeight(totalWeight)}).
              Pastikan timbangan &amp; harga sudah sesuai sebelum menyimpan.
            </p>
            <div className="flex gap-2.5 pt-2">
              <button
                type="button"
                onClick={() => setConfirmBigTx(false)}
                className="flex-1 py-2.5 rounded-xl border border-slate-300 text-sm font-semibold text-slate-700"
              >
                Periksa Lagi
              </button>
              <button
                type="button"
                onClick={executeSave}
                className="flex-1 py-2.5 rounded-xl bg-brand text-white text-sm font-bold"
              >
                Ya, Simpan
              </button>
            </div>
          </div>
        </div>
      )}

      <ReceiptModal txWithItems={createdReceipt} onClose={() => setCreatedReceipt(null)} />
    </div>
  );
};
