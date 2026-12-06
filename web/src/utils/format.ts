import { ScrapCategory } from '../types/models';

export function formatRupiah(value: number): string {
  const safe = Number.isFinite(value) ? value : 0;
  return new Intl.NumberFormat('id-ID', {
    style: 'currency',
    currency: 'IDR',
    minimumFractionDigits: 0,
    maximumFractionDigits: 0,
  }).format(Math.round(safe));
}

export function formatWeight(kg: number): string {
  const safe = Number.isFinite(kg) ? kg : 0;
  const formatted = new Intl.NumberFormat('id-ID', {
    minimumFractionDigits: 0,
    maximumFractionDigits: 2,
  }).format(safe);
  return `${formatted} kg`;
}

export function formatDateTime(epochMs: number): string {
  if (!epochMs) return '-';
  return new Intl.DateTimeFormat('id-ID', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(epochMs));
}

export function formatDate(epochMs: number): string {
  if (!epochMs) return '-';
  return new Intl.DateTimeFormat('id-ID', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  }).format(new Date(epochMs));
}

export function formatDateInput(date: Date): string {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function toEpochMillis(val: unknown, fallback = Date.now()): number {
  if (typeof val === 'number' && Number.isFinite(val)) return val;
  if (val && typeof val === 'object') {
    const maybeTs = val as { toMillis?: () => number; seconds?: number };
    if (typeof maybeTs.toMillis === 'function') return maybeTs.toMillis();
    if (typeof maybeTs.seconds === 'number') return maybeTs.seconds * 1000;
  }
  return fallback;
}

export function generateId(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return `${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
}

export function generateReceiptNumber(time = Date.now()): string {
  const d = new Date(time);
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  const suffix = Math.floor(1000 + Math.random() * 9000);
  return `SCR-${y}${m}${day}-${suffix}`;
}

export function mapMaterialToCategory(materialName: string): ScrapCategory {
  const nameLower = materialName.toLowerCase();
  if (nameLower.includes('tembaga')) return 'TEMBAGA';
  if (nameLower.includes('kuningan')) return 'KUNINGAN';
  if (nameLower.includes('aluminium') || nameLower.includes('almunium')) return 'ALUMINIUM';
  if (nameLower.includes('timah')) return 'TIMAH';
  if (nameLower.includes('stainless')) return 'STAINLESS_STEEL';
  if (nameLower.includes('zinc') || nameLower.includes('seng')) return 'ZINC';
  if (nameLower.includes('beton')) return 'BESI_BETON';
  if (nameLower.includes('plat')) return 'BESI_PLAT';
  if (nameLower.includes('besi') || nameLower.includes('super') || nameLower.includes('campur')) return 'BESI_TUA';
  return 'LAINNYA';
}

export const CATEGORY_LABELS: Record<string, string> = {
  TEMBAGA: 'Tembaga',
  KUNINGAN: 'Kuningan',
  ALUMINIUM: 'Aluminium',
  TIMAH: 'Timah',
  STAINLESS_STEEL: 'Stainless Steel',
  ZINC: 'Zinc / Seng',
  BESI_BETON: 'Besi Beton',
  BESI_PLAT: 'Besi Plat',
  BESI_TUA: 'Besi Tua',
  LAINNYA: 'Lainnya',
};

export function parseFirebaseError(err: unknown): string {
  const msg = err instanceof Error ? err.message : String(err || 'Terjadi kesalahan');
  const lower = msg.toLowerCase();
  if (
    lower.includes('invalid-credential') ||
    lower.includes('wrong-password') ||
    lower.includes('invalid_login_credentials')
  ) {
    return 'Email atau password salah. Silakan periksa kembali.';
  }
  if (lower.includes('invalid-email')) return 'Format email tidak valid.';
  if (lower.includes('user-not-found')) return 'Akun tidak ditemukan. Silakan daftar terlebih dahulu.';
  if (lower.includes('email-already-in-use')) return 'Email sudah digunakan oleh akun lain.';
  if (lower.includes('weak-password')) return 'Password terlalu lemah (minimal 6 karakter).';
  if (lower.includes('network-request-failed')) return 'Tidak ada koneksi internet. Periksa jaringan Anda.';
  if (lower.includes('too-many-requests')) return 'Terlalu banyak percobaan gagal. Coba beberapa saat lagi.';
  if (lower.includes('permission-denied')) return 'Akses ditolak oleh Firestore Security Rules.';
  return msg;
}
