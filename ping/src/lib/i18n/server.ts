import "server-only";
import { cookies, headers } from "next/headers";
import { dictionaries, isLocale, LOCALE_COOKIE, THEME_COOKIE, type Locale } from "./config";

export async function getLocale(): Promise<Locale> {
  const c = (await cookies()).get(LOCALE_COOKIE)?.value;
  if (isLocale(c)) return c;
  const accept = (await headers()).get("accept-language") || "";
  const first = accept.split(",")[0]?.trim().slice(0, 2).toLowerCase();
  return first === "en" ? "en" : "ar";
}

export async function getDict() {
  return dictionaries[await getLocale()];
}

export async function getTheme(): Promise<"light" | "dark" | "system"> {
  const v = (await cookies()).get(THEME_COOKIE)?.value;
  return v === "light" || v === "dark" ? v : "system";
}
