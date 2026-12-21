export function since(iso: string | null, now: number, d: { min: string; sec: string }): string {
  if (!iso) return "";
  const s = Math.max(0, Math.floor((now - new Date(iso).getTime()) / 1000));
  if (s < 60) return `${s}${d.sec}`;
  const m = Math.floor(s / 60);
  if (m < 60) return `${m}${d.min}`;
  const h = Math.floor(m / 60);
  return `${h}h ${m % 60}${d.min}`;
}

export function clock(iso: string | null, locale: string) {
  if (!iso) return "";
  return new Date(iso).toLocaleTimeString(locale === "ar" ? "ar-SA-u-nu-latn" : "en-GB", { hour: "2-digit", minute: "2-digit" });
}
