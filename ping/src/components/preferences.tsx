"use client";
import { useRouter } from "next/navigation";
import { Languages, Moon, Sun } from "lucide-react";
import { useDict } from "@/lib/i18n/client";
import { cn } from "@/lib/utils";

function setCookie(name: string, value: string) {
  document.cookie = `${name}=${value}; path=/; max-age=31536000; samesite=lax`;
}

export function LanguageToggle({ className }: { className?: string }) {
  const d = useDict();
  const router = useRouter();
  const next = d.meta.locale === "ar" ? "en" : "ar";
  return (
    <button
      type="button"
      className={cn("inline-flex h-9 items-center gap-1.5 rounded-lg px-2.5 text-sm font-medium hover:bg-surface-2", className)}
      onClick={() => {
        setCookie("ping_locale", next);
        router.refresh();
      }}
      aria-label={d.common.language}
    >
      <Languages className="h-4 w-4" />
      {next === "ar" ? "العربية" : "English"}
    </button>
  );
}

export function ThemeToggle({ className }: { className?: string }) {
  const d = useDict();
  return (
    <button
      type="button"
      className={cn("inline-flex h-9 w-9 items-center justify-center rounded-lg hover:bg-surface-2", className)}
      aria-label={d.common.theme}
      onClick={() => {
        const dark = !document.documentElement.classList.contains("dark");
        document.documentElement.classList.toggle("dark", dark);
        setCookie("ping_theme", dark ? "dark" : "light");
      }}
    >
      <Sun className="hidden h-4 w-4 dark:block" />
      <Moon className="h-4 w-4 dark:hidden" />
    </button>
  );
}
