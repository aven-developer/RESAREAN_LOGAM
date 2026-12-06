import React, { useState } from 'react';
import {
  LayoutDashboard,
  PlusCircle,
  ReceiptText,
  Boxes,
  Tag,
  Users,
  Wallet,
  BarChart3,
  Store,
  Menu,
  X,
  RefreshCw,
  LogOut,
  Wifi,
  AlertTriangle,
  Copy,
  Check,
  ExternalLink,
} from 'lucide-react';
import { AppPage } from '../types/models';
import { useAuth } from '../context/AuthContext';
import { useScrapData } from '../context/DataContext';

interface AppShellProps {
  currentPage: AppPage;
  onNavigate: (page: AppPage) => void;
  children: React.ReactNode;
}

const NAV_ITEMS: { id: AppPage; label: string; icon: React.ComponentType<{ className?: string }>; section: string }[] = [
  { id: 'dashboard', label: 'Beranda', icon: LayoutDashboard, section: 'Utama' },
  { id: 'new-transaction', label: 'Transaksi Baru', icon: PlusCircle, section: 'Utama' },
  { id: 'transactions', label: 'Aktivitas', icon: ReceiptText, section: 'Operasional' },
  { id: 'inventory', label: 'Inventori Stok', icon: Boxes, section: 'Operasional' },
  { id: 'prices', label: 'Harga Material', icon: Tag, section: 'Operasional' },
  { id: 'suppliers', label: 'Kelola Pemasok', icon: Users, section: 'Operasional' },
  { id: 'expenses', label: 'Pengeluaran', icon: Wallet, section: 'Keuangan' },
  { id: 'reports', label: 'Laporan', icon: BarChart3, section: 'Keuangan' },
  { id: 'profile', label: 'Profil Usaha', icon: Store, section: 'Akun' },
];

