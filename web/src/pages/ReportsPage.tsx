import React, { useMemo, useState } from 'react';
import { Download, Printer, BarChart3, X, FileSpreadsheet } from 'lucide-react';
import { useScrapData } from '../context/DataContext';
import { useAuth } from '../context/AuthContext';
import { formatDate, formatDateInput, formatRupiah, formatWeight } from '../utils/format';
import { exportFinancialReportCsv, exportStockReportCsv } from '../utils/csvExport';
import { PrintableReport, PrintReportKind } from '../components/PrintableReport';

type PeriodKey = 'TODAY' | 'WEEK' | 'MONTH' | 'CUSTOM';

export const ReportsPage: React.FC = () => {
  const { profile } = useAuth();
  const { transactions, materials, suppliers, expenses, inventoryRows } = useScrapData();
  const [period, setPeriod] = useState<PeriodKey>('MONTH');
  const [typeFilter, setTypeFilter] = useState<'ALL' | 'SALE' | 'PURCHASE'>('ALL');
  const [startDate, setStartDate] = useState(() => {
    const d = new Date();
    return formatDateInput(new Date(d.getFullYear(), d.getMonth(), 1));
  });
  const [endDate, setEndDate] = useState(() => formatDateInput(new Date()));
  const [pdfMenuOpen, setPdfMenuOpen] = useState(false);
  const [csvMenuOpen, setCsvMenuOpen] = useState(false);
  const [printKind, setPrintKind] = useState<PrintReportKind>('ALL');

  const materialMap = useMemo(() => new Map(materials.map((m) => [m.id, m.name])), [materials]);
  const supplierMap = useMemo(() => new Map(suppliers.map((s) => [s.id, s.name])), [suppliers]);

  const { rangeStart, rangeEnd, label } = useMemo(() => {
    const now = new Date();
    const todayStart = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime();
    const todayEnd = todayStart + 86_400_000 - 1;

    if (period === 'TODAY') {
      return { rangeStart: todayStart, rangeEnd: todayEnd, label: 'Hari Ini' };
    }
    if (period === 'WEEK') {
      const day = now.getDay();
      const diffToMonday = day === 0 ? 6 : day - 1;
      const monday = new Date(now.getFullYear(), now.getMonth(), now.getDate() - diffToMonday);
      const start = monday.getTime();
      const end = start + 7 * 86_400_000 - 1;
      return {
        rangeStart: start,
        rangeEnd: end,
        label: `${formatDate(start)} - ${formatDate(end)}`,
      };
    }
    if (period === 'MONTH') {
      const first = new Date(now.getFullYear(), now.getMonth(), 1).getTime();
      const last = new Date(now.getFullYear(), now.getMonth() + 1, 0, 23, 59, 59, 999).getTime();
      const monthName = new Intl.DateTimeFormat('id-ID', { month: 'long', year: 'numeric' }).format(now);
      return { rangeStart: first, rangeEnd: last, label: monthName };
    }

    const s = startDate ? new Date(`${startDate}T00:00:00`).getTime() : todayStart;
    const e = endDate ? new Date(`${endDate}T23:59:59`).getTime() : todayEnd;
    return {
      rangeStart: s,
      rangeEnd: e,
      label: `${formatDate(s)} - ${formatDate(e)}`,
    };
  }, [period, startDate, endDate]);

  const report = useMemo(() => {
    const inRange = transactions.filter(
      (t) => t.transaction.date >= rangeStart && t.transaction.date <= rangeEnd
    );
    const filtered =
      typeFilter === 'ALL' ? inRange : inRange.filter((t) => t.transaction.type === typeFilter);

    const salesTotal = filtered
      .filter((t) => t.transaction.type === 'SALE')
      .reduce((s, t) => s + t.transaction.totalPrice, 0);
    const purchaseTotal = filtered
      .filter((t) => t.transaction.type === 'PURCHASE')
      .reduce((s, t) => s + t.transaction.totalPrice, 0);
    const inRangeExpenses = expenses.filter(
      (e) => e.date >= rangeStart && e.date <= rangeEnd
    );
    const opExpenses = inRangeExpenses.reduce((s, e) => s + e.amount, 0);

    const netProfit = salesTotal - purchaseTotal - (typeFilter === 'ALL' ? opExpenses : 0);
    const totalWeight = filtered.reduce((s, t) => s + t.transaction.totalWeight, 0);

    const breakdownMap = new Map<
      string,
      { name: string; buyWeight: number; buyValue: number; saleWeight: number; saleValue: number }
    >();

    for (const twi of filtered) {
      const isSale = twi.transaction.type === 'SALE';
      for (const item of twi.items) {
        const name = materialMap.get(item.materialId) || 'Material';
        const key = name.trim().toLowerCase();
        const prev = breakdownMap.get(key) || {
          name,
          buyWeight: 0,
          buyValue: 0,
          saleWeight: 0,
          saleValue: 0,
        };
        if (isSale) {
          prev.saleWeight += item.weight;
          prev.saleValue += item.subtotal;
        } else {
          prev.buyWeight += item.weight;
          prev.buyValue += item.subtotal;
        }
        breakdownMap.set(key, prev);
      }
    }

    const breakdown = Array.from(breakdownMap.values()).sort(
      (a, b) => b.buyValue + b.saleValue - (a.buyValue + a.saleValue)
    );

    return {
      inRange,
      inRangeExpenses,
      filtered,
      salesTotal,
      purchaseTotal,
      opExpenses,
      netProfit,
      totalWeight,
      breakdown,
    };
  }, [transactions, expenses, rangeStart, rangeEnd, typeFilter, materialMap]);

  const handlePrintChoice = (kind: PrintReportKind) => {
    setPrintKind(kind);
    setPdfMenuOpen(false);
    setTimeout(() => {
      window.print();
    }, 80);
  };

  const handleCsvChoice = (kind: 'ALL' | 'SALE' | 'PURCHASE' | 'STOCK') => {
    setCsvMenuOpen(false);
    if (kind === 'STOCK') {
      exportStockReportCsv({
        businessName: profile?.businessName || 'RESAREAN LOGAM',
        businessPhone: profile?.whatsappNumber || '',
        inventoryRows,
      });
      return;
    }

    const txForKind =
      kind === 'ALL'
        ? report.inRange
        : report.inRange.filter((t) => t.transaction.type === kind);

    const bMap = new Map<
      string,
      { name: string; buyWeight: number; buyValue: number; saleWeight: number; saleValue: number }
    >();
    for (const twi of txForKind) {
      const isSale = twi.transaction.type === 'SALE';
      for (const item of twi.items) {
        const name = materialMap.get(item.materialId) || 'Material';
        const key = name.trim().toLowerCase();
        const prev = bMap.get(key) || {
          name,
          buyWeight: 0,
          buyValue: 0,
          saleWeight: 0,
          saleValue: 0,
        };
        if (isSale) {
          prev.saleWeight += item.weight;
          prev.saleValue += item.subtotal;
        } else {
          prev.buyWeight += item.weight;
          prev.buyValue += item.subtotal;
        }
        bMap.set(key, prev);
      }
    }

    exportFinancialReportCsv({
      businessName: profile?.businessName || 'RESAREAN LOGAM',
      businessPhone: profile?.whatsappNumber || '',
      periodLabel: label,
      typeFilter: kind,
      transactions: txForKind,
      expenses: kind === 'ALL' ? report.inRangeExpenses : [],
      breakdown: Array.from(bMap.values()).sort(
        (a, b) => b.buyValue + b.saleValue - (a.buyValue + a.saleValue)
      ),
      supplierMap,
      materialMap,
    });
  };

  return (
    <>
      <div className="no-print space-y-5">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <h2 className="text-xl sm:text-2xl font-extrabold text-slate-900">Laporan Keuangan</h2>
            <p className="text-sm text-slate-500">Laporan {label}</p>
          </div>
          <div className="flex gap-2">
            <button
              type="button"
              onClick={() => setCsvMenuOpen(true)}
              className="px-3.5 py-2 rounded-xl border border-slate-300 bg-white hover:bg-slate-50 text-xs sm:text-sm font-semibold text-slate-700 inline-flex items-center gap-1.5"
            >
              <Download className="w-4 h-4" />
              <span>Export CSV</span>
            </button>
            <button
              type="button"
              onClick={() => setPdfMenuOpen(true)}
              className="px-3.5 py-2 rounded-xl bg-brand hover:bg-brand-light text-white text-xs sm:text-sm font-semibold inline-flex items-center gap-1.5"
            >
              <Printer className="w-4 h-4" />
              <span>Cetak / PDF</span>
            </button>
          </div>
        </div>

        {/* Period & Type Controls */}
        <div className="bg-white rounded-2xl p-4 border border-slate-200/80 shadow-sm space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex flex-wrap gap-2">
              {(
                [
                  { id: 'TODAY', label: 'Hari Ini' },
                  { id: 'WEEK', label: 'Minggu Ini' },
                  { id: 'MONTH', label: 'Bulan Ini' },
                  { id: 'CUSTOM', label: 'Pilih Tanggal' },
                ] as const
              ).map((p) => (
                <button
                  key={p.id}
                  type="button"
                  onClick={() => setPeriod(p.id)}
                  className={`px-3.5 py-2 rounded-xl text-xs font-semibold transition ${
                    period === p.id
                      ? 'bg-brand text-white'
                      : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
                  }`}
                >
                  {p.label}
                </button>
              ))}
            </div>

            <div className="flex gap-1.5">
              {(
                [
                  { id: 'ALL', label: 'Semua' },
                  { id: 'SALE', label: 'Penjualan' },
                  { id: 'PURCHASE', label: 'Pembelian' },
                ] as const
              ).map((t) => (
                <button
                  key={t.id}
                  type="button"
                  onClick={() => setTypeFilter(t.id)}
                  className={`px-3 py-1.5 rounded-lg text-xs font-semibold ${
                    typeFilter === t.id
                      ? 'bg-accent text-slate-950'
                      : 'bg-slate-100 text-slate-600'
                  }`}
                >
                  {t.label}
                </button>
              ))}
            </div>
          </div>

          {period === 'CUSTOM' && (
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 pt-2 border-t border-slate-100">
              <div>
                <label className="block text-xs font-semibold text-slate-600 mb-1">Dari Tanggal</label>
                <input
                  type="date"
                  value={startDate}
                  onChange={(e) => setStartDate(e.target.value)}
                  className="w-full px-3 py-2 text-sm rounded-xl border border-slate-300 outline-none"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-600 mb-1">Sampai Tanggal</label>
                <input
                  type="date"
                  value={endDate}
                  onChange={(e) => setEndDate(e.target.value)}
                  className="w-full px-3 py-2 text-sm rounded-xl border border-slate-300 outline-none"
                />
              </div>
            </div>
          )}
        </div>

        {/* KPI Summary */}
        <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
          <div className="bg-white rounded-2xl p-4 border border-slate-200/80 shadow-sm">
            <p className="text-xs font-semibold text-slate-500">Penjualan ke Pabrik</p>
            <p className="text-xl font-extrabold text-emerald-700 mt-1">{formatRupiah(report.salesTotal)}</p>
          </div>
          <div className="bg-white rounded-2xl p-4 border border-slate-200/80 shadow-sm">
            <p className="text-xs font-semibold text-slate-500">Pembelian Masuk</p>
            <p className="text-xl font-extrabold text-amber-700 mt-1">{formatRupiah(report.purchaseTotal)}</p>
          </div>
          <div className="bg-white rounded-2xl p-4 border border-slate-200/80 shadow-sm">
            <p className="text-xs font-semibold text-slate-500">Biaya Operasional</p>
            <p className="text-xl font-extrabold text-red-600 mt-1">{formatRupiah(report.opExpenses)}</p>
          </div>
          <div className="bg-white rounded-2xl p-4 border border-slate-200/80 shadow-sm">
            <p className="text-xs font-semibold text-slate-500">Arus Kas Bersih</p>
            <p className={`text-xl font-extrabold mt-1 ${report.netProfit >= 0 ? 'text-brand' : 'text-red-600'}`}>
              {formatRupiah(report.netProfit)}
            </p>
            <p className="text-[11px] text-slate-400 mt-0.5">
              {report.filtered.length} transaksi • {formatWeight(report.totalWeight)}
            </p>
          </div>
        </div>

        {/* Material Breakdown Table */}
        <div className="bg-white rounded-2xl border border-slate-200/80 shadow-sm overflow-hidden">
          <div className="px-5 py-4 border-b border-slate-100 flex items-center gap-2">
            <BarChart3 className="w-4 h-4 text-brand" />
            <h3 className="font-bold text-slate-900">Ringkasan per Material</h3>
          </div>
          {report.breakdown.length === 0 ? (
            <div className="p-8 text-center text-sm text-slate-500">
              Tidak ada data transaksi pada periode ini.
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left border-collapse text-sm">
                <thead>
                  <tr className="bg-slate-50 text-xs font-bold text-slate-500 uppercase border-b border-slate-200">
                    <th className="py-3 px-5">Material</th>
                    <th className="py-3 px-4">Beli (kg)</th>
                    <th className="py-3 px-4">Nilai Beli</th>
                    <th className="py-3 px-4">Jual (kg)</th>
                    <th className="py-3 px-5">Nilai Jual</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {report.breakdown.map((row) => (
                    <tr key={row.name} className="hover:bg-slate-50">
                      <td className="py-3 px-5 font-bold text-slate-900">{row.name}</td>
                      <td className="py-3 px-4 text-slate-600">{formatWeight(row.buyWeight)}</td>
                      <td className="py-3 px-4 text-amber-700 font-semibold">{formatRupiah(row.buyValue)}</td>
                      <td className="py-3 px-4 text-slate-600">{formatWeight(row.saleWeight)}</td>
                      <td className="py-3 px-5 text-emerald-700 font-bold">{formatRupiah(row.saleValue)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </div>

      {/* Dialog Pilih Jenis Laporan CSV */}
      {csvMenuOpen && (
        <div className="no-print fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4">
          <div className="bg-white rounded-2xl max-w-sm w-full p-5 shadow-xl space-y-3">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2">
                <FileSpreadsheet className="w-5 h-5 text-brand" />
                <h3 className="font-bold text-base text-slate-900">Export Laporan CSV Rapi</h3>
              </div>
              <button
                type="button"
                onClick={() => setCsvMenuOpen(false)}
                className="p-1 rounded-lg hover:bg-slate-100"
              >
                <X className="w-5 h-5" />
              </button>
            </div>
            <p className="text-xs text-slate-500">
              Format Excel-ready (kolom rapi otomatis, ringkasan, detail item, rekap material &amp; total).
            </p>
            <div className="space-y-2">
              {(
                [
                  { id: 'ALL', label: 'Semua Transaksi & Keuangan', desc: 'Ringkasan, rincian item, rekap material & pengeluaran' },
                  { id: 'SALE', label: 'Pemasukan (Jual ke Pabrik)', desc: 'Khusus transaksi penjualan keluar' },
                  { id: 'PURCHASE', label: 'Pengeluaran (Beli dari Pemasok)', desc: 'Khusus transaksi pembelian masuk' },
                  { id: 'STOCK', label: 'Laporan Stok Barang', desc: 'Daftar stok gudang & total nilai aset' },
                ] as const
              ).map((opt) => (
                <button
                  key={opt.id}
                  type="button"
                  onClick={() => handleCsvChoice(opt.id)}
                  className="w-full text-left p-3 rounded-xl border border-slate-200 hover:border-brand hover:bg-brand-soft/40 transition"
                >
                  <p className="font-bold text-sm text-slate-900">{opt.label}</p>
                  <p className="text-xs text-slate-500 mt-0.5">{opt.desc}</p>
                </button>
              ))}
            </div>
          </div>
        </div>
      )}

      {/* Dialog Pilih Jenis Laporan PDF (sama seperti ReportFragment.kt Android) */}
      {pdfMenuOpen && (
        <div className="no-print fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4">
          <div className="bg-white rounded-2xl max-w-sm w-full p-5 shadow-xl space-y-3">
            <div className="flex items-center justify-between">
              <h3 className="font-bold text-base text-slate-900">Pilih Jenis Laporan PDF</h3>
              <button
                type="button"
                onClick={() => setPdfMenuOpen(false)}
                className="p-1 rounded-lg hover:bg-slate-100"
              >
                <X className="w-5 h-5" />
              </button>
            </div>
            <div className="space-y-2">
              {(
                [
                  { id: 'ALL', label: 'Semua Transaksi', desc: 'Cetak seluruh transaksi periode ini' },
                  { id: 'SALE', label: 'Pemasukan (Jual ke Pabrik)', desc: 'Khusus penjualan keluar ke pabrik' },
                  { id: 'PURCHASE', label: 'Pengeluaran (Beli dari Pemasok)', desc: 'Khusus pembelian dari pemasok' },
                  { id: 'STOCK', label: 'Laporan Stok Barang', desc: 'Daftar stok gudang & total nilai aset' },
                ] as const
              ).map((opt) => (
                <button
                  key={opt.id}
                  type="button"
                  onClick={() => handlePrintChoice(opt.id)}
                  className="w-full text-left p-3 rounded-xl border border-slate-200 hover:border-brand hover:bg-brand-soft/40 transition"
                >
                  <p className="font-bold text-sm text-slate-900">{opt.label}</p>
                  <p className="text-xs text-slate-500 mt-0.5">{opt.desc}</p>
                </button>
              ))}
            </div>
          </div>
        </div>
      )}

      {/* Template Resmi A4 untuk Cetak / Save as PDF (sama 1:1 dengan PdfReportGenerator.kt Android) */}
      <PrintableReport
        kind={printKind}
        businessName={profile?.businessName || 'RESAREAN LOGAM'}
        businessPhone={profile?.whatsappNumber || ''}
        periodLabel={label}
        transactions={report.inRange}
        inventoryRows={inventoryRows}
        supplierMap={supplierMap}
        materialMap={materialMap}
      />
    </>
  );
};
