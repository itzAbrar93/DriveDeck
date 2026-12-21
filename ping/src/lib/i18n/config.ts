import en, { type Dict } from "./en";
import ar from "./ar";

export const LOCALES = ["ar", "en"] as const;
export type Locale = (typeof LOCALES)[number];
export const LOCALE_COOKIE = "ping_locale";
export const THEME_COOKIE = "ping_theme";

export const dictionaries: Record<Locale, Dict> = { en, ar };

export function isLocale(v: unknown): v is Locale {
  return v === "ar" || v === "en";
}

/** Simple "{name}" interpolation. */
export function fmt(template: string, vars: Record<string, string | number>): string {
  return template.replace(/\{(\w+)\}/g, (m, k) => (k in vars ? String(vars[k]) : m));
}

export type { Dict };
