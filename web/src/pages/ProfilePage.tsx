import React, { useEffect, useMemo, useState } from 'react';
import {
  Store,
  Users,
  Boxes,
  Moon,
  Palette,
  Bell,
  Shield,
  Printer,
  CloudUpload,
  Info,
  HelpCircle,
  ChevronRight,
  LogOut,
  CheckCircle2,
  Pencil,
  X,
  Activity,
  KeyRound,
  Check,
} from 'lucide-react';
import { AppPage } from '../types/models';
import { useAuth } from '../context/AuthContext';
import { useScrapData } from '../context/DataContext';
import { formatDateTime, formatRupiah } from '../utils/format';
import {
  THEME_PRESETS,
  applyDarkMode,
  applyThemePreset,
  getSavedDarkMode,
  getSavedNotifEnabled,
  getSavedThemeId,
  saveNotifEnabled,
} from '../utils/theme';

interface ProfilePageProps {
  onNavigate?: (page: AppPage) => void;
}

export const ProfilePage: React.FC<ProfilePageProps> = ({ onNavigate }) => {
  const { profile, updateBusinessProfile, resetPassword, logout } = useAuth();
  const {
    lastSyncedAt,
    transactions,
    suppliers,
    inventoryRows,
    testFirestoreConnection,
    legacyRootCount,
    importLegacyRootData,
  } = useScrapData();

  const [darkMode, setDarkMode] = useState<boolean>(() => getSavedDarkMode());
  const [themeId, setThemeId] = useState<string>(() => getSavedThemeId());
  const [notifEnabled, setNotifEnabled] = useState<boolean>(() => getSavedNotifEnabled());

  const [editModalOpen, setEditModalOpen] = useState(false);
  const [businessName, setBusinessName] = useState(profile?.businessName || 'RESAREAN LOGAM');
  const [ownerName, setOwnerName] = useState(profile?.ownerName || 'Juragan');
  const [whatsappNumber, setWhatsappNumber] = useState(profile?.whatsappNumber || '');
  const [saving, setSaving] = useState(false);

  const [activeDialog, setActiveDialog] = useState<
    null | 'security' | 'printer' | 'backup' | 'help' | 'logout'
  >(null);
  const [toast, setToast] = useState<string | null>(null);
  const [connResult, setConnResult] = useState<string | null>(null);
  const [testingConn, setTestingConn] = useState(false);
  const [importingLegacy, setImportingLegacy] = useState(false);

  useEffect(() => {
    if (profile) {
      setBusinessName(profile.businessName);
      setOwnerName(profile.ownerName);
      setWhatsappNumber(profile.whatsappNumber);
    }
  }, [profile]);

  const totalIncome = useMemo(
    () => transactions.reduce((sum, t) => sum + t.transaction.totalPrice, 0),
    [transactions]
  );

  const initials = useMemo(() => {
    const src = (profile?.ownerName || profile?.businessName || 'RL').trim();
    return src.slice(0, 2).toUpperCase() || 'RL';
  }, [profile]);

  const handleToggleDark = () => {
    const next = !darkMode;
    setDarkMode(next);
    applyDarkMode(next);
  };

  const handleSelectTheme = (id: string) => {
    setThemeId(id);
    applyThemePreset(id);
    setToast('Tema warna diperbarui!');
  };

  const handleToggleNotif = () => {
    const next = !notifEnabled;
    setNotifEnabled(next);
    saveNotifEnabled(next);
  };

  const handleSaveProfile = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    try {
      await updateBusinessProfile({ businessName, ownerName, whatsappNumber });
      setEditModalOpen(false);
      setToast('Profil usaha berhasil disimpan & disinkronkan ke Cloud!');
    } catch (err) {
      setToast(err instanceof Error ? err.message : 'Gagal menyimpan profil');
    } finally {
      setSaving(false);
    }
  };

  const handleTestConnection = async () => {
    setTestingConn(true);
    setConnResult(null);
    try {
      const res = await testFirestoreConnection();
      setConnResult(res);
    } finally {
      setTestingConn(false);
    }
  };

  const handleResetPassword = async () => {
    if (!profile?.email) return;
    try {
      await resetPassword(profile.email);
      setToast(`Link reset password telah dikirim ke ${profile.email}.`);
      setActiveDialog(null);
    } catch (err) {
      setToast(err instanceof Error ? err.message : 'Gagal mengirim email reset password');
    }
  };

  return (
    <div className="max-w-3xl mx-auto space-y-5">
      {toast && (
        <div className="rounded-xl bg-emerald-50 border border-emerald-200 px-4 py-3 text-sm text-emerald-800 flex items-center justify-between gap-2">
          <span className="flex items-center gap-2">
            <CheckCircle2 className="w-4 h-4 shrink-0" />
            {toast}
          </span>
          <button type="button" onClick={() => setToast(null)} className="font-bold">
            ×
          </button>
        </div>
      )}

      {/* Hero Card (sama seperti header Profil Android) */}
      <div className="bg-gradient-to-br from-brand-dark via-brand to-brand-light text-white rounded-2xl p-5 sm:p-6 shadow-md space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-4 min-w-0">
            <div className="w-16 h-16 rounded-2xl bg-white/15 border border-white/25 flex items-center justify-center text-2xl font-extrabold shrink-0">
              {initials}
            </div>
            <div className="min-w-0">
              <h2 className="text-xl sm:text-2xl font-extrabold truncate">
                {profile?.businessName || 'RESAREAN LOGAM'}
              </h2>
              <p className="text-sm text-emerald-100/90 truncate">
                {profile?.ownerName || 'Juragan'} • {profile?.email}
              </p>
              <p className="text-[11px] font-mono text-emerald-100/70 truncate mt-0.5">
                UID: {profile?.uid || '-'}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => setEditModalOpen(true)}
            className="px-4 py-2 rounded-xl bg-white/15 hover:bg-white/25 border border-white/25 text-xs sm:text-sm font-bold inline-flex items-center gap-1.5 transition"
          >
            <Pencil className="w-3.5 h-3.5" />
            <span>Edit Profil</span>
          </button>
        </div>

        <div className="grid grid-cols-3 gap-2.5 pt-4 border-t border-white/15 text-center">
          <div className="bg-white/10 rounded-xl p-3">
            <p className="text-[11px] text-emerald-100/80">Nilai Transaksi</p>
            <p className="font-extrabold text-sm sm:text-base mt-0.5 truncate">{formatRupiah(totalIncome)}</p>
          </div>
          <div className="bg-white/10 rounded-xl p-3">
            <p className="text-[11px] text-emerald-100/80">Total Transaksi</p>
            <p className="font-extrabold text-sm sm:text-base mt-0.5">{transactions.length}</p>
          </div>
          <div className="bg-white/10 rounded-xl p-3">
            <p className="text-[11px] text-emerald-100/80">Total Pemasok</p>
            <p className="font-extrabold text-sm sm:text-base mt-0.5">{suppliers.length}</p>
          </div>
        </div>
      </div>

      {/* SECTION 1: USAHA */}
      <div className="space-y-2">
        <p className="text-xs font-bold uppercase tracking-wider text-slate-500 px-1">Usaha</p>
        <div className="bg-white rounded-2xl border border-slate-200/80 shadow-sm divide-y divide-slate-100 overflow-hidden">
          <button
            type="button"
            onClick={() => setEditModalOpen(true)}
            className="w-full px-4 py-3.5 flex items-center gap-3.5 hover:bg-slate-50 text-left transition"
          >
            <span className="w-10 h-10 rounded-xl bg-emerald-50 text-emerald-700 flex items-center justify-center shrink-0">
              <Store className="w-5 h-5" />
            </span>
            <div className="flex-1 min-w-0">
              <p className="font-bold text-sm text-slate-900">Profil Usaha</p>
              <p className="text-xs text-slate-500 truncate">
                {profile?.businessName || 'RESAREAN LOGAM'} •{' '}
                {profile?.whatsappNumber || 'No WA belum diatur'}
              </p>
            </div>
            <ChevronRight className="w-4 h-4 text-slate-400 shrink-0" />
          </button>

          <button
            type="button"
            onClick={() => onNavigate?.('suppliers')}
            className="w-full px-4 py-3.5 flex items-center gap-3.5 hover:bg-slate-50 text-left transition"
          >
            <span className="w-10 h-10 rounded-xl bg-amber-50 text-amber-600 flex items-center justify-center shrink-0">
              <Users className="w-5 h-5" />
            </span>
            <div className="flex-1 min-w-0">
              <p className="font-bold text-sm text-slate-900">Kelola Pemasok</p>
              <p className="text-xs text-slate-500">{suppliers.length} pemasok aktif</p>
            </div>
            <span className="px-2 py-0.5 rounded-full bg-emerald-600 text-white text-[11px] font-bold">
              {suppliers.length}
            </span>
            <ChevronRight className="w-4 h-4 text-slate-400 shrink-0" />
          </button>

          <button
            type="button"
            onClick={() => onNavigate?.('inventory')}
            className="w-full px-4 py-3.5 flex items-center gap-3.5 hover:bg-slate-50 text-left transition"
          >
            <span className="w-10 h-10 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center shrink-0">
              <Boxes className="w-5 h-5" />
            </span>
            <div className="flex-1 min-w-0">
              <p className="font-bold text-sm text-slate-900">Inventori Gudang</p>
              <p className="text-xs text-slate-500">{inventoryRows.length} jenis material</p>
            </div>
            <ChevronRight className="w-4 h-4 text-slate-400 shrink-0" />
          </button>
        </div>
      </div>

      {/* SECTION 2: PENGATURAN */}
      <div className="space-y-2">
        <p className="text-xs font-bold uppercase tracking-wider text-slate-500 px-1">Pengaturan</p>
        <div className="bg-white rounded-2xl border border-slate-200/80 shadow-sm divide-y divide-slate-100 overflow-hidden">
          {/* Mode Gelap */}
          <div className="px-4 py-3.5 flex items-center gap-3.5">
            <span className="w-10 h-10 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center shrink-0">
              <Moon className="w-5 h-5" />
            </span>
            <div className="flex-1 min-w-0">
              <p className="font-bold text-sm text-slate-900">Mode Gelap</p>
              <p className="text-xs text-slate-500">Ubah tampilan website terang / gelap</p>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={darkMode}
              onClick={handleToggleDark}
              className={`w-11 h-6 rounded-full transition p-0.5 ${
                darkMode ? 'bg-brand' : 'bg-slate-300'
              }`}
            >
              <span
                className={`block w-5 h-5 rounded-full bg-white shadow transition-transform ${
                  darkMode ? 'translate-x-5' : 'translate-x-0'
                }`}
              />
            </button>
          </div>

          {/* Tema Warna */}
          <div className="px-4 py-3.5 space-y-3">
            <div className="flex items-center gap-3.5">
              <span className="w-10 h-10 rounded-xl bg-purple-50 text-purple-600 flex items-center justify-center shrink-0">
                <Palette className="w-5 h-5" />
              </span>
              <div className="flex-1 min-w-0">
                <p className="font-bold text-sm text-slate-900">Tema Warna</p>
                <p className="text-xs text-slate-500">Ubah warna utama website</p>
              </div>
            </div>
            <div className="flex items-center gap-2.5 overflow-x-auto pb-1 pl-1">
              {THEME_PRESETS.map((preset) => {
                const selected = themeId === preset.id;
                return (
                  <button
                    key={preset.id}
                    type="button"
                    title={preset.label}
                    onClick={() => handleSelectTheme(preset.id)}
                    style={{ backgroundColor: preset.hex }}
                    className={`w-9 h-9 rounded-full shrink-0 flex items-center justify-center transition ${
                      selected ? 'ring-2 ring-offset-2 ring-slate-900 scale-105' : 'opacity-85 hover:opacity-100'
                    }`}
                  >
                    {selected && <Check className="w-4 h-4 text-white" />}
                  </button>
                );
              })}
            </div>
          </div>

          {/* Notifikasi */}
          <div className="px-4 py-3.5 flex items-center gap-3.5">
            <span className="w-10 h-10 rounded-xl bg-emerald-50 text-emerald-700 flex items-center justify-center shrink-0">
              <Bell className="w-5 h-5" />
            </span>
            <div className="flex-1 min-w-0">
              <p className="font-bold text-sm text-slate-900">Notifikasi</p>
              <p className="text-xs text-slate-500">
                {notifEnabled ? 'Pengingat & info sinkronisasi aktif' : 'Notifikasi dimatikan'}
              </p>
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={notifEnabled}
              onClick={handleToggleNotif}
              className={`w-11 h-6 rounded-full transition p-0.5 ${
                notifEnabled ? 'bg-brand' : 'bg-slate-300'
              }`}
            >
              <span
                className={`block w-5 h-5 rounded-full bg-white shadow transition-transform ${
                  notifEnabled ? 'translate-x-5' : 'translate-x-0'
                }`}
              />
            </button>
          </div>

          {/* Keamanan */}
          <button
            type="button"
            onClick={() => setActiveDialog('security')}
            className="w-full px-4 py-3.5 flex items-center gap-3.5 hover:bg-slate-50 text-left transition"
          >
            <span className="w-10 h-10 rounded-xl bg-purple-50 text-purple-600 flex items-center justify-center shrink-0">
              <Shield className="w-5 h-5" />
            </span>
            <div className="flex-1 min-w-0">
              <p className="font-bold text-sm text-slate-900">Keamanan Akun</p>
              <p className="text-xs text-slate-500">Reset password &amp; informasi akun</p>
            </div>
            <ChevronRight className="w-4 h-4 text-slate-400 shrink-0" />
          </button>

          {/* Printer */}
          <button
            type="button"
            onClick={() => setActiveDialog('printer')}
            className="w-full px-4 py-3.5 flex items-center gap-3.5 hover:bg-slate-50 text-left transition"
          >
            <span className="w-10 h-10 rounded-xl bg-amber-50 text-amber-600 flex items-center justify-center shrink-0">
              <Printer className="w-5 h-5" />
            </span>
            <div className="flex-1 min-w-0">
              <p className="font-bold text-sm text-slate-900">Printer &amp; Cetak Struk</p>
              <p className="text-xs text-slate-500">Cetak PDF / Printer Thermal lewat Browser</p>
            </div>
            <span className="px-2 py-0.5 rounded-full bg-emerald-600 text-white text-[11px] font-bold">
              Siap
            </span>
            <ChevronRight className="w-4 h-4 text-slate-400 shrink-0" />
          </button>

          {/* Backup & Sinkronisasi */}
          <button
            type="button"
            onClick={() => setActiveDialog('backup')}
            className="w-full px-4 py-3.5 flex items-center gap-3.5 hover:bg-slate-50 text-left transition"
          >
            <span className="w-10 h-10 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center shrink-0">
              <CloudUpload className="w-5 h-5" />
            </span>
            <div className="flex-1 min-w-0">
              <p className="font-bold text-sm text-slate-900">Backup &amp; Sinkronisasi Cloud</p>
              <p className="text-xs text-slate-500">
                {lastSyncedAt ? `Terakhir sinkron: ${formatDateTime(lastSyncedAt)}` : 'Belum tersinkron'}
              </p>
            </div>
            <ChevronRight className="w-4 h-4 text-slate-400 shrink-0" />
          </button>
        </div>
      </div>

      {/* SECTION 3: APLIKASI */}
      <div className="space-y-2">
        <p className="text-xs font-bold uppercase tracking-wider text-slate-500 px-1">Aplikasi</p>
        <div className="bg-white rounded-2xl border border-slate-200/80 shadow-sm divide-y divide-slate-100 overflow-hidden">
          <div className="px-4 py-3.5 flex items-center gap-3.5">
            <span className="w-10 h-10 rounded-xl bg-emerald-50 text-emerald-700 flex items-center justify-center shrink-0">
              <Info className="w-5 h-5" />
            </span>
            <div className="flex-1 min-w-0">
              <p className="font-bold text-sm text-slate-900">Versi Aplikasi</p>
              <p className="text-xs text-slate-500">v1.0.0 (Web &amp; PWA)</p>
            </div>
            <span className="px-2.5 py-0.5 rounded-full bg-emerald-600 text-white text-[11px] font-bold">
              Terbaru
            </span>
          </div>

          <button
            type="button"
            onClick={() => setActiveDialog('help')}
            className="w-full px-4 py-3.5 flex items-center gap-3.5 hover:bg-slate-50 text-left transition"
          >
            <span className="w-10 h-10 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center shrink-0">
              <HelpCircle className="w-5 h-5" />
            </span>
            <div className="flex-1 min-w-0">
              <p className="font-bold text-sm text-slate-900">Bantuan &amp; Panduan</p>
              <p className="text-xs text-slate-500">Cara penggunaan &amp; sinkronisasi HP</p>
            </div>
            <ChevronRight className="w-4 h-4 text-slate-400 shrink-0" />
          </button>
        </div>
      </div>

      {/* Logout Button */}
      <button
        type="button"
        onClick={() => setActiveDialog('logout')}
        className="w-full py-3.5 px-4 rounded-2xl border border-red-300 text-red-600 hover:bg-red-50 font-bold text-sm flex items-center justify-center gap-2 transition"
      >
        <LogOut className="w-4 h-4" />
        <span>Keluar Akun</span>
      </button>

      {/* Modal Edit Profil Usaha */}
      {editModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-xl">
            <div className="flex items-center justify-between mb-4">
              <h3 className="font-bold text-lg text-slate-900">Edit Profil Usaha</h3>
              <button type="button" onClick={() => setEditModalOpen(false)} className="p-1 rounded-lg hover:bg-slate-100">
                <X className="w-5 h-5" />
              </button>
            </div>
            <form onSubmit={handleSaveProfile} className="space-y-4">
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Nama Usaha / Lapak</label>
                <input
                  type="text"
                  required
                  value={businessName}
                  onChange={(e) => setBusinessName(e.target.value)}
                  className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand outline-none"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Nama Pemilik</label>
                <input
                  type="text"
                  required
                  value={ownerName}
                  onChange={(e) => setOwnerName(e.target.value)}
                  className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand outline-none"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Nomor WhatsApp</label>
                <input
                  type="tel"
                  value={whatsappNumber}
                  onChange={(e) => setWhatsappNumber(e.target.value)}
                  placeholder="08xxxxxxxxxx"
                  className="w-full px-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand outline-none"
                />
              </div>
              <div className="flex gap-2.5 pt-2">
                <button
                  type="button"
                  onClick={() => setEditModalOpen(false)}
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

      {/* Modal Keamanan */}
      {activeDialog === 'security' && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-xl space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="font-bold text-lg text-slate-900">Keamanan Akun</h3>
              <button type="button" onClick={() => setActiveDialog(null)} className="p-1 rounded-lg hover:bg-slate-100">
                <X className="w-5 h-5" />
              </button>
            </div>
            <div className="space-y-2 text-xs bg-slate-50 rounded-xl p-4">
              <p><span className="text-slate-500">Email:</span> <strong>{profile?.email}</strong></p>
              <p className="font-mono break-all"><span className="text-slate-500 font-sans">UID:</span> {profile?.uid}</p>
            </div>
            <button
              type="button"
              onClick={handleResetPassword}
              className="w-full py-2.5 rounded-xl bg-brand text-white text-sm font-bold inline-flex items-center justify-center gap-2"
            >
              <KeyRound className="w-4 h-4" />
              <span>Kirim Email Reset Password</span>
            </button>
          </div>
        </div>
      )}

      {/* Modal Printer */}
      {activeDialog === 'printer' && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-xl space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="font-bold text-lg text-slate-900">Printer &amp; Cetak Struk</h3>
              <button type="button" onClick={() => setActiveDialog(null)} className="p-1 rounded-lg hover:bg-slate-100">
                <X className="w-5 h-5" />
              </button>
            </div>
            <p className="text-sm text-slate-600 leading-relaxed">
              Di versi website, Anda dapat langsung mencetak struk transaksi dan laporan keuangan ke{' '}
              <strong>Printer Thermal / PDF / Printer Biasa</strong> melalui tombol <strong>Cetak / PDF</strong> di halaman Struk atau Laporan.
            </p>
            <p className="text-xs text-slate-500">
              Untuk cetak langsung via Bluetooth tanpa kabel dari HP, gunakan aplikasi Android RESAREAN LOGAM.
            </p>
            <button
              type="button"
              onClick={() => setActiveDialog(null)}
              className="w-full py-2.5 rounded-xl bg-brand text-white text-sm font-bold"
            >
              Mengerti
            </button>
          </div>
        </div>
      )}

      {/* Modal Backup & Sinkronisasi */}
      {activeDialog === 'backup' && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-xl space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="font-bold text-lg text-slate-900">Backup &amp; Sinkronisasi Cloud</h3>
              <button type="button" onClick={() => setActiveDialog(null)} className="p-1 rounded-lg hover:bg-slate-100">
                <X className="w-5 h-5" />
              </button>
            </div>
            <p className="text-xs text-slate-600 leading-relaxed">
              Website terhubung secara real-time ke Cloud Firestore untuk akun UID{' '}
              <span className="font-mono font-semibold">{profile?.uid}</span>.
            </p>
            {connResult && (
              <div
                className={`rounded-xl px-3.5 py-2.5 text-xs font-medium ${
                  connResult.startsWith('SUKSES')
                    ? 'bg-emerald-50 text-emerald-800 border border-emerald-200'
                    : 'bg-red-50 text-red-800 border border-red-200'
                }`}
              >
                {connResult}
              </div>
            )}
            <button
              type="button"
              disabled={testingConn}
              onClick={handleTestConnection}
              className="w-full py-2.5 rounded-xl bg-brand text-white text-sm font-bold inline-flex items-center justify-center gap-2 disabled:opacity-60"
            >
              <Activity className="w-4 h-4" />
              <span>{testingConn ? 'Menguji Koneksi...' : 'Tes Koneksi Firestore'}</span>
            </button>
            {legacyRootCount > 0 && (
              <div className="rounded-xl bg-amber-50 border border-amber-200 p-3.5 text-xs text-amber-900 space-y-2">
                <p className="font-bold">Ditemukan {legacyRootCount} dokumen koleksi lama di root Firestore</p>
                <button
                  type="button"
                  disabled={importingLegacy}
                  onClick={async () => {
                    if (!window.confirm(`Salin ${legacyRootCount} dokumen koleksi lama ke akun Anda?`)) return;
                    setImportingLegacy(true);
                    try {
                      const count = await importLegacyRootData();
                      setToast(`${count} dokumen lama berhasil disalin ke akun Anda.`);
                      setActiveDialog(null);
                    } catch (err) {
                      setToast(err instanceof Error ? err.message : 'Gagal mengimpor data lama');
                    } finally {
                      setImportingLegacy(false);
                    }
                  }}
                  className="w-full py-2 rounded-lg bg-amber-600 hover:bg-amber-700 text-white font-bold disabled:opacity-60"
                >
                  {importingLegacy ? 'Mengimpor...' : 'Impor Data Koleksi Lama ke Akun Ini'}
                </button>
              </div>
            )}
          </div>
        </div>
      )}

      {/* Modal Bantuan */}
      {activeDialog === 'help' && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-xl space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="font-bold text-lg text-slate-900">Panduan RESAREAN LOGAM</h3>
              <button type="button" onClick={() => setActiveDialog(null)} className="p-1 rounded-lg hover:bg-slate-100">
                <X className="w-5 h-5" />
              </button>
            </div>
            <ol className="text-xs text-slate-600 space-y-2 list-decimal pl-4 leading-relaxed">
              <li><strong>TRANSAKSI:</strong> Buka menu Transaksi Baru untuk mencatat pembelian pemasok atau penjualan ke pabrik (anti stok minus).</li>
              <li><strong>INVENTORI:</strong> Pantau stok gudang secara otomatis atau tambah/edit item inventori.</li>
              <li><strong>LAPORAN:</strong> Lihat ringkasan laba rugi harian/bulanan serta ekspor CSV atau PDF.</li>
              <li><strong>PEMASOK:</strong> Kelola data pemasok &amp; pabrik beserta riwayat transaksinya.</li>
              <li><strong>SINKRONISASI:</strong> Gunakan email &amp; password yang sama di HP Android dan Website agar seluruh data tersinkron real-time.</li>
            </ol>
            <button
              type="button"
              onClick={() => setActiveDialog(null)}
              className="w-full py-2.5 rounded-xl bg-brand text-white text-sm font-bold"
            >
              Mengerti
            </button>
          </div>
        </div>
      )}

      {/* Modal Konfirmasi Logout */}
      {activeDialog === 'logout' && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4">
          <div className="bg-white rounded-2xl max-w-sm w-full p-6 shadow-xl space-y-4">
            <h3 className="font-bold text-lg text-slate-900">Keluar Akun</h3>
            <p className="text-sm text-slate-600">Apakah Anda yakin ingin keluar dari akun ini?</p>
            <div className="flex gap-2.5">
              <button
                type="button"
                onClick={() => setActiveDialog(null)}
                className="flex-1 py-2.5 rounded-xl border border-slate-300 text-sm font-semibold text-slate-700"
              >
                Batal
              </button>
              <button
                type="button"
                onClick={() => logout()}
                className="flex-1 py-2.5 rounded-xl bg-red-600 hover:bg-red-700 text-white text-sm font-bold"
              >
                Keluar Akun
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
