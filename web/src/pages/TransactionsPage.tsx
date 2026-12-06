import React, { useMemo, useState } from 'react';
import {
  Search,
  Trash2,
  ReceiptText,
  ArrowUpDown,
  RefreshCw,
} from 'lucide-react';
import { TransactionWithItems } from '../types/models';
import { useScrapData } from '../context/DataContext';
import { useAuth } from '../context/AuthContext';
import { formatDateTime, formatRupiah, formatWeight } from '../utils/format';
import { ReceiptModal } from '../components/ReceiptModal';

type SortOrder = 'TERBARU' | 'TERLAMA' | 'TERBESAR' | 'TERKECIL';

export const TransactionsPage: React.FC = () => {
  const { profile } = useAuth();
  const { transactions, suppliers, materials, deleteTransaction, syncLoading, refreshFromServer } = useScrapData();
  const [query, setQuery] = useState('');
  const [typeFilter, setTypeFilter] = useState<'ALL' | 'PURCHASE' | 'SALE'>('ALL');
  const [paymentFilter, setPaymentFilter] = useState<'ALL' | 'TUNAI' | 'TRANSFER'>('ALL');
  const [sortOrder, setSortOrder] = useState<SortOrder>('TERBARU');
  const [selectedReceipt, setSelectedReceipt] = useState<TransactionWithItems | null>(null);
  const [deletingId, setDeletingId] = useState<string | null>(null);

  const supplierMap = useMemo(() => new Map(suppliers.map((s) => [s.id, s.name])), [suppliers]);
  const materialMap = useMemo(() => new Map(materials.map((m) => [m.id, m.name])), [materials]);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    const list = transactions.filter((twi) => {
      if (typeFilter !== 'ALL' && twi.transaction.type !== typeFilter) return false;
      if (
        paymentFilter !== 'ALL' &&
        twi.transaction.paymentMethod.trim().toUpperCase() !== paymentFilter
      ) {
        return false;
      }
      if (!q) return true;
      const supplierName = (supplierMap.get(twi.transaction.supplierId) || 'Pemasok').toLowerCase();
      const receipt = twi.transaction.receiptNumber.toLowerCase();
      const itemNames = twi.items
        .map((i) => (materialMap.get(i.materialId) || '').toLowerCase())
        .join(' ');
      return supplierName.includes(q) || receipt.includes(q) || itemNames.includes(q);
    });

    return [...list].sort((a, b) => {
      if (sortOrder === 'TERLAMA') return a.transaction.date - b.transaction.date;
      if (sortOrder === 'TERBESAR') return b.transaction.totalPrice - a.transaction.totalPrice;
      if (sortOrder === 'TERKECIL') return a.transaction.totalPrice - b.transaction.totalPrice;
      return b.transaction.date - a.transaction.date;
    });
  }, [transactions, typeFilter, paymentFilter, sortOrder, query, supplierMap, materialMap]);

  const handleDelete = async (twi: TransactionWithItems, e: React.MouseEvent) => {
    e.stopPropagation();
    const ok = window.confirm(
      `Hapus transaksi ${twi.transaction.receiptNumber}? Stok gudang dan statistik pemasok akan diperbarui otomatis.`
    );
    if (!ok) return;
    setDeletingId(twi.transaction.id);
    try {
      await deleteTransaction(twi);
    } finally {
      setDeletingId(null);
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h2 className="text-xl sm:text-2xl font-extrabold text-slate-900">Aktivitas Transaksi</h2>
          <p className="text-sm text-slate-500">
            Riwayat pembelian dan penjualan ke pabrik (UID: <span className="font-mono">{profile?.uid?.slice(0, 8) || '-'}...</span>).
          </p>
        </div>
        <div className="flex items-center gap-2 self-start sm:self-auto">
          <button
            type="button"
            disabled={syncLoading}
            onClick={() => refreshFromServer().catch(() => {})}
            className="px-3 py-1.5 rounded-full bg-brand text-white text-xs font-semibold inline-flex items-center gap-1.5 hover:bg-brand-light disabled:opacity-60"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${syncLoading ? 'animate-spin' : ''}`} />
            <span>Sinkronkan Server</span>
          </button>
          <span className="text-xs font-semibold px-3 py-1.5 rounded-full bg-white border border-slate-200 text-slate-600">
            {filtered.length} transaksi
          </span>
        </div>
      </div>

      {/* Filters & Sort (match Android TransactionFragment) */}
      <div className="bg-white rounded-2xl p-4 border border-slate-200/80 shadow-sm space-y-3">
        <div className="flex flex-col md:flex-row gap-3">
          <div className="relative flex-1">
            <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
            <input
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Cari nomor struk, nama pemasok/pabrik, atau material..."
              className="w-full pl-10 pr-4 py-2 text-sm rounded-xl border border-slate-300 focus:border-brand outline-none"
            />
          </div>

          <div className="flex items-center gap-2">
            <ArrowUpDown className="w-4 h-4 text-slate-400 shrink-0" />
            <select
              value={sortOrder}
              onChange={(e) => setSortOrder(e.target.value as SortOrder)}
              className="px-3 py-2 text-xs sm:text-sm font-semibold rounded-xl border border-slate-300 bg-white outline-none focus:border-brand"
            >
              <option value="TERBARU">Terbaru</option>
              <option value="TERLAMA">Terlama</option>
              <option value="TERBESAR">Nilai Terbesar</option>
              <option value="TERKECIL">Nilai Terkecil</option>
            </select>
          </div>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2 pt-1">
          <div className="flex flex-wrap gap-1.5">
            {(
              [
                { id: 'ALL', label: 'Semua Tipe' },
                { id: 'PURCHASE', label: 'Pembelian' },
                { id: 'SALE', label: 'Jual Pabrik' },
              ] as const
            ).map((tab) => (
              <button
                key={tab.id}
                type="button"
                onClick={() => setTypeFilter(tab.id)}
                className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition ${
                  typeFilter === tab.id
                    ? 'bg-brand text-white'
                    : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
                }`}
              >
                {tab.label}
              </button>
            ))}
          </div>

          <div className="flex flex-wrap gap-1.5">
            {(
              [
                { id: 'ALL', label: 'Semua Bayar' },
                { id: 'TUNAI', label: 'Tunai' },
                { id: 'TRANSFER', label: 'Transfer' },
              ] as const
            ).map((pm) => (
              <button
                key={pm.id}
                type="button"
                onClick={() => setPaymentFilter(pm.id)}
                className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition ${
                  paymentFilter === pm.id
                    ? 'bg-accent text-slate-950'
                    : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
                }`}
              >
                {pm.label}
              </button>
            ))}
          </div>
        </div>
      </div>

      {/* List */}
      <div className="bg-white rounded-2xl border border-slate-200/80 shadow-sm overflow-hidden">
        {syncLoading && filtered.length === 0 ? (
          <div className="p-10 text-center text-sm text-slate-500">
            Memuat riwayat transaksi dari Cloud...
          </div>
        ) : filtered.length === 0 ? (
          <div className="p-10 text-center text-sm text-slate-500 flex flex-col items-center gap-2">
            <ReceiptText className="w-8 h-8 text-slate-300" />
            <p className="font-semibold text-slate-700">Belum ada transaksi yang tercatat di Cloud.</p>
            <p className="text-xs text-slate-500 max-w-md">
              Jika transaksi sudah ada di HP Android Anda, buka <strong>Profil → Backup &amp; Sinkronisasi → Sinkronkan Sekarang</strong> di Android agar terunggah ke akun ini.
            </p>
          </div>
        ) : (
          <div className="divide-y divide-slate-100">
            {filtered.map((twi) => {
              const isSale = twi.transaction.type === 'SALE';
              const sName = supplierMap.get(twi.transaction.supplierId) || 'Tidak Diketahui';
              const initials =
                sName
                  .trim()
                  .split(/\s+/)
                  .filter(Boolean)
                  .slice(0, 2)
                  .map((w) => w.charAt(0).toUpperCase())
                  .join('') || '?';

              return (
                <div
                  key={twi.transaction.id}
                  onClick={() => setSelectedReceipt(twi)}
                  className="px-4 sm:px-5 py-4 flex items-center justify-between gap-3 hover:bg-slate-50 cursor-pointer transition"
                >
                  <div className="flex items-start sm:items-center gap-3 min-w-0">
                    <div
                      className={`w-10 h-10 rounded-full flex items-center justify-center shrink-0 font-bold text-xs ${
                        isSale ? 'bg-emerald-100 text-emerald-800' : 'bg-amber-100 text-amber-800'
                      }`}
                    >
                      {initials}
                    </div>
                    <div className="min-w-0">
                      <div className="flex flex-wrap items-center gap-2">
                        <p className="font-bold text-sm text-slate-900 truncate">{sName}</p>
                        <span
                          className={`text-[10px] font-bold px-2 py-0.5 rounded-full ${
                            isSale ? 'bg-emerald-100 text-emerald-800' : 'bg-amber-100 text-amber-800'
                          }`}
                        >
                          {isSale ? 'JUAL PABRIK' : 'BELI'}
                        </span>
                      </div>
                      <p className="text-xs text-slate-500 truncate mt-0.5">
                        {twi.transaction.receiptNumber} • {twi.items.length} item •{' '}
                        {formatWeight(twi.transaction.totalWeight)}
                      </p>
                      <p className="text-[11px] text-slate-400 mt-0.5">
                        {formatDateTime(twi.transaction.date)} • {twi.transaction.paymentMethod}
                      </p>
                    </div>
                  </div>

                  <div className="flex items-center gap-2 sm:gap-3 shrink-0">
                    <div className="text-right">
                      <p className={`font-extrabold text-sm sm:text-base ${isSale ? 'text-emerald-700' : 'text-slate-900'}`}>
                        {formatRupiah(twi.transaction.totalPrice)}
                      </p>
                      <p className="text-[11px] text-brand font-semibold">Lihat Struk</p>
                    </div>
                    <button
                      type="button"
                      disabled={deletingId === twi.transaction.id}
                      onClick={(e) => handleDelete(twi, e)}
                      className="p-2 rounded-xl text-slate-400 hover:text-red-600 hover:bg-red-50 transition"
                      title="Hapus transaksi"
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>

      <ReceiptModal txWithItems={selectedReceipt} onClose={() => setSelectedReceipt(null)} />
    </div>
  );
};
