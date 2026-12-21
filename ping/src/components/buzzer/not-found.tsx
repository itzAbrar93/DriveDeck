"use client";
import { LinkIcon } from "lucide-react";
import { useDict } from "@/lib/i18n/client";
import { PingLogo } from "@/components/brand/logo";

export function BuzzerNotFound() {
  const d = useDict();
  return (
    <main className="mx-auto flex w-full max-w-md flex-1 flex-col items-center justify-center gap-4 p-6 text-center">
      <div className="rounded-full bg-surface-2 p-4"><LinkIcon className="h-8 w-8 text-muted" /></div>
      <h1 className="text-2xl font-bold">{d.buzzer.notFoundTitle}</h1>
      <p className="text-muted">{d.buzzer.notFoundBody}</p>
      <div className="mt-8 opacity-70"><PingLogo size={22} /></div>
    </main>
  );
}