export const AppShell: React.FC<AppShellProps> = ({ currentPage, onNavigate, children }) => {
  const { profile, logout } = useAuth();
  const { syncLoading, syncError, refreshFromServer } = useScrapData();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [copiedRules, setCopiedRules] = useState(false);

  const isPermissionError = Boolean(
    syncError &&
      (syncError.toLowerCase().includes('permission') ||
        syncError.toLowerCase().includes('insufficient'))
  );

  const firestoreRulesText = `rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{userId} {
      allow read, write: if request.auth != null && request.auth.uid == userId;
    }
    match /users/{userId}/{document=**} {
      allow read, write: if request.auth != null && request.auth.uid == userId;
    }
    match /material_prices/{docId} {
      allow read, write: if request.auth != null;
    }
    match /suppliers/{docId} {
      allow read, write: if request.auth != null;
    }
    match /transactions/{docId} {
      allow read, write: if request.auth != null;
    }
    match /expenses/{docId} {
      allow read, write: if request.auth != null;
    }
    match /scrap_items/{docId} {
      allow read, write: if request.auth != null;
    }
  }
}`;

  const handleCopyRules = () => {
    navigator.clipboard?.writeText(firestoreRulesText);
    setCopiedRules(true);
    setTimeout(() => setCopiedRules(false), 2500);
  };

  const handleSelectPage = (page: AppPage) => {
    onNavigate(page);
    setMobileMenuOpen(false);
  };

  const currentLabel = NAV_ITEMS.find((n) => n.id === currentPage)?.label || 'RESAREAN LOGAM';

  return (
    <div className="min-h-screen bg-surface-bg flex flex-col lg:flex-row">
      {/* Desktop Sidebar */}
      <aside className="no-print hidden lg:flex lg:flex-col lg:w-64 lg:fixed lg:inset-y-0 bg-brand text-white shadow-lg z-30">
        <div className="p-5 border-b border-white/10">
          <div className="flex items-center gap-3">
            <img
              src={`${import.meta.env.BASE_URL}logo-resarean.png`}
              alt="Logo RESAREAN LOGAM"
              className="w-10 h-10 rounded-xl object-cover border border-white/20 shrink-0 shadow-sm"
            />
            <div className="min-w-0">
              <p className="font-bold text-sm truncate">{profile?.businessName || 'RESAREAN LOGAM'}</p>
              <p className="text-xs text-emerald-100/75 truncate">{profile?.ownerName || profile?.email}</p>
            </div>
          </div>

          <button
            type="button"
            onClick={() => handleSelectPage('new-transaction')}
            className="mt-4 w-full py-2.5 px-3 rounded-xl bg-accent hover:bg-accent-dark text-slate-950 font-bold text-sm flex items-center justify-center gap-2 transition shadow-sm"
          >
            <PlusCircle className="w-4 h-4" />
            <span>+ Transaksi Baru</span>
          </button>
        </div>

        <nav className="flex-1 overflow-y-auto p-3 space-y-1">
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon;
            const active = currentPage === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => handleSelectPage(item.id)}
                className={`w-full flex items-center gap-3 px-3.5 py-2.5 rounded-xl text-sm font-medium transition ${
                  active
                    ? 'bg-white text-brand font-bold shadow-sm'
                    : 'text-emerald-50/85 hover:bg-white/10 hover:text-white'
                }`}
              >
                <Icon className="w-4 h-4 shrink-0" />
                <span>{item.label}</span>
              </button>
            );
          })}
        </nav>

        <div className="p-4 border-t border-white/10 space-y-3">
          <button
            type="button"
            onClick={() => refreshFromServer().catch(() => {})}
            title="Klik untuk memuat ulang data langsung dari Server Cloud"
            className="w-full flex items-center justify-between gap-2 text-xs px-2.5 py-2 rounded-lg bg-white/10 hover:bg-white/15 transition"
          >
            <span className="flex items-center gap-2 min-w-0">
              {syncError ? (
                <>
                  <AlertTriangle className="w-3.5 h-3.5 text-amber-300 shrink-0" />
                  <span className="text-amber-200 truncate">Sync terganggu</span>
                </>
              ) : syncLoading ? (
                <>
                  <RefreshCw className="w-3.5 h-3.5 text-emerald-200 animate-spin shrink-0" />
                  <span className="text-emerald-100">Menyinkronkan...</span>
                </>
              ) : (
                <>
                  <Wifi className="w-3.5 h-3.5 text-emerald-300 shrink-0" />
                  <span className="text-emerald-100 truncate">Live • UID {profile?.uid?.slice(0, 6)}</span>
                </>
              )}
            </span>
            <RefreshCw className={`w-3.5 h-3.5 text-emerald-200 shrink-0 ${syncLoading ? 'animate-spin' : ''}`} />
          </button>
          <button
            type="button"
            onClick={() => logout()}
            className="w-full flex items-center justify-center gap-2 px-3 py-2 rounded-xl text-xs font-semibold text-emerald-100 hover:bg-white/10 transition"
          >
            <LogOut className="w-3.5 h-3.5" />
            <span>Keluar Akun</span>
          </button>
        </div>
      </aside>

      {/* Mobile Top Header */}
      <header className="no-print lg:hidden sticky top-0 z-30 bg-brand text-white px-4 py-3 flex items-center justify-between shadow-sm">
        <div className="flex items-center gap-2.5 min-w-0">
          <img
            src={`${import.meta.env.BASE_URL}logo-resarean.png`}
            alt="Logo RESAREAN LOGAM"
            className="w-8 h-8 rounded-lg object-cover border border-white/20 shrink-0"
          />
          <div className="min-w-0">
            <h1 className="text-sm font-bold truncate">{currentLabel}</h1>
            <p className="text-[11px] text-emerald-100/80 truncate">
              {profile?.businessName || 'RESAREAN LOGAM'} • {syncLoading ? 'Sync...' : 'Live'}
            </p>
          </div>
        </div>
        <button
          type="button"
          onClick={() => setMobileMenuOpen(true)}
          className="p-2 rounded-lg bg-white/10 hover:bg-white/20"
          aria-label="Buka menu"
        >
          <Menu className="w-5 h-5" />
        </button>
      </header>

      {/* Mobile Slide-Over Menu Drawer */}
      {mobileMenuOpen && (
        <div className="no-print lg:hidden fixed inset-0 z-50 flex">
          <div
            className="fixed inset-0 bg-slate-900/50"
            onClick={() => setMobileMenuOpen(false)}
          />
          <div className="relative w-72 max-w-[85vw] bg-brand text-white h-full flex flex-col p-4 z-10 shadow-2xl">
            <div className="flex items-center justify-between pb-4 border-b border-white/15">
              <div>
                <p className="font-bold text-sm">{profile?.businessName || 'RESAREAN LOGAM'}</p>
                <p className="text-xs text-emerald-100/80">{profile?.email}</p>
              </div>
              <button
                type="button"
                onClick={() => setMobileMenuOpen(false)}
                className="p-1.5 rounded-lg hover:bg-white/15"
              >
                <X className="w-5 h-5" />
              </button>
            </div>
            <div className="flex-1 overflow-y-auto py-3 space-y-1">
              {NAV_ITEMS.map((item) => {
                const Icon = item.icon;
                const active = currentPage === item.id;
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => handleSelectPage(item.id)}
                    className={`w-full flex items-center gap-3 px-3.5 py-2.5 rounded-xl text-sm font-medium ${
                      active ? 'bg-white text-brand font-bold' : 'text-emerald-50 hover:bg-white/10'
                    }`}
                  >
                    <Icon className="w-4 h-4" />
                    <span>{item.label}</span>
                  </button>
                );
              })}
            </div>
            <button
              type="button"
              onClick={() => logout()}
              className="mt-2 py-2.5 px-3 rounded-xl bg-white/10 text-xs font-semibold flex items-center justify-center gap-2"
            >
              <LogOut className="w-4 h-4" />
              <span>Keluar Akun</span>
            </button>
          </div>
        </div>
      )}

      {/* Main Content */}
      <main className="flex-1 lg:pl-64 pb-24 lg:pb-10">
        <div className="max-w-7xl mx-auto p-4 sm:p-6 lg:p-8">
          {syncError && (
            <div className="no-print mb-5 rounded-2xl bg-red-50 border border-red-200 px-4 py-4 text-xs sm:text-sm text-red-900 space-y-2.5">
              <div className="flex items-start gap-2.5">
                <AlertTriangle className="w-5 h-5 text-red-600 shrink-0 mt-0.5" />
                <div>
                  <p className="font-bold">Gagal membaca data Cloud Firestore</p>
                  <p className="text-red-700">{syncError}</p>
                  {isPermissionError && (
                    <p className="text-xs text-red-800 mt-1">
                      Semua data (Beranda, Transaksi, Stok, Harga, Pemasok, Laporan) tampak kosong karena{' '}
                      <strong>Firestore Security Rules</strong> di Firebase Console memblokir akses (biasanya masa Test Mode 30 hari sudah habis).
                    </p>
                  )}
                </div>
              </div>
              {isPermissionError && (
                <div className="bg-white/90 border border-red-200 rounded-xl p-3 space-y-2">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <span className="text-xs font-bold text-slate-800">
                      Salin &amp; Publish Rules ini di Firebase Console → Firestore Database → Rules:
                    </span>
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={handleCopyRules}
                        className="px-2.5 py-1 rounded-lg bg-brand text-white text-xs font-semibold inline-flex items-center gap-1"
                      >
                        {copiedRules ? <Check className="w-3.5 h-3.5" /> : <Copy className="w-3.5 h-3.5" />}
                        <span>{copiedRules ? 'Tersalin!' : 'Salin Rules'}</span>
                      </button>
                      <a
                        href="https://console.firebase.google.com/project/scrapmetalpro/firestore/rules"
                        target="_blank"
                        rel="noopener noreferrer"
                        className="px-2.5 py-1 rounded-lg border border-slate-300 bg-white text-slate-700 text-xs font-semibold inline-flex items-center gap-1 hover:bg-slate-50"
                      >
                        <span>Buka Console</span>
                        <ExternalLink className="w-3 h-3" />
                      </a>
                    </div>
                  </div>
                  <pre className="text-[11px] bg-slate-900 text-emerald-300 p-2.5 rounded-lg overflow-x-auto leading-relaxed">
                    {firestoreRulesText}
                  </pre>
                </div>
              )}
            </div>
          )}
          {children}
        </div>
      </main>

      {/* Mobile Bottom Navigation */}
      <nav className="no-print lg:hidden fixed bottom-0 inset-x-0 z-30 bg-white border-t border-slate-200 px-2 py-1.5 grid grid-cols-5 gap-1">
        {(
          [
            { id: 'dashboard', label: 'Beranda', icon: LayoutDashboard },
            { id: 'transactions', label: 'Aktivitas', icon: ReceiptText },
            { id: 'new-transaction', label: 'Tambah', icon: PlusCircle },
            { id: 'reports', label: 'Laporan', icon: BarChart3 },
            { id: 'inventory', label: 'Stok', icon: Boxes },
          ] as const
        ).map((tab) => {
          const Icon = tab.icon;
          const active = currentPage === tab.id;
          const isCenter = tab.id === 'new-transaction';
          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => handleSelectPage(tab.id)}
              className={`flex flex-col items-center justify-center py-1 rounded-xl text-[11px] font-medium transition ${
                isCenter
                  ? 'text-brand font-bold'
                  : active
                  ? 'text-brand font-bold bg-brand-soft/60'
                  : 'text-slate-500'
              }`}
            >
              <Icon className={`w-5 h-5 mb-0.5 ${isCenter ? 'text-accent-dark' : ''}`} />
              <span>{tab.label}</span>
            </button>
          );
        })}
      </nav>
    </div>
  );
};
