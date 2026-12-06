export interface ThemePreset {
  id: string;
  label: string;
  hex: string;
  rgb: string;
  darkRgb: string;
  lightRgb: string;
  softRgb: string;
}

export const THEME_PRESETS: ThemePreset[] = [
  { id: 'emerald', label: 'Hijau Default', hex: '#1F4E3D', rgb: '31 78 61', darkRgb: '20 56 43', lightRgb: '46 107 79', softRgb: '232 245 233' },
  { id: 'red', label: 'Merah', hex: '#D32F2F', rgb: '211 47 47', darkRgb: '154 27 27', lightRgb: '229 57 53', softRgb: '254 226 226' },
  { id: 'blue', label: 'Biru', hex: '#1976D2', rgb: '25 118 210', darkRgb: '13 71 161', lightRgb: '33 150 243', softRgb: '227 242 253' },
  { id: 'purple', label: 'Ungu', hex: '#7B1FA2', rgb: '123 31 162', darkRgb: '74 20 140', lightRgb: '156 39 176', softRgb: '243 229 245' },
  { id: 'deepOrange', label: 'Oranye', hex: '#E64A19', rgb: '230 74 25', darkRgb: '191 54 12', lightRgb: '255 87 34', softRgb: '251 233 231' },
  { id: 'teal', label: 'Teal', hex: '#00796B', rgb: '0 121 107', darkRgb: '0 77 64', lightRgb: '0 150 136', softRgb: '224 242 241' },
  { id: 'blueGrey', label: 'Biru Abu', hex: '#455A64', rgb: '69 90 100', darkRgb: '38 50 56', lightRgb: '96 125 139', softRgb: '236 239 241' },
  { id: 'indigo', label: 'Indigo', hex: '#3F51B5', rgb: '63 81 181', darkRgb: '40 53 147', lightRgb: '92 107 192', softRgb: '232 234 246' },
  { id: 'green', label: 'Hijau Cerah', hex: '#2E7D32', rgb: '46 125 50', darkRgb: '27 94 32', lightRgb: '67 160 71', softRgb: '232 245 233' },
  { id: 'brown', label: 'Cokelat', hex: '#5D4037', rgb: '93 64 55', darkRgb: '62 39 35', lightRgb: '121 85 72', softRgb: '239 235 233' },
];

const KEY_THEME = 'resarean_theme_id';
const KEY_DARK = 'resarean_dark_mode';
const KEY_NOTIF = 'resarean_notif_enabled';

export function getSavedThemeId(): string {
  return localStorage.getItem(KEY_THEME) || 'emerald';
}

export function getSavedDarkMode(): boolean {
  return localStorage.getItem(KEY_DARK) === 'true';
}

export function getSavedNotifEnabled(): boolean {
  const val = localStorage.getItem(KEY_NOTIF);
  return val === null ? true : val === 'true';
}

export function applyThemePreset(id: string) {
  const preset = THEME_PRESETS.find((t) => t.id === id) || THEME_PRESETS[0];
  const root = document.documentElement;
  root.style.setProperty('--brand', preset.rgb);
  root.style.setProperty('--brand-dark', preset.darkRgb);
  root.style.setProperty('--brand-light', preset.lightRgb);
  root.style.setProperty('--brand-soft', preset.softRgb);
  localStorage.setItem(KEY_THEME, preset.id);
}

export function applyDarkMode(enabled: boolean) {
  document.documentElement.classList.toggle('dark', enabled);
  localStorage.setItem(KEY_DARK, String(enabled));
}

export function saveNotifEnabled(enabled: boolean) {
  localStorage.setItem(KEY_NOTIF, String(enabled));
}

export function initSavedAppearance() {
  applyThemePreset(getSavedThemeId());
  applyDarkMode(getSavedDarkMode());
}
