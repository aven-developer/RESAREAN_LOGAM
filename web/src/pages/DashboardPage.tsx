import React, { useMemo, useState } from 'react';
import {
  TrendingUp,
  TrendingDown,
  Boxes,
  PlusCircle,
  AlertTriangle,
  ArrowUpRight,
  ArrowDownLeft,
  Tag,
  ReceiptText,
} from 'lucide-react';
import { AppPage, TransactionWithItems } from '../types/models';
import { useScrapData } from '../context/DataContext';
import { useAuth } from '../context/AuthContext';
import { formatDate, formatDateTime, formatRupiah, formatWeight } from '../utils/format';
import { ReceiptModal } from '../components/ReceiptModal';

interface DashboardPageProps {
  onNavigate: (page: AppPage) => void;
}

export const DashboardPage: React.FC<DashboardPageProps> = ({ onNavigate }) => {
  const { profile } = useAuth();
  const { transactions, inventoryRows, activeMaterials, suppliers, expenses } = useScrapData();
  const [selectedReceipt, setSelectedReceipt] = useState<TransactionWithItems | null>(null);

  const supplierMap = useMemo(() => new Map(suppliers.map((s) => [s.id, s.name])), [suppliers]);

  const stats = useMemo(() => {
    const now = new Date();
    const startOfToday = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime();
    const startOfMonth = new Date(now.getFullYear(), now.getMonth(), 1).getTime();

    const todayTx = transactions.filter((t) => t.transaction.date >= startOfToday);
    const monthTx = transactions.filter((t) => t.transaction.date >= startOfMonth);

    const todayTotal = todayTx.reduce((s, t) => s + t.transaction.totalPrice, 0);
    const monthSales = monthTx
      .filter((t) => t.transaction.type === 'SALE')
      .reduce((s, t) => s + t.transaction.totalPrice, 0);
    const monthPurchases = monthTx
      .filter((t) => t.transaction.type === 'PURCHASE')
      .reduce((s, t) => s + t.transaction.totalPrice, 0);
    const monthExpenses = expenses
      .filter((e) => e.date >= startOfMonth)
      .reduce((s, e) => s + e.amount, 0);

    const totalStockKg = inventoryRows.reduce((s, r) => s + r.stockKg, 0);
    const totalInventoryValue = inventoryRows.reduce((s, r) => s + r.stockKg * r.pricePerKg, 0);
    const lowStockItems = inventoryRows.filter((r) => r.stockKg <= 100);

    // 7 hari terakhir
    const daily7: { label: string; purchase: number; sale: number }[] = [];
    for (let i = 6; i >= 0; i--) {
      const d = new Date(now.getFullYear(), now.getMonth(), now.getDate() - i);
      const dayStart = d.getTime();
      const dayEnd = dayStart + 86_400_000 - 1;
      const dayList = transactions.filter(
        (t) => t.transaction.date >= dayStart && t.transaction.date <= dayEnd
      );
      daily7.push({
        label: new Intl.DateTimeFormat('id-ID', { weekday: 'short', day: 'numeric' }).format(d),
        purchase: dayList
          .filter((t) => t.transaction.type === 'PURCHASE')
          .reduce((s, t) => s + t.transaction.totalPrice, 0),
        sale: dayList
          .filter((t) => t.transaction.type === 'SALE')
          .reduce((s, t) => s + t.transaction.totalPrice, 0),
      });
    }

    const maxChart = Math.max(1, ...daily7.map((d) => Math.max(d.purchase, d.sale)));

    return {
      todayCount: todayTx.length,
      todayTotal,
      monthSales,
      monthPurchases,
      monthExpenses,
      totalStockKg,
      totalInventoryValue,
      lowStockItems,
      daily7,
      maxChart,
    };
  }, [transactions, inventoryRows, expenses]);

  const recent5 = transactions.slice(0, 5);

  return (
    <div className="space-y-6">
      {/* Header Welcome */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 bg-gradient-to-r from-brand-dark via-brand to-brand-light text-white rounded-2xl p-5 sm:p-6 shadow-sm">
        <div>
          <p className="text-xs font-medium text-emerald-100/80">
            Halo, {profile?.ownerName || 'Juragan'} • {formatDate(Date.now())}
          </p>
          <h2 className="text-xl sm:text-2xl font-extrabold mt-0.5">
            {profile?.businessName || 'RESAREAN LOGAM'}
          </h2>
          <p className="text-xs sm:text-sm text-emerald-100/90 mt-1">
            Ringkasan stok gudang dan transaksi real-time Web &amp; Android.
          </p>
        </div>
        <button
          type="button"
          onClick={() => onNavigate('new-transaction')}
          className="px-4 py-2.5 rounded-xl bg-accent hover:bg-accent-dark text-slate-950 font-bold text-sm inline-flex items-center justify-center gap-2 shadow-sm shrink-0 transition"
        >
          <PlusCircle className="w-4 h-4" />
          <span>Buat Transaksi</span>
        </button>
      </div>

      {/* KPI Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
        <div className="bg-white rounded-2xl p-4 sm:p-5 border border-slate-200/80 shadow-sm">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold text-slate-500">Transaksi Hari Ini</span>
            <span className="p-2 rounded-xl bg-brand-soft text-brand">
              <ReceiptText className="w-4 h-4" />
            </span>
          </div>
          <p className="text-xl sm:text-2xl font-extrabold text-slate-900 mt-2">
            {formatRupiah(stats.todayTotal)}
          </p>
          <p className="text-xs text-slate-500 mt-1">{stats.todayCount} transaksi tercatat hari ini</p>
        </div>

        <div className="bg-white rounded-2xl p-4 sm:p-5 border border-slate-200/80 shadow-sm">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold text-slate-500">Penjualan Pabrik (Bulan Ini)</span>
            <span className="p-2 rounded-xl bg-emerald-50 text-emerald-700">
              <TrendingUp className="w-4 h-4" />
            </span>
          </div>
          <p className="text-xl sm:text-2xl font-extrabold text-emerald-700 mt-2">
            {formatRupiah(stats.monthSales)}
          </p>
          <p className="text-xs text-slate-500 mt-1">Pemasukan dari jual ke pabrik</p>
        </div>

        <div className="bg-white rounded-2xl p-4 sm:p-5 border border-slate-200/80 shadow-sm">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold text-slate-500">Pembelian &amp; Biaya (Bulan Ini)</span>
            <span className="p-2 rounded-xl bg-amber-50 text-amber-700">
              <TrendingDown className="w-4 h-4" />
            </span>
          </div>
          <p className="text-xl sm:text-2xl font-extrabold text-slate-900 mt-2">
            {formatRupiah(stats.monthPurchases)}
          </p>
          <p className="text-xs text-slate-500 mt-1">
            Operasional: {formatRupiah(stats.monthExpenses)}
          </p>
        </div>

        <div className="bg-white rounded-2xl p-4 sm:p-5 border border-slate-200/80 shadow-sm">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold text-slate-500">Total Stok Gudang</span>
            <span className="p-2 rounded-xl bg-blue-50 text-blue-700">
              <Boxes className="w-4 h-4" />
            </span>
          </div>
          <p className="text-xl sm:text-2xl font-extrabold text-slate-900 mt-2">
            {formatWeight(stats.totalStockKg)}
          </p>
          <p className="text-xs text-slate-500 mt-1">
            Estimasi aset {formatRupiah(stats.totalInventoryValue)}
          </p>
        </div>
      </div>

      {/* Chart + Low Stock & Price Snapshot */}
      <div className="grid grid-cols-1 xl:grid-cols-3 gap-6">
        {/* 7-day chart */}
        <div className="xl:col-span-2 bg-white rounded-2xl p-5 border border-slate-200/80 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-2 mb-5">
            <div>
              <h3 className="font-bold text-slate-900">Arus Transaksi 7 Hari Terakhir</h3>
              <p className="text-xs text-slate-500">Perbandingan Pembelian Masuk vs Penjualan Pabrik</p>
            </div>
            <div className="flex items-center gap-4 text-xs">
              <span className="inline-flex items-center gap-1.5 text-slate-600">
                <span className="w-2.5 h-2.5 rounded-sm bg-amber-500" /> Pembelian
              </span>
              <span className="inline-flex items-center gap-1.5 text-slate-600">
                <span className="w-2.5 h-2.5 rounded-sm bg-brand" /> Penjualan
              </span>
            </div>
          </div>

          <div className="grid grid-cols-7 gap-2 sm:gap-3 h-52 items-end pt-4">
            {stats.daily7.map((d) => {
              const pPct = Math.round((d.purchase / stats.maxChart) * 100);
              const sPct = Math.round((d.sale / stats.maxChart) * 100);
              return (
                <div key={d.label} className="flex flex-col items-center h-full justify-end gap-2">
                  <div className="w-full flex items-end justify-center gap-1 flex-1">
                    <div
                      title={`Pembelian: ${formatRupiah(d.purchase)}`}
                      style={{ height: `${Math.max(4, pPct)}%` }}
                      className="w-3 sm:w-4 rounded-t-md bg-amber-400 transition-all"
                    />
                    <div
                      title={`Penjualan: ${formatRupiah(d.sale)}`}
                      style={{ height: `${Math.max(4, sPct)}%` }}
                      className="w-3 sm:w-4 rounded-t-md bg-brand transition-all"
                    />
                  </div>
                  <span className="text-[10px] sm:text-xs text-slate-500 text-center leading-tight">
                    {d.label}
                  </span>
                </div>
              );
            })}
          </div>
        </div>

        {/* Low Stock & Prices */}
        <div className="bg-white rounded-2xl p-5 border border-slate-200/80 shadow-sm flex flex-col justify-between gap-4">
          <div>
            <div className="flex items-center justify-between mb-3">
              <h3 className="font-bold text-slate-900 flex items-center gap-2">
                <Tag className="w-4 h-4 text-brand" />
                <span>Harga &amp; Stok Terkini</span>
              </h3>
              <button
                type="button"
                onClick={() => onNavigate('prices')}
                className="text-xs font-semibold text-brand hover:underline"
              >
                Kelola
              </button>
            </div>

            {activeMaterials.length === 0 ? (
              <p className="text-xs text-slate-500 py-4">Belum ada data material aktif.</p>
            ) : (
              <div className="divide-y divide-slate-100 max-h-56 overflow-y-auto pr-1">
                {inventoryRows.slice(0, 6).map((item) => (
                  <div key={item.id} className="py-2.5 flex items-center justify-between gap-2 text-sm">
                    <div className="min-w-0">
                      <p className="font-semibold text-slate-800 truncate">{item.name}</p>
                      <p className="text-xs text-slate-500">
                        Stok:{' '}
                        <span className={item.stockKg <= 0 ? 'text-red-600 font-semibold' : 'font-semibold text-slate-700'}>
                          {formatWeight(item.stockKg)}
                        </span>
                      </p>
                    </div>
                    <span className="font-bold text-brand text-xs sm:text-sm shrink-0">
                      {formatRupiah(item.pricePerKg)}/kg
                    </span>
                  </div>
                ))}
              </div>
            )}
          </div>

          {stats.lowStockItems.length > 0 && (
            <div className="rounded-xl bg-amber-50 border border-amber-200 p-3 flex items-start gap-2.5">
              <AlertTriangle className="w-4 h-4 text-amber-600 shrink-0 mt-0.5" />
              <div className="text-xs text-amber-900">
                <p className="font-bold">{stats.lowStockItems.length} material stok &le; 100 kg</p>
                <button
                  type="button"
                  onClick={() => onNavigate('inventory')}
                  className="underline font-semibold mt-0.5"
                >
                  Lihat Inventori Gudang
                </button>
              </div>
            </div>
          )}
        </div>
      </div>

      {/* Recent Transactions */}
      <div className="bg-white rounded-2xl border border-slate-200/80 shadow-sm overflow-hidden">
        <div className="px-5 py-4 border-b border-slate-100 flex items-center justify-between">
          <div>
            <h3 className="font-bold text-slate-900">Transaksi Terbaru</h3>
            <p className="text-xs text-slate-500">Klik baris untuk melihat atau mencetak struk</p>
          </div>
          <button
            type="button"
            onClick={() => onNavigate('transactions')}
            className="text-xs font-semibold text-brand hover:underline"
          >
            Lihat Semua
          </button>
        </div>

        {recent5.length === 0 ? (
          <div className="p-8 text-center text-sm text-slate-500">
            Belum ada transaksi. Klik <strong>Buat Transaksi</strong> untuk memulai.
          </div>
        ) : (
          <div className="divide-y divide-slate-100">
            {recent5.map((twi) => {
              const isSale = twi.transaction.type === 'SALE';
              const sName = supplierMap.get(twi.transaction.supplierId) || 'Umum';
              return (
                <button
                  key={twi.transaction.id}
                  type="button"
                  onClick={() => setSelectedReceipt(twi)}
                  className="w-full px-5 py-3.5 flex items-center justify-between gap-3 hover:bg-slate-50 text-left transition"
                >
                  <div className="flex items-center gap-3 min-w-0">
                    <div
                      className={`w-9 h-9 rounded-xl flex items-center justify-center shrink-0 ${
                        isSale ? 'bg-emerald-50 text-emerald-700' : 'bg-amber-50 text-amber-700'
                      }`}
                    >
                      {isSale ? <ArrowUpRight className="w-4 h-4" /> : <ArrowDownLeft className="w-4 h-4" />}
                    </div>
                    <div className="min-w-0">
                      <p className="font-semibold text-sm text-slate-900 truncate">
                        {sName}{' '}
                        <span className="text-xs font-normal text-slate-500">
                          ({twi.transaction.receiptNumber})
                        </span>
                      </p>
                      <p className="text-xs text-slate-500">
                        {isSale ? 'Jual ke Pabrik' : 'Pembelian'} • {formatWeight(twi.transaction.totalWeight)} •{' '}
                        {formatDateTime(twi.transaction.date)}
                      </p>
                    </div>
                  </div>
                  <div className="text-right shrink-0">
                    <p className={`font-bold text-sm ${isSale ? 'text-emerald-700' : 'text-slate-900'}`}>
                      {isSale ? '+' : ''}
                      {formatRupiah(twi.transaction.totalPrice)}
                    </p>
                    <span className="text-[11px] text-slate-400">{twi.transaction.paymentMethod}</span>
                  </div>
                </button>
              );
            })}
          </div>
        )}
      </div>

      <ReceiptModal txWithItems={selectedReceipt} onClose={() => setSelectedReceipt(null)} />
    </div>
  );
};
