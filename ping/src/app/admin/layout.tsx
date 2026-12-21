import Link from "next/link";
import { requirePlatformAdmin } from "@/lib/auth";
import { getDict } from "@/lib/i18n/server";
import { PingLogo } from "@/components/brand/logo";
import { LanguageToggle, ThemeToggle } from "@/components/preferences";

export default async function AdminLayout({ children }: LayoutProps<"/admin">) {
  await requirePlatformAdmin();
  const d = await getDict();
  const links = [
    ["/admin", d.admin.overview],
    ["/admin/organizations", d.admin.organizations],
    ["/admin/plans", d.admin.plans],
    ["/admin/settings", d.admin.settings],
    ["/admin/logs", d.admin.logs],
    ["/admin/health", d.admin.health],
  ];
  return (
    <div className="min-h-dvh">
      <header className="border-b border-border bg-fg text-bg">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center gap-4 px-4 py-3">
          <Link href="/admin" className="flex items-center gap-2 font-bold"><span className="rounded-lg bg-bg px-1.5 py-1 text-fg"><PingLogo size={20} /></span>{d.admin.title}</Link>
          <nav className="flex flex-wrap gap-1 text-sm">
            {links.map(([href, label]) => <Link key={href} href={href} className="rounded-lg px-2.5 py-1.5 hover:bg-white/10">{label}</Link>)}
          </nav>
          <div className="ms-auto flex items-center gap-1 [&_button]:text-bg [&_button:hover]:bg-white/10">
            <Link href="/dashboard" className="rounded-lg px-2.5 py-1.5 text-sm hover:bg-white/10">↩ {d.nav.queue}</Link>
            <LanguageToggle /><ThemeToggle />
          </div>
        </div>
      </header>
      <main className="mx-auto max-w-6xl p-4 lg:p-8">{children}</main>
    </div>
  );
}
