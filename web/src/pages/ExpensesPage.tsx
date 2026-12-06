import React, { useMemo, useState } from 'react';
import { Plus, Trash2, Wallet, X } from 'lucide-react';
import { useScrapData } from '../context/DataContext';
import { formatDate, formatDateInput, formatRupiah } from '../utils/format';

const EXPENSE_CATEGORIES = [
  'BBM / Transportasi',
  'Gaji / Upah Karyawan',
  'Konsumsi / Makan Minum',
  'Listrik & Air',
  'Sewa & Pemeliharaan',
  'Alat & Perlengkapan',
  'Lainnya',
];

export const ExpensesPage: React.FC = () => {
  const { expenses, addExpense, deleteExpense } = useScrapData();
  const [modalOpen, setModalOpen] = useState(false);
  const [category, setCategory] = useState(EXPENSE_CATEGORIES[0]);
  const [amount, setAmount] = useState('');
  const [description, setDescription] = useState('');
  const [dateStr, setDateStr] = useState(() => formatDateInput(new Date()));
  const [saving, setSaving] = useState(false);

  const monthTotal = useMemo(() => {
    const now = new Date();
    const startOfMonth = new Date(now.getFullYear(), now.getMonth(), 1).getTime();
    return expenses
      .filter((e) => e.date >= startOfMonth)
      .reduce((s, e) => s + e.amount, 0);
  }, [expenses]);

  const allTotal = useMemo(() => expenses.reduce((s, e) => s + e.amount, 0), [expenses]);

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    const val = Number(amount);
    if (!Number.isFinite(val) || val <= 0) return;
    setSaving(true);
    try {
      const parsedDate = dateStr ? new Date(`${dateStr}T12:00:00`).getTime() : Date.now();
      await addExpense({
        category,
        amount: val,
        description,
        date: Number.isFinite(parsedDate) ? parsedDate : Date.now(),
      });
      setModalOpen(false);
      setAmount('');
      setDescription('');
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async (id: string) => {
    if (!window.confirm('Hapus catatan pengeluaran ini?')) return;
    await deleteExpense(id);
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div>
          <h2 className="text-xl sm:text-2xl font-extrabold text-slate-900">Pengeluaran Operasional</h2>
          <p className="text-sm text-slate-500">Catat biaya BBM, upah buruh, listrik, dan operasional gudang.</p>
        </div>
        <button
          type="button"
          onClick={() => setModalOpen(true)}
          className="px-4 py-2.5 rounded-xl bg-brand hover:bg-brand-light text-white text-sm font-bold inline-flex items-center gap-2 self-start sm:self-auto"
        >
          <Plus className="w-4 h-4" />
          <span>Catat Pengeluaran</span>
        </button>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <div className="bg-white rounded-2xl p-5 border border-slate-200/80 shadow-sm">
          <p className="text-xs font-semibold text-slate-500">Pengeluaran Bulan Ini</p>
          <p className="text-2xl font-extrabold text-red-600 mt-1">{formatRupiah(monthTotal)}</p>
        </div>
        <div className="bg-white rounded-2xl p-5 border border-slate-200/80 shadow-sm">
          <p className="text-xs font-semibold text-slate-500">Total Semua Pengeluaran</p>
          <p className="text-2xl font-extrabold text-slate-900 mt-1">{formatRupiah(allTotal)}</p>
        </div>
      </div>

      <div className="bg-white rounded-2xl border border-slate-200/80 shadow-sm overflow-hidden">
        {expenses.length === 0 ? (
          <div className="p-10 text-center text-sm text-slate-500 flex flex-col items-center gap-2">
            <Wallet className="w-8 h-8 text-slate-300" />
            <p>Belum ada catatan pengeluaran operasional.</p>
          </div>
        ) : (
          <div className="divide-y divide-slate-100">
            {expenses.map((exp) => (
              <div key={exp.id} className="px-5 py-4 flex items-center justify-between gap-3">
                <div className="min-w-0">
                  <div className="flex items-center gap-2">
                    <span className="text-xs font-bold px-2.5 py-0.5 rounded-full bg-red-50 text-red-700">
                      {exp.category}
                    </span>
                    <span className="text-xs text-slate-400">{formatDate(exp.date)}</span>
                  </div>
                  <p className="text-sm text-slate-700 mt-1 truncate">
                    {exp.description || 'Tanpa keterangan'}
                  </p>
                </div>
                <div className="flex items-center gap-3 shrink-0">
                  <span className="font-extrabold text-red-600 text-sm sm:text-base">
                    -{formatRupiah(exp.amount)}
                  </span>
                  <button
                    type="button"
                    onClick={() => handleDelete(exp.id)}
                    className="p-1.5 rounded-lg text-slate-400 hover:text-red-600 hover:bg-red-50"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {modalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-xl">
            <div className="flex items-center justify-between mb-4">
              <h3 className="font-bold text-lg text-slate-900">Tambah Pengeluaran</h3>
              <button type="button" onClick={() => setModalOpen(false)} className="p-1 rounded-lg hover:bg-slate-100">
                <X className="w-5 h-5" />
              </button>
            </div>
            <form onSubmit={handleSave} className="space-y-4">
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Kategori</label>
                <select
                  value={category}
                  onChange={(e) => setCategory(e.target.value)}
                  className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-slate-300 bg-white focus:border-brand outline-none"
                >
                  {EXPENSE_CATEGORIES.map((c) => (
                    <option key={c} value={c}>
                      {c}
                    </option>
                  ))}
                </select>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1">Jumlah (Rp)</label>
                  <input
                    type="number"
                    required
                    min="1"
                    value={amount}
                    onChange={(e) => setAmount(e.target.value)}
                    placeholder="150000"
                    className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand outline-none"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1">Tanggal</label>
                  <input
                    type="date"
                    required
                    value={dateStr}
                    onChange={(e) => setDateStr(e.target.value)}
                    className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand outline-none"
                  />
                </div>
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Keterangan</label>
                <input
                  type="text"
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                  placeholder="Contoh: Solar truk angkut ke pabrik"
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
  );
};
