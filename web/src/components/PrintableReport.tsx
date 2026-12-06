import React from 'react';
import { ScrapItem, TransactionWithItems } from '../types/models';
import { CATEGORY_LABELS, formatDateTime, formatRupiah, formatWeight } from '../utils/format';

export type PrintReportKind = 'ALL' | 'SALE' | 'PURCHASE' | 'STOCK';

interface PrintableReportProps {
  kind: PrintReportKind;
  businessName: string;
  businessPhone: string;
  periodLabel: string;
  transactions: TransactionWithItems[];
  inventoryRows: ScrapItem[];
  supplierMap: Map<string, string>;
  materialMap: Map<string, string>;
}

export const PrintableReport: React.FC<PrintableReportProps> = ({
  kind,
  businessName,
  businessPhone,
  periodLabel,
  transactions,
  inventoryRows,
  supplierMap,
  materialMap,
}) => {
  const printDate = formatDateTime(Date.now());
  const isStock = kind === 'STOCK';

  const filteredTx =
    kind === 'SALE' || kind === 'PURCHASE'
      ? transactions.filter((t) => t.transaction.type === kind)
      : transactions;

  const headerTitle =
    kind === 'PURCHASE'
      ? 'LAPORAN PENGELUARAN'
      : kind === 'SALE'
      ? 'LAPORAN PEMASUKAN'
      : kind === 'STOCK'
      ? 'LAPORAN STOK BARANG'
      : 'LAPORAN TRANSAKSI';

  const txTotalAmount = filteredTx.reduce((s, t) => s + t.transaction.totalPrice, 0);
  const txTotalWeight = filteredTx.reduce((s, t) => s + t.transaction.totalWeight, 0);

  const stockTotalValue = inventoryRows.reduce(
    (s, r) => s + Math.round(r.stockKg * r.pricePerKg),
    0
  );
  const stockTotalWeight = inventoryRows.reduce((s, r) => s + r.stockKg, 0);

  return (
    <div className="print-only hidden bg-white text-[#212121] text-[12px] leading-snug">
      {/* Header Banner (#1F4E3D + #F5A623 accent bar, sama seperti PdfReportGenerator.kt) */}
      <div style={{ backgroundColor: '#1F4E3D', color: '#FFFFFF', padding: '20px 24px' }}>
        <div className="flex justify-between items-start gap-4">
          <div>
            <h1 style={{ fontSize: '18px', fontWeight: 800, margin: 0 }}>{businessName}</h1>
            <p style={{ fontSize: '11px', color: '#B2DFDB', marginTop: '4px' }}>
              Telp/WA: {businessPhone || '-'}
            </p>
          </div>
          <div className="text-right">
            <h2 style={{ fontSize: '14px', fontWeight: 800, margin: 0 }}>{headerTitle}</h2>
            {!isStock && (
              <p style={{ fontSize: '11px', color: '#B2DFDB', marginTop: '4px' }}>
                Periode: {periodLabel}
              </p>
            )}
            <p style={{ fontSize: '11px', color: '#B2DFDB', marginTop: '2px' }}>
              Tanggal Cetak: {printDate}
            </p>
          </div>
        </div>
      </div>
      <div style={{ height: '4px', backgroundColor: '#F5A623', width: '100%' }} />

      {/* Body */}
      <div style={{ padding: '20px 24px' }}>
        {/* 3 Summary Cards */}
        {isStock ? (
          <div className="grid grid-cols-3 gap-3 mb-5">
            <div style={{ backgroundColor: '#E8F5E9', border: '1px solid #E0E0E0', padding: '12px', textAlign: 'center' }}>
              <div style={{ fontSize: '10px', color: '#757575', marginBottom: '4px' }}>TOTAL NILAI STOK</div>
              <div style={{ fontSize: '15px', fontWeight: 800, color: '#2E7D32' }}>
                {formatRupiah(stockTotalValue)}
              </div>
            </div>
            <div style={{ backgroundColor: '#E3F2FD', border: '1px solid #E0E0E0', padding: '12px', textAlign: 'center' }}>
              <div style={{ fontSize: '10px', color: '#757575', marginBottom: '4px' }}>TOTAL BERAT STOK</div>
              <div style={{ fontSize: '15px', fontWeight: 800, color: '#1565C0' }}>
                {formatWeight(stockTotalWeight)}
              </div>
            </div>
            <div style={{ backgroundColor: '#F3E5F5', border: '1px solid #E0E0E0', padding: '12px', textAlign: 'center' }}>
              <div style={{ fontSize: '10px', color: '#757575', marginBottom: '4px' }}>JUMLAH JENIS BARANG</div>
              <div style={{ fontSize: '15px', fontWeight: 800, color: '#6A1B9A' }}>
                {inventoryRows.length} Item
              </div>
            </div>
          </div>
        ) : (
          <div className="grid grid-cols-3 gap-3 mb-5">
            <div style={{ backgroundColor: '#F4FAF6', border: '1px solid #E0E0E0', padding: '12px', textAlign: 'center' }}>
              <div style={{ fontSize: '10px', color: '#757575', marginBottom: '4px' }}>
                {kind === 'PURCHASE' ? 'TOTAL PENGELUARAN' : 'TOTAL PENDAPATAN'}
              </div>
              <div style={{ fontSize: '15px', fontWeight: 800, color: '#2E7D32' }}>
                {formatRupiah(txTotalAmount)}
              </div>
            </div>
            <div style={{ backgroundColor: '#E3F2FD', border: '1px solid #E0E0E0', padding: '12px', textAlign: 'center' }}>
              <div style={{ fontSize: '10px', color: '#757575', marginBottom: '4px' }}>TOTAL BERAT</div>
              <div style={{ fontSize: '15px', fontWeight: 800, color: '#1565C0' }}>
                {formatWeight(txTotalWeight)}
              </div>
            </div>
            <div style={{ backgroundColor: '#F3E5F5', border: '1px solid #E0E0E0', padding: '12px', textAlign: 'center' }}>
              <div style={{ fontSize: '10px', color: '#757575', marginBottom: '4px' }}>JML TRANSAKSI</div>
              <div style={{ fontSize: '15px', fontWeight: 800, color: '#6A1B9A' }}>
                {filteredTx.length} Transaksi
              </div>
            </div>
          </div>
        )}

        {/* Section Title */}
        <h3 style={{ fontSize: '12px', fontWeight: 800, color: '#1F4E3D', marginBottom: '8px' }}>
          {isStock ? 'DAFTAR STOK BARANG' : 'DAFTAR TRANSAKSI'}
        </h3>

        {/* Main Table */}
        {isStock ? (
          <table className="w-full border-collapse" style={{ fontSize: '11px' }}>
            <thead>
              <tr style={{ backgroundColor: '#1F4E3D', color: '#FFFFFF' }}>
                <th className="text-left p-2">No</th>
                <th className="text-left p-2">Nama Barang</th>
                <th className="text-left p-2">Kategori</th>
                <th className="text-right p-2">Stok (kg)</th>
                <th className="text-right p-2">Harga/kg</th>
                <th className="text-right p-2">Total Nilai</th>
              </tr>
            </thead>
            <tbody>
              {inventoryRows.map((item, idx) => {
                const val = Math.round(item.stockKg * item.pricePerKg);
                return (
                  <tr
                    key={item.id}
                    style={{ backgroundColor: idx % 2 === 0 ? '#FFFFFF' : '#F4FAF6' }}
                  >
                    <td className="p-2">{idx + 1}</td>
                    <td className="p-2 font-semibold">{item.name}</td>
                    <td className="p-2">{CATEGORY_LABELS[item.category] || item.category}</td>
                    <td className="p-2 text-right">{formatWeight(item.stockKg)}</td>
                    <td className="p-2 text-right">{formatRupiah(item.pricePerKg)}</td>
                    <td className="p-2 text-right font-bold" style={{ color: '#2E7D32' }}>
                      {formatRupiah(val)}
                    </td>
                  </tr>
                );
              })}
              <tr style={{ backgroundColor: '#FFF3CD', borderBottom: '2px solid #1F4E3D' }}>
                <td colSpan={3} className="p-2 font-extrabold">TOTAL</td>
                <td className="p-2 text-right font-extrabold">{formatWeight(stockTotalWeight)}</td>
                <td className="p-2 text-right">-</td>
                <td className="p-2 text-right font-extrabold" style={{ color: '#1F4E3D' }}>
                  {formatRupiah(stockTotalValue)}
                </td>
              </tr>
            </tbody>
          </table>
        ) : filteredTx.length === 0 ? (
          <p style={{ fontSize: '11px', color: '#757575', fontStyle: 'italic' }}>
            Belum ada transaksi pada periode ini.
          </p>
        ) : (
          <table className="w-full border-collapse" style={{ fontSize: '11px' }}>
            <thead>
              <tr style={{ backgroundColor: '#1F4E3D', color: '#FFFFFF' }}>
                <th className="text-left p-2">No</th>
                <th className="text-left p-2">Nama</th>
                <th className="text-left p-2">Material</th>
                <th className="text-right p-2">Berat</th>
                <th className="text-right p-2">Harga/kg</th>
                <th className="text-right p-2">Total Nilai</th>
              </tr>
            </thead>
            <tbody>
              {filteredTx.map((twi, txIdx) => {
                const bg = txIdx % 2 === 0 ? '#FFFFFF' : '#F4FAF6';
                const sName = supplierMap.get(twi.transaction.supplierId) || 'Umum';
                const items =
                  twi.items.length > 0
                    ? twi.items
                    : [
                        {
                          id: twi.transaction.id,
                          transactionId: twi.transaction.id,
                          materialId: '',
                          weight: twi.transaction.totalWeight,
                          pricePerKg: 0,
                          subtotal: twi.transaction.totalPrice,
                        },
                      ];
                return items.map((item, itemIdx) => (
                  <tr key={`${twi.transaction.id}-${item.id}-${itemIdx}`} style={{ backgroundColor: bg }}>
                    <td className="p-2">{itemIdx === 0 ? txIdx + 1 : ''}</td>
                    <td className="p-2">{itemIdx === 0 ? sName : ''}</td>
                    <td className="p-2">{materialMap.get(item.materialId) || 'Material'}</td>
                    <td className="p-2 text-right">{formatWeight(item.weight)}</td>
                    <td className="p-2 text-right">{formatRupiah(item.pricePerKg)}</td>
                    <td className="p-2 text-right font-bold" style={{ color: '#2E7D32' }}>
                      {itemIdx === items.length - 1 ? formatRupiah(twi.transaction.totalPrice) : ''}
                    </td>
                  </tr>
                ));
              })}
            </tbody>
          </table>
        )}

        {/* Notes Box */}
        <div
          style={{
            marginTop: '24px',
            border: '1px solid #E0E0E0',
            backgroundColor: '#F4FAF6',
            padding: '10px 12px',
            fontSize: '10px',
            color: '#757575',
            fontStyle: 'italic',
          }}
        >
          Catatan: Laporan ini dibuat otomatis oleh Resarean Logam.
        </div>

        {/* Signature Area (2 columns, sama seperti PdfReportGenerator.kt) */}
        <div className="grid grid-cols-2 gap-8 mt-8 text-center" style={{ fontSize: '11px' }}>
          <div>
            <p>Dibuat oleh,</p>
            <div style={{ height: '56px' }} />
            <p className="font-bold">( Kasir / Operator )</p>
          </div>
          <div>
            <p>Mengetahui,</p>
            <div style={{ height: '56px' }} />
            <p className="font-bold">( Pemilik Usaha )</p>
          </div>
        </div>

        {/* Footer */}
        <div
          style={{
            marginTop: '28px',
            borderTop: '1px solid #1F4E3D',
            paddingTop: '8px',
            fontSize: '9.5px',
            color: '#757575',
          }}
        >
          Resarean Logam • {businessName} • {printDate}
        </div>
      </div>
    </div>
  );
};
