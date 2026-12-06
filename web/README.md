# RESAREAN LOGAM — Versi Website Responsif

Website manajemen bisnis besi tua yang terhubung langsung ke **Firebase Auth & Cloud Firestore** yang sama dengan aplikasi Android (`scrapmetalpro`).

## Menjalankan di Komputer (Development)

```bash
cd "c:\Besi Tua\web"
npm install
npm run dev
```

Lalu buka alamat URL yang muncul di browser (umumnya `http://localhost:5173`).

## Build Produksi & Deploy ke Firebase Hosting

```bash
npm run build
```

Hasil build siap pakai ada di folder `c:\Besi Tua\web\dist`. Jika ingin deploy ke Firebase Hosting:

```bash
npx firebase-tools login
npx firebase-tools deploy --only hosting --project scrapmetalpro
```
