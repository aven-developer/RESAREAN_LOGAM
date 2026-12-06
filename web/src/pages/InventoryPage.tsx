import React, { useMemo, useState } from 'react';
import {
  Boxes,
  Search,
  RefreshCw,
  AlertTriangle,
  Plus,
  Pencil,
  Trash2,
  X,
  Printer,
  Download,
} from 'lucide-react';
import { useScrapData } from '../context/DataContext';
import { useAuth } from '../context/AuthContext';
import { ScrapItem } from '../types/models';
import { CATEGORY_LABELS, formatRupiah, formatWeight } from '../utils/format';
import { exportStockReportCsv } from '../utils/csvExport';
import { PrintableReport } from '../components/PrintableReport';

export const InventoryPage: React.FC = () => {
  const { profile } = useAuth();
  const {
    inventoryRows,
    scrapItems,
    recalculateAndSyncStock,
    saveInventoryItem,
    deleteInventoryItem,
  } = useScrapData();

  const [query, setQuery] = useState('');
  const [categoryFilter, setCategoryFilter] = useState<string>('ALL');
  const [syncing, setSyncing] = useState(false);
  const [syncNotice, setSyncNotice] = useState<string | null>(null);

  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<ScrapItem | null>(null);
  const [itemName, setItemName] = useState('');
  const [itemCategory, setItemCategory] = useState('BESI_TUA');
  const [itemStock, setItemStock] = useState('');
  const [itemPrice, setItemPrice] = useState('');
  const [itemDesc, setItemDesc] = useState('');
  const [saving, setSaving] = useState(false);

  const categories = useMemo(() => {
    const set = new Set<string>();
    inventoryRows.forEach((r) => set.add(r.category));
    return ['ALL', ...Array.from(set)];
  }, [inventoryRows]);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return inventoryRows.filter((item) => {
      if (categoryFilter !== 'ALL' && item.category !== categoryFilter) return false;
      if (!q) return true;
      return item.name.toLowerCase().includes(q) || item.category.toLowerCase().includes(q);
    });
  }, [inventoryRows, categoryFilter, query]);

  const summary = useMemo(() => {
    const totalWeight = inventoryRows.reduce((s, r) => s + r.stockKg, 0);
    const totalValue = inventoryRows.reduce((s, r) => s + r.stockKg * r.pricePerKg, 0);
    const lowCount = inventoryRows.filter((r) => r.stockKg <= 100).length;
    return { totalWeight, totalValue, lowCount };
  }, [inventoryRows]);

  const handleSyncStock = async () => {
    setSyncing(true);
    setSyncNotice(null);
    try {
      await recalculateAndSyncStock();
      setSyncNotice('Stok gudang berhasil dihitung ulang dan disinkronkan ke Cloud.');
    } catch (err) {
      setSyncNotice(err instanceof Error ? err.message : 'Gagal sinkronisasi stok');
    } finally {
      setSyncing(false);
    }
  };

  const openCreate = () => {
    setEditing(null);
    setItemName('');
    setItemCategory('BESI_TUA');
    setItemStock('0');
    setItemPrice('');
    setItemDesc('');
    setModalOpen(true);
  };

  const openEdit = (item: ScrapItem) => {
    const matchedCloud = scrapItems.find(
      (s) => s.id === item.id || s.name.trim().toLowerCase() === item.name.trim().toLowerCase()
    );
    setEditing(matchedCloud || item);
    setItemName(item.name);
    setItemCategory(item.category || 'BESI_TUA');
    setItemStock(String(item.stockKg));
    setItemPrice(String(item.pricePerKg));
    setItemDesc(item.description || '');
    setModalOpen(true);
  };

  const handleSaveItem = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!itemName.trim()) return;
    setSaving(true);
    try {
      await saveInventoryItem({
        id: editing && scrapItems.some((s) => s.id === editing.id) ? editing.id : undefined,
        name: itemName,
        category: itemCategory,
        stockKg: Number(itemStock) || 0,
        pricePerKg: Number(itemPrice) || 0,
        description: itemDesc,
      });
      setModalOpen(false);
      setSyncNotice(editing ? `Item "${itemName}" diperbarui.` : `Item "${itemName}" ditambahkan ke inventori.`);
    } finally {
      setSaving(false);
    }
  };

  const handleDeleteItem = async (item: ScrapItem) => {
    const cloudDoc = scrapItems.find(
      (s) => s.id === item.id || s.name.trim().toLowerCase() === item.name.trim().toLowerCase()
    );
    if (!cloudDoc) {
      setSyncNotice('Item ini berasal dari Daftar Material aktif (hapus melalui menu Harga Material).');
      return;
    }
    if (!window.confirm(`Hapus item inventori "${item.name}"?`)) return;
    await deleteInventoryItem(cloudDoc.id);
    setSyncNotice(`Item "${item.name}" dihapus dari inventori.`);
  };

  return (
    <>
    <div className="no-print space-y-5">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h2 className="text-xl sm:text-2xl font-extrabold text-slate-900">Inventori Stok Gudang</h2>
          <p className="text-sm text-slate-500">
            Stok dihitung otomatis dari transaksi dan dapat disesuaikan langsung.
          </p>
        </div>
        <div className="flex flex-wrap gap-2 self-start sm:self-auto">
          <button
            type="button"
            onClick={() =>
              exportStockReportCsv({
                businessName: profile?.businessName || 'RESAREAN LOGAM',
                businessPhone: profile?.whatsappNumber || '',
                inventoryRows,
              })
            }
            className="px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white hover:bg-slate-50 text-slate-700 text-xs sm:text-sm font-semibold inline-flex items-center gap-1.5"
          >
            <Download className="w-4 h-4" />
            <span>Export CSV Stok</span>
          </button>
          <button
            type="button"
            onClick={() => window.print()}
            className="px-3.5 py-2.5 rounded-xl border border-slate-300 bg-white hover:bg-slate-50 text-slate-700 text-xs sm:text-sm font-semibold inline-flex items-center gap-1.5"
          >
            <Printer className="w-4 h-4" />
            <span>Cetak PDF Stok</span>
          </button>
          <button
            type="button"
            disabled={syncing}
            onClick={handleSyncStock}
            className="px-3.5 py-2.5 rounded-xl border border-brand text-brand hover:bg-brand-soft text-xs sm:text-sm font-semibold inline-flex items-center gap-1.5 disabled:opacity-60"
          >
            <RefreshCw className={`w-4 h-4 ${syncing ? 'animate-spin' : ''}`} />
            <span>{syncing ? 'Menyinkronkan...' : 'Hitung Ulang & Sync'}</span>
          </button>
          <button
            type="button"
            onClick={openCreate}
            className="px-4 py-2.5 rounded-xl bg-brand hover:bg-brand-light text-white text-xs sm:text-sm font-bold inline-flex items-center gap-1.5"
          >
            <Plus className="w-4 h-4" />
            <span>Tambah Item</span>
          </button>
        </div>
      </div>

      {syncNotice && (
        <div className="rounded-xl bg-emerald-50 border border-emerald-200 px-4 py-3 text-sm text-emerald-800 flex items-center justify-between">
          <span>{syncNotice}</span>
          <button type="button" onClick={() => setSyncNotice(null)} className="font-bold">
            ×
          </button>
        </div>
      )}

      {/* Summary Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="bg-white rounded-2xl p-4 border border-slate-200/80 shadow-sm">
          <p className="text-xs font-semibold text-slate-500">Total Berat Stok</p>
          <p className="text-2xl font-extrabold text-slate-900 mt-1">{formatWeight(summary.totalWeight)}</p>
        </div>
        <div className="bg-white rounded-2xl p-4 border border-slate-200/80 shadow-sm">
          <p className="text-xs font-semibold text-slate-500">Estimasi Nilai Aset</p>
          <p className="text-2xl font-extrabold text-brand mt-1">{formatRupiah(summary.totalValue)}</p>
        </div>
        <div className="bg-white rounded-2xl p-4 border border-slate-200/80 shadow-sm">
          <p className="text-xs font-semibold text-slate-500">Stok Menipis (&le; 100 kg)</p>
          <p className="text-2xl font-extrabold text-amber-600 mt-1">{summary.lowCount} material</p>
        </div>
      </div>

      {/* Filter & Search */}
      <div className="bg-white rounded-2xl p-4 border border-slate-200/80 shadow-sm space-y-3">
        <div className="relative">
          <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Cari nama material di gudang..."
            className="w-full pl-10 pr-4 py-2 text-sm rounded-xl border border-slate-300 focus:border-brand outline-none"
          />
        </div>
        <div className="flex flex-wrap gap-2">
          {categories.map((cat) => (
            <button
              key={cat}
              type="button"
              onClick={() => setCategoryFilter(cat)}
              className={`px-3 py-1.5 rounded-full text-xs font-semibold transition ${
                categoryFilter === cat
                  ? 'bg-brand text-white'
                  : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
              }`}
            >
              {cat === 'ALL' ? 'Semua Kategori' : CATEGORY_LABELS[cat] || cat}
            </button>
          ))}
        </div>
      </div>

      {/* Inventory Grid */}
      {filtered.length === 0 ? (
        <div className="bg-white rounded-2xl p-10 text-center border border-slate-200/80 text-sm text-slate-500 flex flex-col items-center gap-2">
          <Boxes className="w-8 h-8 text-slate-300" />
          <p>Belum ada material di inventori.</p>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
          {filtered.map((item) => {
            const isNegative = item.stockKg < 0;
            const isEmpty = item.stockKg === 0;
            const isLow = item.stockKg > 0 && item.stockKg <= 100;
            const value = item.stockKg * item.pricePerKg;
            return (
              <div
                key={item.id}
                className="bg-white rounded-2xl p-5 border border-slate-200/80 shadow-sm flex flex-col justify-between gap-3"
              >
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <span className="inline-block text-[10px] font-bold px-2 py-0.5 rounded-full bg-slate-100 text-slate-600 mb-1.5">
                      {CATEGORY_LABELS[item.category] || item.category}
                    </span>
                    <h3 className="font-bold text-base text-slate-900">{item.name}</h3>
                  </div>
                  <div className="flex items-center gap-1">
                    {isNegative ? (
                      <span className="text-[11px] font-bold px-2.5 py-1 rounded-full bg-red-50 text-red-700">
                        Stok Minus
                      </span>
                    ) : isEmpty ? (
                      <span className="text-[11px] font-bold px-2.5 py-1 rounded-full bg-amber-50 text-amber-700">
                        Stok Kosong
                      </span>
                    ) : isLow ? (
                      <span className="inline-flex items-center gap-1 text-[11px] font-bold px-2.5 py-1 rounded-full bg-amber-50 text-amber-700">
                        <AlertTriangle className="w-3 h-3" /> Menipis
                      </span>
                    ) : (
                      <span className="text-[11px] font-bold px-2.5 py-1 rounded-full bg-emerald-50 text-emerald-700">
                        Stok OK
                      </span>
                    )}
                    <button
                      type="button"
                      onClick={() => openEdit(item)}
                      className="p-1.5 rounded-lg text-slate-400 hover:text-brand hover:bg-brand-soft"
                      title="Edit item"
                    >
                      <Pencil className="w-3.5 h-3.5" />
                    </button>
                    <button
                      type="button"
                      onClick={() => handleDeleteItem(item)}
                      className="p-1.5 rounded-lg text-slate-400 hover:text-red-600 hover:bg-red-50"
                      title="Hapus item"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  </div>
                </div>

                <div className="grid grid-cols-2 gap-3 pt-3 border-t border-slate-100 text-xs">
                  <div>
                    <p className="text-slate-500">Stok Tersedia</p>
                    <p
                      className={`text-lg font-extrabold ${
                        isNegative || isEmpty ? 'text-red-600' : 'text-slate-900'
                      }`}
                    >
                      {formatWeight(item.stockKg)}
                    </p>
                  </div>
                  <div className="text-right">
                    <p className="text-slate-500">Harga Acuan</p>
                    <p className="text-sm font-bold text-brand">{formatRupiah(item.pricePerKg)}/kg</p>
                    <p className={`text-[11px] mt-0.5 ${value < 0 ? 'text-red-500 font-semibold' : 'text-slate-400'}`}>
                      Nilai: {formatRupiah(value)}
                    </p>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {modalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-xl">
            <div className="flex items-center justify-between mb-4">
              <h3 className="font-bold text-lg text-slate-900">
                {editing ? 'Edit Item Inventori' : 'Tambah Item Inventori'}
              </h3>
              <button type="button" onClick={() => setModalOpen(false)} className="p-1 rounded-lg hover:bg-slate-100">
                <X className="w-5 h-5" />
              </button>
            </div>
            <form onSubmit={handleSaveItem} className="space-y-4">
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Nama Material</label>
                <input
                  type="text"
                  required
                  value={itemName}
                  onChange={(e) => setItemName(e.target.value)}
                  className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand outline-none"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Kategori</label>
                <select
                  value={itemCategory}
                  onChange={(e) => setItemCategory(e.target.value)}
                  className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-slate-300 bg-white focus:border-brand outline-none"
                >
                  {Object.entries(CATEGORY_LABELS).map(([k, lbl]) => (
                    <option key={k} value={k}>
                      {lbl}
                    </option>
                  ))}
                </select>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1">Stok (kg)</label>
                  <input
                    type="number"
                    step="0.01"
                    min="0"
                    value={itemStock}
                    onChange={(e) => setItemStock(e.target.value)}
                    className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand outline-none"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1">Harga/kg (Rp)</label>
                  <input
                    type="number"
                    min="0"
                    value={itemPrice}
                    onChange={(e) => setItemPrice(e.target.value)}
                    className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand outline-none"
                  />
                </div>
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Keterangan</label>
                <input
                  type="text"
                  value={itemDesc}
                  onChange={(e) => setItemDesc(e.target.value)}
                  placeholder="Opsional"
                  className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand outline-none"
                />
              </div>
              <div className="flex gap-2.5 pt-2">
                <button
                  type="button"
                  onClick={() => setModalOpen(false)}
                  className="flex-1 py-2.5 rounded-xl border border-slate-300 text-sm font-semibold text-slate-700"
                >
                  Batal
                </button>
                <button
                  type="submit"
                  disabled={saving}
                  className="flex-1 py-2.5 rounded-xl bg-brand text-white text-sm font-bold disabled:opacity-60"
                >
                  {saving ? 'Menyimpan...' : 'Simpan'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
    <PrintableReport
      kind="STOCK"
      businessName={profile?.businessName || 'RESAREAN LOGAM'}
      businessPhone={profile?.whatsappNumber || ''}
      periodLabel=""
      transactions={[]}
      inventoryRows={inventoryRows}
      supplierMap={new Map()}
      materialMap={new Map()}
    />
    </>
  );
};
