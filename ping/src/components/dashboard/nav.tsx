"use client";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useState } from "react";
import { BarChart3, Building2, CreditCard, LayoutList, LogOut, Menu, Settings2, Shield, Users, X } from "lucide-react";
import { useDict } from "@/lib/i18n/client";
import { PingLogo } from "@/components/brand/logo";
import { LanguageToggle, ThemeToggle } from "@/components/preferences";
import type { OrgRole } from "@/lib/types";
import { cn } from "@/lib/utils";

export function DashboardNav({ orgName, role, userName, isPlatformAdmin, orgs, currentOrg, firstBranch }: {
  orgName: string; role: OrgRole; userName: string; isPlatformAdmin: boolean; orgs: { id: string; name: string }[]; currentOrg: string; firstBranch: string | null;
}) {
  const d = useDict();
  const path = usePathname();
  const router = useRouter();
  const [open, setOpen] = useState(false);
  const items = [
    { href: firstBranch ? `/dashboard/queue/${firstBranch}` : "/dashboard", match: "/dashboard/queue", label: d.nav.queue, icon: LayoutList, show: true },
    { href: "/dashboard/analytics", match: "/dashboard/analytics", label: d.nav.analytics, icon: BarChart3, show: role !== "receptionist" },
    { href: "/dashboard/branches", match: "/dashboard/branches", label: d.nav.branches, icon: Building2, show: role !== "receptionist" },
    { href: "/dashboard/staff", match: "/dashboard/staff", label: d.nav.staff, icon: Users, show: role === "owner" },
    { href: "/dashboard/business", match: "/dashboard/business", label: d.nav.business, icon: Settings2, show: role === "owner" },
    { href: "/dashboard/billing", match: "/dashboard/billing", label: d.nav.billing, icon: CreditCard, show: role === "owner" },
    { href: "/admin", match: "/admin", label: d.nav.admin, icon: Shield, show: isPlatformAdmin },
  ].filter((i) => i.show);

  const links = (
    <nav className="flex flex-col gap-1">
      {items.map((i) => {
        const active = path.startsWith(i.match);
        return (
          <Link key={i.href} href={i.href} onClick={() => setOpen(false)} className={cn("flex items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-medium", active ? "bg-fg text-bg" : "text-fg hover:bg-surface-2")}>
            <i.icon className="h-[18px] w-[18px]" /> {i.label}
          </Link>
        );
      })}
    </nav>
  );

  const footer = (
    <div className="space-y-3 border-t border-border pt-3">
      {orgs.length > 1 && (
        <select
          aria-label="Organization"
          className="h-9 w-full rounded-lg border border-border bg-surface px-2 text-sm"
          value={currentOrg}
          onChange={(e) => {
            document.cookie = `ping_org=${e.target.value}; path=/; max-age=31536000; samesite=lax`;
            router.push("/dashboard");
            router.refresh();
          }}
        >
          {orgs.map((o) => <option key={o.id} value={o.id}>{o.name}</option>)}
        </select>
      )}
      <div className="px-1 text-xs text-muted">
        {d.nav.signedInAs}
        <div className="truncate text-sm font-medium text-fg">{userName}</div>
        <div>{d.roles[role]}</div>
      </div>
      <div className="flex items-center gap-1">
        <LanguageToggle />
        <ThemeToggle />
        <form action="/auth/signout" method="post" className="ms-auto">
          <button type="submit" className="inline-flex h-9 w-9 items-center justify-center rounded-lg hover:bg-surface-2" aria-label={d.common.signOut} title={d.common.signOut}>
            <LogOut className="h-4 w-4" />
          </button>
        </form>
      </div>
    </div>
  );

  return (
    <>
      <header className="sticky top-0 z-30 flex items-center justify-between border-b border-border bg-bg/90 px-4 py-2.5 backdrop-blur lg:hidden">
        <Link href="/dashboard"><PingLogo size={24} /></Link>
        <span className="truncate px-3 text-sm font-semibold">{orgName}</span>
        <button type="button" onClick={() => setOpen(true)} className="rounded-lg p-2 hover:bg-surface-2" aria-label="Menu"><Menu className="h-5 w-5" /></button>
      </header>
      {open && (
        <div className="fixed inset-0 z-40 lg:hidden" role="dialog" aria-modal="true">
          <div className="absolute inset-0 bg-black/40" onClick={() => setOpen(false)} />
          <div className="absolute inset-y-0 start-0 flex w-72 flex-col gap-4 bg-bg p-4">
            <div className="flex items-center justify-between"><PingLogo size={24} /><button type="button" onClick={() => setOpen(false)} className="rounded-lg p-2 hover:bg-surface-2" aria-label={d.common.close}><X className="h-5 w-5" /></button></div>
            <div className="text-sm font-semibold">{orgName}</div>
            {links}
            <div className="flex-1" />
            {footer}
          </div>
        </div>
      )}
      <aside className="sticky top-0 hidden h-dvh w-60 shrink-0 flex-col gap-5 border-e border-border bg-surface px-3 py-4 lg:flex">
        <Link href="/dashboard" className="px-2"><PingLogo size={26} /></Link>
        <div className="truncate px-2 text-sm font-semibold">{orgName}</div>
        {links}
        <div className="flex-1" />
        {footer}
      </aside>
    </>
  );
}
