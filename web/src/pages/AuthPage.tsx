import React, { useState } from 'react';
import { Lock, Mail, Phone, User, ArrowRight, CheckCircle2, AlertCircle } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

type AuthMode = 'login' | 'register' | 'forgot';

export const AuthPage: React.FC = () => {
  const { login, register, resetPassword } = useAuth();
  const [mode, setMode] = useState<AuthMode>('login');
  const [name, setName] = useState('');
  const [phone, setPhone] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setSuccessMsg(null);
    setSubmitting(true);
    try {
      if (mode === 'login') {
        await login(email, password);
      } else if (mode === 'register') {
        if (!name.trim()) throw new Error('Nama lengkap wajib diisi.');
        if (password.length < 6) throw new Error('Password minimal 6 karakter.');
        await register(name, email, password, phone);
      } else {
        if (!email.trim()) throw new Error('Masukkan alamat email Anda.');
        await resetPassword(email);
        setSuccessMsg('Link reset password sudah dikirim ke email Anda.');
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Terjadi kesalahan.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="min-h-screen bg-surface-bg flex flex-col lg:flex-row">
      {/* Left Hero Panel (Desktop) / Compact Banner (Mobile) */}
      <div className="bg-gradient-to-br from-brand-dark via-brand to-brand-light text-white p-6 sm:p-10 lg:w-5/12 lg:min-h-screen flex flex-col justify-between">
        <div>
          <div className="flex items-center gap-3">
            <img
              src={`${import.meta.env.BASE_URL}logo-resarean.png`}
              alt="Logo RESAREAN LOGAM"
              className="w-12 h-12 rounded-xl object-cover border border-white/20 shadow-md shrink-0"
            />
            <div>
              <h1 className="text-xl font-bold tracking-tight">RESAREAN LOGAM</h1>
              <p className="text-xs text-emerald-100/80">Web &amp; Android Terintegrasi</p>
            </div>
          </div>

          <div className="mt-8 lg:mt-16 max-w-md">
            <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-white/10 text-amber-300 text-xs font-semibold mb-4">
              Sinkronisasi Real-time Cloud
            </span>
            <h2 className="text-2xl sm:text-3xl lg:text-4xl font-bold leading-tight">
              Kelola Bisnis Besi Tua dari HP &amp; Laptop secara Bersamaan
            </h2>
            <p className="mt-3 text-sm sm:text-base text-emerald-100/90 leading-relaxed">
              Catat pembelian pemasok, penjualan ke pabrik dengan proteksi stok otomatis, pantau harga logam, hingga cetak laporan keuangan secara real-time.
            </p>
          </div>
        </div>

        <div className="hidden lg:grid grid-cols-2 gap-3 mt-10 pt-8 border-t border-white/15 text-xs text-emerald-100/90">
          <div className="bg-white/10 rounded-xl p-3">
            <p className="font-semibold text-white">1 Akun Semua Perangkat</p>
            <p className="mt-1 opacity-80">Login dengan email &amp; password yang sama seperti di aplikasi Android.</p>
          </div>
          <div className="bg-white/10 rounded-xl p-3">
            <p className="font-semibold text-white">Anti Stok Minus</p>
            <p className="mt-1 opacity-80">Validasi stok ketat otomatis menjaga akurasi penjualan pabrik.</p>
          </div>
        </div>
      </div>

      {/* Right Auth Form */}
      <div className="flex-1 flex items-center justify-center p-5 sm:p-8 lg:p-12">
        <div className="w-full max-w-md bg-white rounded-2xl shadow-sm border border-slate-200/80 p-6 sm:p-8">
          <div className="flex gap-1 p-1 bg-slate-100 rounded-xl mb-6">
            <button
              type="button"
              onClick={() => { setMode('login'); setError(null); setSuccessMsg(null); }}
              className={`flex-1 py-2 text-sm font-semibold rounded-lg transition ${
                mode === 'login' ? 'bg-white text-brand shadow-sm' : 'text-slate-600 hover:text-slate-900'
              }`}
            >
              Masuk
            </button>
            <button
              type="button"
              onClick={() => { setMode('register'); setError(null); setSuccessMsg(null); }}
              className={`flex-1 py-2 text-sm font-semibold rounded-lg transition ${
                mode === 'register' ? 'bg-white text-brand shadow-sm' : 'text-slate-600 hover:text-slate-900'
              }`}
            >
              Daftar Baru
            </button>
          </div>

          <h3 className="text-xl font-bold text-slate-900">
            {mode === 'login' && 'Selamat Datang Kembali'}
            {mode === 'register' && 'Buat Akun Baru'}
            {mode === 'forgot' && 'Reset Password'}
          </h3>
          <p className="text-sm text-slate-500 mt-1 mb-6">
            {mode === 'login' && 'Gunakan akun Android RESAREAN LOGAM Anda agar data langsung sinkron.'}
            {mode === 'register' && 'Data Anda otomatis tersinkron ke versi Android & Web.'}
            {mode === 'forgot' && 'Masukkan email terdaftar untuk menerima tautan pemulihan.'}
          </p>

          {error && (
            <div className="mb-4 flex items-start gap-2.5 rounded-xl bg-red-50 border border-red-200 p-3 text-sm text-red-700">
              <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" />
              <span>{error}</span>
            </div>
          )}

          {successMsg && (
            <div className="mb-4 flex items-start gap-2.5 rounded-xl bg-emerald-50 border border-emerald-200 p-3 text-sm text-emerald-800">
              <CheckCircle2 className="w-4 h-4 shrink-0 mt-0.5" />
              <span>{successMsg}</span>
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-4">
            {mode === 'register' && (
              <>
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1.5">Nama Lengkap / Pemilik</label>
                  <div className="relative">
                    <User className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                    <input
                      type="text"
                      required
                      value={name}
                      onChange={(e) => setName(e.target.value)}
                      placeholder="Contoh: Pak Budi"
                      className="w-full pl-10 pr-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand focus:ring-2 focus:ring-brand/20 outline-none"
                    />
                  </div>
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1.5">Nomor WhatsApp</label>
                  <div className="relative">
                    <Phone className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                    <input
                      type="tel"
                      value={phone}
                      onChange={(e) => setPhone(e.target.value)}
                      placeholder="0812xxxxxxxx"
                      className="w-full pl-10 pr-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand focus:ring-2 focus:ring-brand/20 outline-none"
                    />
                  </div>
                </div>
              </>
            )}

            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1.5">Email</label>
              <div className="relative">
                <Mail className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                <input
                  type="email"
                  required
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="nama@email.com"
                  className="w-full pl-10 pr-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand focus:ring-2 focus:ring-brand/20 outline-none"
                />
              </div>
            </div>

            {mode !== 'forgot' && (
              <div>
                <div className="flex items-center justify-between mb-1.5">
                  <label className="block text-xs font-semibold text-slate-700">Password</label>
                  {mode === 'login' && (
                    <button
                      type="button"
                      onClick={() => { setMode('forgot'); setError(null); }}
                      className="text-xs font-medium text-brand hover:underline"
                    >
                      Lupa password?
                    </button>
                  )}
                </div>
                <div className="relative">
                  <Lock className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                  <input
                    type="password"
                    required
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    placeholder="Minimal 6 karakter"
                    className="w-full pl-10 pr-3.5 py-2.5 text-sm rounded-xl border border-slate-300 focus:border-brand focus:ring-2 focus:ring-brand/20 outline-none"
                  />
                </div>
              </div>
            )}

            <button
              type="submit"
              disabled={submitting}
              className="w-full mt-2 py-2.5 px-4 rounded-xl bg-brand hover:bg-brand-light text-white font-semibold text-sm flex items-center justify-center gap-2 transition disabled:opacity-60"
            >
              <span>
                {submitting
                  ? 'Memproses...'
                  : mode === 'login'
                  ? 'Masuk ke Dashboard'
                  : mode === 'register'
                  ? 'Daftar Sekarang'
                  : 'Kirim Link Reset'}
              </span>
              {!submitting && <ArrowRight className="w-4 h-4" />}
            </button>

            {mode === 'forgot' && (
              <button
                type="button"
                onClick={() => setMode('login')}
                className="w-full text-center text-xs font-medium text-slate-600 hover:text-brand py-1"
              >
                Kembali ke halaman Masuk
              </button>
            )}
          </form>
        </div>
      </div>
    </div>
  );
};
