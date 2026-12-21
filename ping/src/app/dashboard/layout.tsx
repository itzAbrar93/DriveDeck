import { requireStaff } from "@/lib/auth";
import { getDict } from "@/lib/i18n/server";
import { fmt } from "@/lib/i18n/config";
import { daysUntil } from "@/lib/time";
import { DashboardNav } from "@/components/dashboard/nav";
import { createServiceClient } from "@/lib/supabase/server";

export default async function DashboardLayout({ children }: LayoutProps<"/dashboard">) {
  const ctx = await requireStaff();
  const d = await getDict();
  const st = ctx.subscription.state;
  let banner: { tone: "info" | "warn" | "error"; text: string } | null = null;
  if (st === "trialing" && ctx.subscription.trial_ends_at) {
    const days = daysUntil(ctx.subscription.trial_ends_at);
    if (days <= 7) banner = { tone: "info", text: fmt(d.banner.trialing, { n: days }) };
  } else if (st === "grace") banner = { tone: "warn", text: d.banner.grace };
  else if (st === "past_due") banner = { tone: "warn", text: d.banner.past_due };
  else if (st === "expired") banner = { tone: "error", text: d.banner.expired };
  else if (st === "suspended") banner = { tone: "error", text: d.banner.suspended };

  // platform_settings is admin-only under RLS; read just this one public key server-side.
  const { data: maint } = await createServiceClient().from("platform_settings").select("value").eq("key", "maintenance_banner").maybeSingle();
  const maintenance = typeof maint?.value === "string" ? maint.value.trim() : "";

  return (
    <div className="flex min-h-dvh flex-col lg:flex-row">
      <DashboardNav
        orgName={ctx.org.name}
        role={ctx.role}
        userName={ctx.user.name || ctx.user.email || ""}
        isPlatformAdmin={ctx.isPlatformAdmin}
        orgs={ctx.memberships.map((m) => ({ id: m.organization_id, name: m.name }))}
        currentOrg={ctx.org.id}
        firstBranch={ctx.branches.find((b) => b.is_active)?.id ?? null}
      />
      <div className="flex min-w-0 flex-1 flex-col">
        {maintenance && <div role="status" className="border-b border-border bg-surface px-4 py-2 text-sm">{maintenance}</div>}
        {banner && (
          <div role="status" className={banner.tone === "error" ? "bg-st-no-show px-4 py-2 text-sm font-medium text-white" : banner.tone === "warn" ? "bg-st-postponed px-4 py-2 text-sm font-medium text-white" : "bg-fg px-4 py-2 text-sm font-medium text-bg"}>
            {banner.text}
          </div>
        )}
        <main className="flex-1">{children}</main>
      </div>
    </div>
  );
}
