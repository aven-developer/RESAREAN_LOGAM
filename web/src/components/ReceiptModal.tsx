import React from 'react';
import { Printer, Share2, X, CheckCircle2 } from 'lucide-react';
import { TransactionWithItems } from '../types/models';
import { useScrapData } from '../context/DataContext';
import { useAuth } from '../context/AuthContext';
import { formatDateTime, formatRupiah, formatWeight } from '../utils/format';

interface ReceiptModalProps {
  txWithItems: TransactionWithItems | null;
  onClose: () => void;
}

export const ReceiptModal: React.FC<ReceiptModalProps> = ({ txWithItems, onClose }) => {
  const { materials, suppliers } = useScrapData();
  const { profile } = useAuth();

  if (!txWithItems) return null;

  const { transaction, items } = txWithItems;
  const supplier = suppliers.find((s) => s.id === transaction.supplierId);
  const materialMap = new Map(materials.map((m) => [m.id, m]));
  const isSale = transaction.type === 'SALE';

  const handleShareWa = () => {
    const lines = [
      `*${profile?.businessName || 'RESAREAN LOGAM'}*`,
      `Struk: ${transaction.receiptNumber}`,
      `Tipe: ${isSale ? 'Penjualan ke Pabrik' : 'Pembelian Besi Tua'}`,
      `Tanggal: ${formatDateTime(transaction.date)}`,
      `${isSale ? 'Pabrik/Pembeli' : 'Pemasok'}: ${supplier?.name || '-'}`,
      `Pembayaran: ${transaction.paymentMethod}`,
      '------------------------',
      ...items.map((item, idx) => {
        const matName = materialMap.get(item.materialId)?.name || 'Material';
        return `${idx + 1}. ${matName} (${formatWeight(item.weight)} × ${formatRupiah(item.pricePerKg)}) = ${formatRupiah(item.subtotal)}`;
      }),
      '------------------------',
      `Total Berat: *${formatWeight(transaction.totalWeight)}*`,
      `Total Nilai: *${formatRupiah(transaction.totalPrice)}*`,
      transaction.notes ? `Catatan: ${transaction.notes}` : '',
    ]
      .filter(Boolean)
      .join('\n');

    window.open(`https://wa.me/?text=${encodeURIComponent(lines)}`, '_blank', 'noopener,noreferrer');
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4 overflow-y-auto">
      <div className="bg-white rounded-2xl w-full max-w-md shadow-xl overflow-hidden print-receipt">
        <div className="no-print flex items-center justify-between px-5 py-3.5 bg-brand text-white">
          <div className="flex items-center gap-2">
            <CheckCircle2 className="w-5 h-5 text-accent" />
            <span className="font-semibold text-sm">Struk Transaksi</span>
          </div>
          <button onClick={onClose} className="p-1 rounded-lg hover:bg-white/15">
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="p-6 text-slate-800 space-y-4">
          <div className="text-center border-b border-dashed border-slate-300 pb-4">
            <img
              src={`${import.meta.env.BASE_URL}logo-resarean.png`}
              alt="Logo RESAREAN LOGAM"
              className="w-12 h-12 rounded-xl object-cover mx-auto mb-2 shadow-sm"
            />
            <h3 className="text-lg font-extrabold tracking-wide text-brand">
              {profile?.businessName || 'RESAREAN LOGAM'}
            </h3>
            <p className="text-xs text-slate-500 mt-0.5">
              {profile?.ownerName || 'Juragan'} {profile?.whatsappNumber ? `• ${profile.whatsappNumber}` : ''}
            </p>
            <div className="mt-2 inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-semibold bg-slate-100 text-slate-700">
              {transaction.receiptNumber}
            </div>
          </div>

          <div className="grid grid-cols-2 gap-y-1.5 text-xs">
            <span className="text-slate-500">Jenis Transaksi</span>
            <span className={`text-right font-bold ${isSale ? 'text-emerald-700' : 'text-amber-700'}`}>
              {isSale ? 'PENJUALAN PABRIK' : 'PEMBELIAN'}
            </span>
            <span className="text-slate-500">Tanggal</span>
            <span className="text-right font-medium">{formatDateTime(transaction.date)}</span>
            <span className="text-slate-500">{isSale ? 'Pabrik / Pembeli' : 'Penjual / Pemasok'}</span>
            <span className="text-right font-semibold">{supplier?.name || '-'}</span>
            <span className="text-slate-500">Metode Bayar</span>
            <span className="text-right font-medium">{transaction.paymentMethod}</span>
          </div>

          <div className="border-t border-b border-dashed border-slate-300 py-3 space-y-2.5">
            {items.map((item, index) => {
              const mat = materialMap.get(item.materialId);
              return (
                <div key={item.id} className="flex items-start justify-between text-xs gap-2">
                  <div>
                    <p className="font-semibold text-slate-900">
                      {index + 1}. {mat?.name || 'Material'}
                    </p>
                    <p className="text-slate-500">
                      {formatWeight(item.weight)} × {formatRupiah(item.pricePerKg)}/kg
                    </p>
                  </div>
                  <span className="font-semibold text-slate-900 shrink-0">
                    {formatRupiah(item.subtotal)}
                  </span>
                </div>
              );
            })}
          </div>

          <div className="space-y-1.5 text-sm">
            <div className="flex justify-between text-slate-600 text-xs">
              <span>Total Berat</span>
              <span className="font-semibold text-slate-900">{formatWeight(transaction.totalWeight)}</span>
            </div>
            <div className="flex justify-between items-center pt-1">
              <span className="font-bold text-slate-900">Total Pembayaran</span>
              <span className="text-lg font-extrabold text-brand">
                {formatRupiah(transaction.totalPrice)}
              </span>
            </div>
            {transaction.notes && (
              <p className="text-xs text-slate-500 bg-slate-50 rounded-lg p-2.5 mt-2">
                Catatan: {transaction.notes}
              </p>
            )}
          </div>

          <p className="text-center text-[11px] text-slate-400 pt-2">
            Terima kasih telah bertransaksi bersama {profile?.businessName || 'RESAREAN LOGAM'}
          </p>
        </div>

        <div className="no-print px-6 pb-5 flex gap-2.5">
          <button
            type="button"
            onClick={() => window.print()}
            className="flex-1 py-2.5 px-3 rounded-xl border border-slate-300 text-slate-700 hover:bg-slate-50 font-semibold text-xs sm:text-sm flex items-center justify-center gap-1.5"
          >
            <Printer className="w-4 h-4" />
            <span>Cetak / PDF</span>
          </button>
          <button
            type="button"
            onClick={handleShareWa}
            className="flex-1 py-2.5 px-3 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white font-semibold text-xs sm:text-sm flex items-center justify-center gap-1.5"
          >
            <Share2 className="w-4 h-4" />
            <span>Kirim WA</span>
          </button>
        </div>
      </div>
    </div>
  );
};
