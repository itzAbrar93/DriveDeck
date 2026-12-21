/**
 * Normalizes a phone number to E.164-like digits. Saudi local formats (05xxxxxxxx, 5xxxxxxxx)
 * become +9665xxxxxxxx. Returns null for empty input and undefined for invalid input.
 */
export function normalizePhone(input: string | null | undefined, defaultCountry = "966"): string | null | undefined {
  if (input == null) return null;
  let s = input.replace(/[\s()\-.]/g, "");
  // Arabic-Indic and Eastern Arabic-Indic digits
  s = s.replace(/[٠-٩]/g, (d) => String(d.charCodeAt(0) - 0x0660)).replace(/[۰-۹]/g, (d) => String(d.charCodeAt(0) - 0x06f0));
  if (s === "") return null;
  if (s.startsWith("00")) s = "+" + s.slice(2);
  if (!s.startsWith("+")) {
    if (defaultCountry === "966" && /^05\d{8}$/.test(s)) s = "+966" + s.slice(1);
    else if (defaultCountry === "966" && /^5\d{8}$/.test(s)) s = "+966" + s;
    else if (/^\d{6,15}$/.test(s)) s = "+" + s;
  }
  return /^\+[1-9]\d{6,14}$/.test(s) ? s : undefined;
}

/** wa.me requires digits only. */
export function waDigits(phone: string): string {
  return phone.replace(/\D/g, "");
}
