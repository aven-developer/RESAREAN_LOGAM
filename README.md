# RESAREAN LOGAM — Manajemen Bisnis Besi Tua (Android & Web)

Sistem manajemen bisnis besi tua **RESAREAN LOGAM** yang tersedia dalam **2 platform terintegrasi real-time** melalui **Firebase Authentication & Cloud Firestore**:

1. **Aplikasi Android (`app/`)**
   - Dibangun dengan Kotlin, MVVM + Clean Architecture, Hilt, Room Database (offline-first), dan real-time sync (`SyncManager`).
   - Fitur: Transaksi Pembelian & Penjualan ke Pabrik (validasi anti stok minus), Edit Harga per transaksi, Inventori Gudang, Harga Material & Riwayat Harga, Kelola Pemasok, Pengeluaran Operasional, Laporan PDF (`iText7`), Printer Bluetooth, Tema Warna, dan Mode Gelap.

2. **Website Responsif (`web/`)**
   - Dibangun dengan React, TypeScript, Vite, Tailwind CSS, dan Firebase Web SDK (mendukung PWA / Install App).
   - Live Hosting: https://scrapmetalpro.web.app
   - Fitur: Sinkronisasi real-time per akun (`users/{uid}`), Beranda & Grafik 7 Hari, POS Transaksi (anti stok minus & Struk Digital WhatsApp/PDF), Aktivitas, Inventori Gudang, Daftar & Riwayat Harga Material, Kelola Pemasok, Pengeluaran, Laporan Keuangan (PDF A4 & CSV siap Excel), Tema Warna, dan Mode Gelap.

## Struktur Folder
- `app/` — Kode sumber aplikasi Android
- `web/` — Kode sumber website responsif & aturan `firestore.rules`

## Menjalankan Website Secara Lokal
```bash
cd web
npm install
npm run dev
```

## Deploy Website & Firestore Rules
```bash
cd web
npm run build
npx firebase-tools deploy --project scrapmetalpro
```
