import { Expense, ScrapItem, TransactionWithItems } from '../types/models';
import { CATEGORY_LABELS, formatDate, formatDateInput, formatDateTime, formatRupiah } from './format';

function csvCell(value: string | number | null | undefined): string {
  if (value === null || value === undefined) return '""';
  const str = String(value).replace(/\r?\n/g, ' ');
  return `"${str.replace(/"/g, '""')}"`;
}

function csvRow(cells: Array<string | number | null | undefined>): string {
  return cells.map(csvCell).join(',');
}

function downloadCsvFile(filename: string, lines: string[]) {
  // UTF-8 BOM + sep=, agar Microsoft Excel (termasuk regional Indonesia) otomatis memisahkan kolom dengan rapi
  const content = '\uFEFFsep=,\r\n' + lines.join('\r\n');
  const blob = new Blob([content], { type: 'text/csv;charset=utf-8;' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}

export interface FinancialCsvInput {
  businessName: string;
  businessPhone: string;
  periodLabel: string;
  typeFilter: 'ALL' | 'SALE' | 'PURCHASE';
  transactions: TransactionWithItems[];
  expenses: Expense[];
  breakdown: {
    name: string;
    buyWeight: number;
    buyValue: number;
    saleWeight: number;
    saleValue: number;
  }[];
  supplierMap: Map<string, string>;
  materialMap: Map<string, string>;
}

export function exportFinancialReportCsv(input: FinancialCsvInput) {
  const {
    businessName,
    businessPhone,
    periodLabel,
    typeFilter,
    transactions,
    expenses,
    breakdown,
    supplierMap,
    materialMap,
  } = input;

  const salesTotal = transactions
    .filter((t) => t.transaction.type === 'SALE')
    .reduce((s, t) => s + t.transaction.totalPrice, 0);
  const purchaseTotal = transactions
    .filter((t) => t.transaction.type === 'PURCHASE')
    .reduce((s, t) => s + t.transaction.totalPrice, 0);
  const expenseTotal = expenses.reduce((s, e) => s + e.amount, 0);
  const netProfit =
    salesTotal - purchaseTotal - (typeFilter === 'ALL' ? expenseTotal : 0);
  const totalWeight = transactions.reduce((s, t) => s + t.transaction.totalWeight, 0);

  const filterTitle =
    typeFilter === 'SALE'
      ? 'PENJUALAN KE PABRIK'
      : typeFilter === 'PURCHASE'
      ? 'PEMBELIAN DARI PEMASOK'
      : 'SEMUA TRANSAKSI';

  const lines: string[] = [];

  // KOP LAPORAN
  lines.push(csvRow([businessName.toUpperCase()]));
  lines.push(csvRow([`LAPORAN KEUANGAN & TRANSAKSI (${filterTitle})`]));
  lines.push(csvRow(['Periode', periodLabel, '', 'No. Telepon / WA', businessPhone || '-']));
  lines.push(csvRow(['Tanggal Cetak', formatDateTime(Date.now())]));
  lines.push('');

  // BAGIAN 1: RINGKASAN KEUANGAN
  lines.push(csvRow(['=== RINGKASAN KEUANGAN ===']));
  lines.push(csvRow(['Keterangan', 'Nilai (Angka)', 'Format Rupiah']));
  lines.push(csvRow(['Penjualan ke Pabrik', salesTotal, formatRupiah(salesTotal)]));
  lines.push(csvRow(['Pembelian Masuk', purchaseTotal, formatRupiah(purchaseTotal)]));
  if (typeFilter === 'ALL') {
    lines.push(csvRow(['Biaya Operasional', expenseTotal, formatRupiah(expenseTotal)]));
  }
  lines.push(csvRow(['Arus Kas Bersih', netProfit, formatRupiah(netProfit)]));
  lines.push(csvRow(['Total Berat Transaksi (kg)', Number(totalWeight.toFixed(2)), `${totalWeight.toFixed(2)} kg`]));
  lines.push(csvRow(['Jumlah Transaksi', transactions.length, `${transactions.length} transaksi`]));
  lines.push('');

  // BAGIAN 2: RINCIAN TRANSAKSI PER ITEM
  lines.push(csvRow(['=== RINCIAN TRANSAKSI ===']));
  lines.push(
    csvRow([
      'No',
      'Tanggal & Waktu',
      'Nomor Struk',
      'Jenis Transaksi',
      'Pemasok / Pabrik',
      'Metode Bayar',
      'Material',
      'Berat (kg)',
      'Harga/kg (Rp)',
      'Subtotal Item (Rp)',
      'Total Transaksi (Rp)',
      'Catatan',
    ])
  );

  if (transactions.length === 0) {
    lines.push(csvRow(['Tidak ada transaksi pada periode ini']));
  } else {
    let rowNo = 1;
    let sumItemWeight = 0;
    let sumItemSubtotal = 0;

    for (const twi of transactions) {
      const tx = twi.transaction;
      const supName = supplierMap.get(tx.supplierId) || 'Umum';
      const typeLabel = tx.type === 'SALE' ? 'PENJUALAN PABRIK' : 'PEMBELIAN';
      const items =
        twi.items.length > 0
          ? twi.items
          : [
              {
                id: tx.id,
                transactionId: tx.id,
                materialId: '',
                weight: tx.totalWeight,
                pricePerKg: 0,
                subtotal: tx.totalPrice,
              },
            ];

      items.forEach((item, idx) => {
        const matName = materialMap.get(item.materialId) || 'Material';
        sumItemWeight += item.weight;
        sumItemSubtotal += item.subtotal;

        lines.push(
          csvRow([
            rowNo++,
            formatDateTime(tx.date),
            tx.receiptNumber,
            typeLabel,
            supName,
            tx.paymentMethod,
            matName,
            Number(item.weight.toFixed(2)),
            item.pricePerKg,
            item.subtotal,
            idx === 0 ? tx.totalPrice : '',
            idx === 0 ? tx.notes || '' : '',
          ])
        );
      });
    }

    lines.push(
      csvRow([
        'TOTAL',
        '',
        '',
        '',
        '',
        '',
        '',
        Number(sumItemWeight.toFixed(2)),
        '',
        sumItemSubtotal,
        salesTotal + purchaseTotal,
        '',
      ])
    );
  }
  lines.push('');

  // BAGIAN 3: REKAPITULASI PER MATERIAL
  lines.push(csvRow(['=== REKAPITULASI PER MATERIAL ===']));
  lines.push(
    csvRow([
      'No',
      'Nama Material',
      'Beli (kg)',
      'Nilai Beli (Rp)',
      'Jual (kg)',
      'Nilai Jual (Rp)',
    ])
  );

  if (breakdown.length === 0) {
    lines.push(csvRow(['Belum ada rekap material']));
  } else {
    let totBuyW = 0;
    let totBuyV = 0;
    let totSaleW = 0;
    let totSaleV = 0;

    breakdown.forEach((b, idx) => {
      totBuyW += b.buyWeight;
      totBuyV += b.buyValue;
      totSaleW += b.saleWeight;
      totSaleV += b.saleValue;

      lines.push(
        csvRow([
          idx + 1,
          b.name,
          Number(b.buyWeight.toFixed(2)),
          b.buyValue,
          Number(b.saleWeight.toFixed(2)),
          b.saleValue,
        ])
      );
    });

    lines.push(
      csvRow([
        'TOTAL',
        '',
        Number(totBuyW.toFixed(2)),
        totBuyV,
        Number(totSaleW.toFixed(2)),
        totSaleV,
      ])
    );
  }

  // BAGIAN 4: PENGELUARAN OPERASIONAL
  if (typeFilter === 'ALL') {
    lines.push('');
    lines.push(csvRow(['=== PENGELUARAN OPERASIONAL ===']));
    lines.push(csvRow(['No', 'Tanggal', 'Kategori', 'Keterangan', 'Jumlah (Rp)']));

    if (expenses.length === 0) {
      lines.push(csvRow(['Tidak ada pengeluaran operasional pada periode ini']));
    } else {
      expenses.forEach((exp, idx) => {
        lines.push(
          csvRow([
            idx + 1,
            formatDate(exp.date),
            exp.category,
            exp.description || '-',
            exp.amount,
          ])
        );
      });
      lines.push(csvRow(['TOTAL', '', '', '', expenseTotal]));
    }
  }

  const fileSlug = typeFilter.toLowerCase();
  downloadCsvFile(`laporan-${fileSlug}-resarean-${formatDateInput(new Date())}.csv`, lines);
}

export function exportStockReportCsv(input: {
  businessName: string;
  businessPhone: string;
  inventoryRows: ScrapItem[];
}) {
  const { businessName, businessPhone, inventoryRows } = input;
  const totalWeight = inventoryRows.reduce((s, r) => s + r.stockKg, 0);
  const totalValue = inventoryRows.reduce((s, r) => s + Math.round(r.stockKg * r.pricePerKg), 0);

  const lines: string[] = [];
  lines.push(csvRow([businessName.toUpperCase()]));
  lines.push(csvRow(['LAPORAN STOK BARANG GUDANG']));
  lines.push(csvRow(['No. Telepon / WA', businessPhone || '-']));
  lines.push(csvRow(['Tanggal Cetak', formatDateTime(Date.now())]));
  lines.push('');

  lines.push(csvRow(['=== RINGKASAN STOK ===']));
  lines.push(csvRow(['Total Jenis Barang', `${inventoryRows.length} item`]));
  lines.push(csvRow(['Total Berat Stok (kg)', Number(totalWeight.toFixed(2))]));
  lines.push(csvRow(['Total Estimasi Nilai (Rp)', totalValue, formatRupiah(totalValue)]));
  lines.push('');

  lines.push(csvRow(['=== DAFTAR STOK BARANG ===']));
  lines.push(
    csvRow([
      'No',
      'Nama Barang',
      'Kategori',
      'Stok (kg)',
      'Harga/kg (Rp)',
      'Total Nilai (Rp)',
      'Status Stok',
    ])
  );

  inventoryRows.forEach((item, idx) => {
    const val = Math.round(item.stockKg * item.pricePerKg);
    const status =
      item.stockKg < 0
        ? 'Stok Minus'
        : item.stockKg === 0
        ? 'Kosong'
        : item.stockKg <= 100
        ? 'Menipis'
        : 'Stok OK';
    lines.push(
      csvRow([
        idx + 1,
        item.name,
        CATEGORY_LABELS[item.category] || item.category,
        Number(item.stockKg.toFixed(2)),
        Math.round(item.pricePerKg),
        val,
        status,
      ])
    );
  });

  lines.push(csvRow(['TOTAL', '', '', Number(totalWeight.toFixed(2)), '', totalValue, '']));

  downloadCsvFile(`laporan-stok-resarean-${formatDateInput(new Date())}.csv`, lines);
}
