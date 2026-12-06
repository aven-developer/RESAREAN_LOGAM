import React, { useMemo, useState } from 'react';
import { Plus, Search, Users, Phone, MapPin, Pencil, Trash2, X, ReceiptText } from 'lucide-react';
import { useScrapData } from '../context/DataContext';
import { Supplier, TransactionWithItems } from '../types/models';
import { formatDateTime, formatRupiah, formatWeight } from '../utils/format';
import { ReceiptModal } from '../components/ReceiptModal';

type SortKey = 'NAME' | 'TRANSACTIONS' | 'VALUE';

export const SuppliersPage: React.FC = () => {
  const { suppliers, transactions, saveSupplier, deleteSupplier } = useScrapData();
  const [query, setQuery] = useState('');
  const [sortBy, setSortBy] = useState<SortKey>('NAME');

  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<Supplier | null>(null);
  const [name, setName] = useState('');
  const [phone, setPhone] = useState('');
  const [address, setAddress] = useState('');
  const [saving, setSaving] = useState(false);

  const [detailSupplier, setDetailSupplier] = useState<Supplier | null>(null);
  const [selectedReceipt, setSelectedReceipt] = useState<TransactionWithItems | null>(null);
  const [onlyEmptyFilter, setOnlyEmptyFilter] = useState(false);

  const emptySupplierCount = useMemo(
    () => suppliers.filter((s) => s.totalTransactions === 0).length,
    [suppliers]
  );

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    const list = suppliers.filter((s) => {
      if (onlyEmptyFilter && s.totalTransactions > 0) return false;
      return (
        !q ||
        s.name.toLowerCase().includes(q) ||
        s.phone.toLowerCase().includes(q) ||
        s.address.toLowerCase().includes(q)
      );
    });
    return [...list].sort((a, b) => {
      if (sortBy === 'TRANSACTIONS') return b.totalTransactions - a.totalTransactions;
      if (sortBy === 'VALUE') return b.totalValue - a.totalValue;
      return a.name.localeCompare(b.name, 'id');
    });
  }, [suppliers, query, sortBy, onlyEmptyFilter]);

  const detailTransactions = useMemo(() => {
    if (!detailSupplier) return [];
    return transactions.filter((t) => t.transaction.supplierId === detailSupplier.id);
  }, [detailSupplier, transactions]);

  const openCreate = () => {
    setEditing(null);
    setName('');
    setPhone('');
    setAddress('');
    setModalOpen(true);
  };

  const openEdit = (s: Supplier, e: React.MouseEvent) => {
    e.stopPropagation();
    setEditing(s);
    setName(s.name);
    setPhone(s.phone);
    setAddress(s.address);
    setModalOpen(true);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;
    setSaving(true);
    try {
      await saveSupplier({ id: editing?.id, name, phone, address });
      setModalOpen(false);
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async (s: Supplier, e: React.MouseEvent) => {
    e.stopPropagation();
    const ok = window.confirm(`Hapus pemasok "${s.name}"?`);
    if (!ok) return;
    await deleteSupplier(s.id);
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h2 className="text-xl sm:text-2xl font-extrabold text-slate-900">Kelola Pemasok &amp; Pabrik</h2>
          <p className="text-sm text-slate-500">Daftar pemasok barang masuk dan pabrik tujuan penjualan.</p>
        </div>
        <button
          type="button"
          onClick={openCreate}
          className="px-4 py-2.5 rounded-xl bg-brand hover:bg-brand-light text-white text-sm font-bold inline-flex items-center gap-2 self-start sm:self-auto"
        >
          <Plus className="w-4 h-4" />
          <span>Tambah Pemasok</span>
        </button>
      </div>

      {/* Search & Sort */}
      <div className="bg-white rounded-2xl p-4 border border-slate-200/80 shadow-sm flex flex-col md:flex-row gap-3">
        <div className="relative flex-1">
          <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Cari nama pemasok, nomor HP, atau alamat..."
            className="w-full pl-10 pr-4 py-2 text-sm rounded-xl border border-slate-300 focus:border-brand outline-none"
          />
        </div>
        <div className="flex flex-wrap gap-2">
          {(
            [
              { id: 'NAME', label: 'Nama A-Z' },
              { id: 'TRANSACTIONS', label: 'Transaksi Terbanyak' },
              { id: 'VALUE', label: 'Nilai Terbesar' },
            ] as const
          ).map((s) => (
            <button
              key={s.id}
              type="button"
              onClick={() => setSortBy(s.id)}
              className={`px-3 py-2 rounded-xl text-xs font-semibold transition ${
                sortBy === s.id
                  ? 'bg-brand text-white'
                  : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
              }`}
            >
              {s.label}
            </button>
          ))}
          <button
            type="button"
            onClick={() => setOnlyEmptyFilter((v) => !v)}
            className={`px-3 py-2 rounded-xl text-xs font-semibold transition ${
              onlyEmptyFilter
                ? 'bg-amber-600 text-white'
                : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
            }`}
          >
            Tanpa Transaksi ({emptySupplierCount})
          </button>
        </div>
      </div>

      {filtered.length === 0 ? (
        <div className="bg-white rounded-2xl p-10 text-center border border-slate-200/80 text-sm text-slate-500 flex flex-col items-center gap-2">
          <Users className="w-8 h-8 text-slate-300" />
          <p>Belum ada data pemasok / pabrik.</p>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
          {filtered.map((sup) => (
            <div
              key={sup.id}
              onClick={() => setDetailSupplier(sup)}
              className="bg-white rounded-2xl p-5 border border-slate-200/80 shadow-sm hover:border-brand/50 cursor-pointer transition flex flex-col justify-between gap-4"
            >
              <div>
                <div className="flex items-start justify-between gap-2">
                  <div className="flex items-center gap-3 min-w-0">
                    <div className="w-10 h-10 rounded-full bg-brand-soft text-brand font-extrabold flex items-center justify-center shrink-0">
                      {sup.name.charAt(0).toUpperCase() || 'P'}
                    </div>
                    <div className="min-w-0">
                      <h3 className="font-bold text-slate-900 truncate">{sup.name}</h3>
                      <p className="text-xs text-slate-500">{sup.totalTransactions} transaksi</p>
                    </div>
                  </div>
                  <div className="flex items-center gap-1 shrink-0">
                    <button
                      type="button"
                      onClick={(e) => openEdit(sup, e)}
                      className="p-1.5 rounded-lg text-slate-400 hover:text-brand hover:bg-brand-soft"
                    >
                      <Pencil className="w-4 h-4" />
                    </button>
                    <button
                      type="button"
                      onClick={(e) => handleDelete(sup, e)}
                      className="p-1.5 rounded-lg text-slate-400 hover:text-red-600 hover:bg-red-50"
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                </div>

                <div className="mt-3 space-y-1 text-xs text-slate-500">
                  {sup.phone && (
                    <p className="flex items-center gap-1.5">
                      <Phone className="w-3.5 h-3.5 text-slate-400" /> {sup.phone}
                    </p>
                  )}
                  {sup.address && (
                    <p className="flex items-center gap-1.5 truncate">
                      <MapPin className="w-3.5 h-3.5 text-slate-400 shrink-0" /> {sup.address}
                    </p>
                  )}
                </div>
              </div>

              <div className="pt-3 border-t border-slate-100 flex items-center justify-between text-xs">
                <span className="text-slate-500">Total Nilai</span>
                <span className="font-extrabold text-brand text-sm">{formatRupiah(sup.totalValue)}</span>
              </div>
            </div>
          ))}
        </div>
      )}

      {/* Add/Edit Modal */}
      {modalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-xl">
            <div className="flex items-center justify-between mb-4">
              <h3 className="font-bold text-lg text-slate-900">
                {editing ? 'Edit Pemasok' : 'Tambah Pemasok / Pabrik'}
              </h3>
              <button type="button" onClick={() => setModalOpen(false)} className="p-1 rounded-lg hover:bg-slate-100">
                <X className="w-5 h-5" />
              </button>
            </div>
            <form onSubmit={handleSave} className="space-y-4">
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Nama Pemasok / Pabrik</label>
                <input
                  type="text"
                  required
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  placeholder="Contoh: PT Baja Jaya / Pak Andi"
                  className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand outline-none"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Nomor HP / WhatsApp</label>
                <input
                  type="tel"
                  value={phone}
                  onChange={(e) => setPhone(e.target.value)}
                  placeholder="08xxxxxxxxxx"
                  className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand outline-none"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Alamat</label>
                <textarea
                  rows={2}
                  value={address}
                  onChange={(e) => setAddress(e.target.value)}
                  placeholder="Alamat lengkap (opsional)"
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

      {/* Supplier Detail History Modal */}
      {detailSupplier && (
        <div className="fixed inset-0 z-40 flex items-center justify-center bg-slate-900/60 p-4">
          <div className="bg-white rounded-2xl max-w-lg w-full max-h-[85vh] flex flex-col overflow-hidden shadow-xl">
            <div className="px-5 py-4 bg-brand text-white flex items-center justify-between">
              <div>
                <h3 className="font-bold text-base">{detailSupplier.name}</h3>
                <p className="text-xs text-emerald-100/80">
                  {detailTransactions.length} transaksi tercatat • Total {formatRupiah(detailSupplier.totalValue)}
                </p>
              </div>
              <button
                type="button"
                onClick={() => setDetailSupplier(null)}
                className="p-1.5 rounded-lg hover:bg-white/15"
              >
                <X className="w-5 h-5" />
              </button>
            </div>
            <div className="flex-1 overflow-y-auto divide-y divide-slate-100 p-2">
              {detailTransactions.length === 0 ? (
                <div className="p-8 text-center text-sm text-slate-400 flex flex-col items-center gap-2">
                  <ReceiptText className="w-7 h-7 text-slate-300" />
                  <p>Belum ada riwayat transaksi untuk pemasok ini.</p>
                </div>
              ) : (
                detailTransactions.map((twi) => (
                  <button
                    key={twi.transaction.id}
                    type="button"
                    onClick={() => setSelectedReceipt(twi)}
                    className="w-full px-4 py-3 flex items-center justify-between text-left hover:bg-slate-50 rounded-xl"
                  >
                    <div>
                      <p className="font-semibold text-sm text-slate-900">{twi.transaction.receiptNumber}</p>
                      <p className="text-xs text-slate-500">
                        {twi.transaction.type === 'SALE' ? 'Penjualan' : 'Pembelian'} •{' '}
                        {formatWeight(twi.transaction.totalWeight)} • {formatDateTime(twi.transaction.date)}
                      </p>
                    </div>
                    <span className="font-bold text-sm text-brand">
                      {formatRupiah(twi.transaction.totalPrice)}
                    </span>
                  </button>
                ))
              )}
            </div>
          </div>
        </div>
      )}

      <ReceiptModal txWithItems={selectedReceipt} onClose={() => setSelectedReceipt(null)} />
    </div>
  );
};
