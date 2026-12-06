import React, { useMemo, useState } from 'react';
import {
  Plus,
  Search,
  Pencil,
  Trash2,
  Tag,
  X,
  AlertCircle,
  Sparkles,
  RotateCcw,
  Download,
  TrendingUp,
} from 'lucide-react';
import { useScrapData } from '../context/DataContext';
import { useAuth } from '../context/AuthContext';
import { MaterialPrice } from '../types/models';
import { formatDateTime, formatRupiah } from '../utils/format';

export const PricesPage: React.FC = () => {
  const { firebaseUser } = useAuth();
  const {
    activeMaterials,
    inactiveMaterials,
    missingInventoryMaterials,
    transactions,
    syncLoading,
    syncError,
    saveMaterial,
    deleteMaterial,
    seedDefaultMaterials,
    importMaterialsFromInventory,
  } = useScrapData();

  const [tab, setTab] = useState<'ACTIVE' | 'INACTIVE'>('ACTIVE');
  const [historyMaterial, setHistoryMaterial] = useState<MaterialPrice | null>(null);
  const [query, setQuery] = useState('');
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<MaterialPrice | null>(null);
  const [name, setName] = useState('');
  const [unit, setUnit] = useState('KG');
  const [price, setPrice] = useState('');
  const [saving, setSaving] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const sourceList = tab === 'ACTIVE' ? activeMaterials : inactiveMaterials;

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return sourceList;
    return sourceList.filter((m) => m.name.toLowerCase().includes(q));
  }, [sourceList, query]);

  const historyStats = useMemo(() => {
    if (!historyMaterial) return null;
    const points: { date: number; price: number; type: string; receipt: string }[] = [];
    for (const twi of transactions) {
      for (const item of twi.items) {
        if (item.materialId === historyMaterial.id) {
          points.push({
            date: twi.transaction.date,
            price: item.pricePerKg,
            type: twi.transaction.type,
            receipt: twi.transaction.receiptNumber,
          });
        }
      }
    }
    points.sort((a, b) => b.date - a.date);
    const prices = points.length > 0 ? points.map((p) => p.price) : [historyMaterial.currentPrice];
    const highest = Math.max(...prices);
    const lowest = Math.min(...prices);
    const avg = Math.round(prices.reduce((s, p) => s + p, 0) / prices.length);
    return { points, highest, lowest, avg };
  }, [historyMaterial, transactions]);

  const openCreate = () => {
    setEditing(null);
    setName('');
    setUnit('KG');
    setPrice('');
    setErrorMsg(null);
    setModalOpen(true);
  };

  const openEdit = (mat: MaterialPrice) => {
    setEditing(mat);
    setName(mat.name);
    setUnit(mat.unit || 'KG');
    setPrice(String(mat.currentPrice));
    setErrorMsg(null);
    setModalOpen(true);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    const numericPrice = Number(price);
    if (!name.trim() || !Number.isFinite(numericPrice) || numericPrice <= 0) {
      setErrorMsg('Nama material dan harga (> 0) wajib diisi.');
      return;
    }
    setSaving(true);
    setErrorMsg(null);
    try {
      await saveMaterial({
        id: editing?.id,
        name: name.trim(),
        unit: unit.trim() || 'KG',
        currentPrice: numericPrice,
        isActive: true,
      });
      setModalOpen(false);
      setNotice(editing ? `Harga "${name.trim()}" diperbarui.` : `Material "${name.trim()}" ditambahkan.`);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Gagal menyimpan material ke Cloud.');
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async (mat: MaterialPrice) => {
    const ok = window.confirm(`Hapus / nonaktifkan material "${mat.name}"?`);
    if (!ok) return;
    setErrorMsg(null);
    try {
      const mode = await deleteMaterial(mat);
      setNotice(
        mode === 'soft'
          ? `Material "${mat.name}" disembunyikan karena sudah memiliki histori transaksi.`
          : `Material "${mat.name}" berhasil dihapus.`
      );
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Gagal menghapus material.');
    }
  };

  const handleReactivate = async (mat: MaterialPrice) => {
    setErrorMsg(null);
    try {
      await saveMaterial({
        id: mat.id,
        name: mat.name,
        unit: mat.unit || 'KG',
        currentPrice: mat.currentPrice,
        isActive: true,
      });
      setNotice(`Material "${mat.name}" diaktifkan kembali ke daftar harga.`);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Gagal mengaktifkan material.');
    }
  };

  const handleSeedDefaults = async () => {
    setSaving(true);
    setErrorMsg(null);
    try {
      const added = await seedDefaultMaterials();
      setNotice(
        added > 0
          ? `${added} material standar (Besi Super, Besi Campur, Kuningan, Tembaga, Aluminium) berhasil ditambahkan & disinkronkan.`
          : 'Semua material standar sudah ada di daftar.'
      );
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Gagal memuat material standar.');
    } finally {
      setSaving(false);
    }
  };

  const handleImportFromInventory = async () => {
    setSaving(true);
    setErrorMsg(null);
    try {
      const added = await importMaterialsFromInventory();
      setNotice(`${added} material dari inventori berhasil dimasukkan ke Daftar Harga Material.`);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Gagal mengimpor material dari inventori.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h2 className="text-xl sm:text-2xl font-extrabold text-slate-900">Daftar Harga Material</h2>
          <p className="text-sm text-slate-500">
            Perubahan harga di web langsung tersinkron ke seluruh perangkat Android.
          </p>
        </div>
        <div className="flex flex-wrap gap-2 self-start sm:self-auto">
          {activeMaterials.length < 5 && (
            <button
              type="button"
              disabled={saving}
              onClick={handleSeedDefaults}
              className="px-3.5 py-2.5 rounded-xl border border-brand text-brand hover:bg-brand-soft text-xs sm:text-sm font-bold inline-flex items-center gap-1.5 disabled:opacity-60"
            >
              <Sparkles className="w-4 h-4" />
              <span>Muat Material Standar</span>
            </button>
          )}
          <button
            type="button"
            onClick={openCreate}
            className="px-4 py-2.5 rounded-xl bg-brand hover:bg-brand-light text-white text-xs sm:text-sm font-bold inline-flex items-center gap-2"
          >
            <Plus className="w-4 h-4" />
            <span>Tambah Material</span>
          </button>
        </div>
      </div>

      {(syncError || errorMsg) && (
        <div className="rounded-xl bg-red-50 border border-red-200 px-4 py-3 text-sm text-red-800 flex items-start gap-2.5">
          <AlertCircle className="w-5 h-5 text-red-600 shrink-0 mt-0.5" />
          <div className="space-y-1">
            <p className="font-bold">Terjadi kendala sinkronisasi Cloud</p>
            <p>{errorMsg || syncError}</p>
            <p className="text-xs text-red-600">UID Akun: {firebaseUser?.uid || '-'}</p>
          </div>
        </div>
      )}

      {missingInventoryMaterials.length > 0 && (
        <div className="rounded-xl bg-amber-50 border border-amber-200 px-4 py-3 text-sm text-amber-900 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <p className="font-bold">
              Ditemukan {missingInventoryMaterials.length} material di Inventori yang belum masuk Daftar Harga
            </p>
            <p className="text-xs text-amber-800 mt-0.5">
              {missingInventoryMaterials.map((m) => m.name).join(', ')}
            </p>
          </div>
          <button
            type="button"
            disabled={saving}
            onClick={handleImportFromInventory}
            className="px-3.5 py-2 rounded-xl bg-amber-600 hover:bg-amber-700 text-white text-xs font-bold inline-flex items-center gap-1.5 shrink-0"
          >
            <Download className="w-4 h-4" />
            <span>Impor ke Daftar Harga</span>
          </button>
        </div>
      )}

      {notice && (
        <div className="rounded-xl bg-emerald-50 border border-emerald-200 px-4 py-3 text-sm text-emerald-800 flex items-center justify-between">
          <span>{notice}</span>
          <button type="button" onClick={() => setNotice(null)} className="text-emerald-700 font-bold">
            ×
          </button>
        </div>
      )}

      {/* Search & Active/Archive Tabs */}
      <div className="bg-white rounded-2xl p-4 border border-slate-200/80 shadow-sm flex flex-col sm:flex-row gap-3">
        <div className="relative flex-1">
          <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Cari nama material (contoh: Tembaga, Besi Super)..."
            className="w-full pl-10 pr-4 py-2 text-sm rounded-xl border border-slate-300 focus:border-brand outline-none"
          />
        </div>
        <div className="flex gap-2">
          <button
            type="button"
            onClick={() => setTab('ACTIVE')}
            className={`px-3.5 py-2 rounded-xl text-xs font-semibold transition ${
              tab === 'ACTIVE' ? 'bg-brand text-white' : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
            }`}
          >
            Aktif ({activeMaterials.length})
          </button>
          <button
            type="button"
            onClick={() => setTab('INACTIVE')}
            className={`px-3.5 py-2 rounded-xl text-xs font-semibold transition ${
              tab === 'INACTIVE' ? 'bg-brand text-white' : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
            }`}
          >
            Arsip / Custom ({inactiveMaterials.length})
          </button>
        </div>
      </div>

      {syncLoading && filtered.length === 0 ? (
        <div className="bg-white rounded-2xl p-10 text-center border border-slate-200/80 text-sm text-slate-500">
          Memuat daftar harga material dari Cloud...
        </div>
      ) : filtered.length === 0 ? (
        <div className="bg-white rounded-2xl p-8 sm:p-10 text-center border border-slate-200/80 text-sm text-slate-500 flex flex-col items-center gap-3">
          <Tag className="w-8 h-8 text-slate-300" />
          <div className="max-w-md space-y-1">
            <p className="font-semibold text-slate-700">
              {tab === 'ACTIVE'
                ? 'Belum ada material aktif di Cloud untuk akun ini.'
                : 'Tidak ada material di arsip.'}
            </p>
            {tab === 'ACTIVE' && (
              <p className="text-xs text-slate-500">
                Jika Anda baru menambahkan material di Android, buka menu <strong>Profil → Backup &amp; Sinkronisasi</strong> di HP Android lalu tekan <strong>Sinkronkan Sekarang</strong>, atau klik <strong>Muat Material Standar</strong> di sini.
              </p>
            )}
          </div>
        </div>
      ) : (
        <div className="bg-white rounded-2xl border border-slate-200/80 shadow-sm overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="bg-slate-50 text-xs font-bold text-slate-500 uppercase border-b border-slate-200">
                  <th className="py-3.5 px-5">Nama Material</th>
                  <th className="py-3.5 px-4">Satuan</th>
                  <th className="py-3.5 px-4">Harga / Satuan</th>
                  <th className="py-3.5 px-4 hidden sm:table-cell">Diperbarui</th>
                  <th className="py-3.5 px-5 text-right">Aksi</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 text-sm">
                {filtered.map((mat) => (
                  <tr key={mat.id} className="hover:bg-slate-50/80">
                    <td className="py-3.5 px-5 font-bold text-slate-900">{mat.name}</td>
                    <td className="py-3.5 px-4 text-slate-500">{mat.unit}</td>
                    <td className="py-3.5 px-4 font-extrabold text-brand">{formatRupiah(mat.currentPrice)}</td>
                    <td className="py-3.5 px-4 text-xs text-slate-400 hidden sm:table-cell">
                      {formatDateTime(mat.updatedAt)}
                    </td>
                    <td className="py-3.5 px-5 text-right">
                      <div className="inline-flex items-center gap-1.5">
                        {tab === 'INACTIVE' ? (
                          <button
                            type="button"
                            onClick={() => handleReactivate(mat)}
                            className="px-3 py-1.5 rounded-lg bg-emerald-50 border border-emerald-200 text-xs font-semibold text-emerald-700 hover:bg-emerald-100 inline-flex items-center gap-1"
                          >
                            <RotateCcw className="w-3.5 h-3.5" />
                            <span>Aktifkan</span>
                          </button>
                        ) : (
                          <>
                            <button
                              type="button"
                              onClick={() => setHistoryMaterial(mat)}
                              className="px-2.5 py-1.5 rounded-lg border border-slate-200 text-xs font-semibold text-slate-600 hover:bg-slate-100 inline-flex items-center gap-1"
                              title="Lihat Riwayat Harga"
                            >
                              <TrendingUp className="w-3.5 h-3.5" />
                              <span className="hidden md:inline">Riwayat</span>
                            </button>
                            <button
                              type="button"
                              onClick={() => openEdit(mat)}
                              className="px-3 py-1.5 rounded-lg border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-100 inline-flex items-center gap-1"
                            >
                              <Pencil className="w-3.5 h-3.5" />
                              <span>Edit</span>
                            </button>
                            <button
                              type="button"
                              onClick={() => handleDelete(mat)}
                              className="p-1.5 rounded-lg text-slate-400 hover:text-red-600 hover:bg-red-50"
                              title="Hapus"
                            >
                              <Trash2 className="w-4 h-4" />
                            </button>
                          </>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {historyMaterial && historyStats && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4">
          <div className="bg-white rounded-2xl max-w-lg w-full p-6 shadow-xl space-y-4 max-h-[85vh] flex flex-col">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="font-bold text-lg text-slate-900">Riwayat Harga: {historyMaterial.name}</h3>
                <p className="text-xs text-slate-500">Harga saat ini: {formatRupiah(historyMaterial.currentPrice)}/{historyMaterial.unit}</p>
              </div>
              <button type="button" onClick={() => setHistoryMaterial(null)} className="p-1 rounded-lg hover:bg-slate-100">
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="grid grid-cols-3 gap-2.5 text-center">
              <div className="bg-emerald-50 rounded-xl p-3">
                <p className="text-[11px] text-emerald-700 font-semibold">Tertinggi</p>
                <p className="font-extrabold text-sm text-emerald-900 mt-0.5">{formatRupiah(historyStats.highest)}</p>
              </div>
              <div className="bg-amber-50 rounded-xl p-3">
                <p className="text-[11px] text-amber-700 font-semibold">Terendah</p>
                <p className="font-extrabold text-sm text-amber-900 mt-0.5">{formatRupiah(historyStats.lowest)}</p>
              </div>
              <div className="bg-slate-100 rounded-xl p-3">
                <p className="text-[11px] text-slate-600 font-semibold">Rata-rata</p>
                <p className="font-extrabold text-sm text-slate-900 mt-0.5">{formatRupiah(historyStats.avg)}</p>
              </div>
            </div>

            <div className="flex-1 overflow-y-auto divide-y divide-slate-100 border border-slate-100 rounded-xl">
              {historyStats.points.length === 0 ? (
                <p className="p-6 text-center text-xs text-slate-400">
                  Belum ada histori transaksi untuk material ini. Harga acuan terakhir: {formatRupiah(historyMaterial.currentPrice)}.
                </p>
              ) : (
                historyStats.points.map((pt, idx) => (
                  <div key={`${pt.receipt}-${idx}`} className="px-4 py-2.5 flex items-center justify-between text-xs">
                    <div>
                      <p className="font-semibold text-slate-800">
                        {pt.type === 'SALE' ? 'Penjualan Pabrik' : 'Pembelian'} ({pt.receipt})
                      </p>
                      <p className="text-slate-400">{formatDateTime(pt.date)}</p>
                    </div>
                    <span className="font-bold text-brand">{formatRupiah(pt.price)}/kg</span>
                  </div>
                ))
              )}
            </div>
          </div>
        </div>
      )}

      {modalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-xl">
            <div className="flex items-center justify-between mb-4">
              <h3 className="font-bold text-lg text-slate-900">
                {editing ? 'Edit Material' : 'Tambah Material Baru'}
              </h3>
              <button type="button" onClick={() => setModalOpen(false)} className="p-1 rounded-lg hover:bg-slate-100">
                <X className="w-5 h-5" />
              </button>
            </div>
            <form onSubmit={handleSave} className="space-y-4">
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Nama Material</label>
                <input
                  type="text"
                  required
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  placeholder="Contoh: Besi Super, Tembaga Kupas"
                  className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand outline-none"
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1">Harga (Rp)</label>
                  <input
                    type="number"
                    required
                    min="1"
                    value={price}
                    onChange={(e) => setPrice(e.target.value)}
                    placeholder="5500"
                    className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand outline-none"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1">Satuan</label>
                  <input
                    type="text"
                    value={unit}
                    onChange={(e) => setUnit(e.target.value)}
                    placeholder="KG"
                    className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand outline-none"
                  />
                </div>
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
  );
};
