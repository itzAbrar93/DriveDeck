import { requireOwner } from "@/lib/auth";
import { createUserClient } from "@/lib/supabase/server";
import { getDict } from "@/lib/i18n/server";
import { fmt } from "@/lib/i18n/config";
import type { OrgRole } from "@/lib/types";
import { StaffManager, type StaffRow } from "./staff-manager";

export const metadata = { title: "Staff" };

export default async function StaffPage() {
  const ctx = await requireOwner();
  const d = await getDict();
  const supabase = await createUserClient();
  const [{ data: members }, { data: bms }] = await Promise.all([
    supabase.from("organization_memberships").select("user_id, role, is_active, created_at").eq("organization_id", ctx.org.id).order("created_at"),
    supabase.from("branch_memberships").select("user_id, branch_id").eq("organization_id", ctx.org.id),
  ]);
  const ids = (members ?? []).map((m) => m.user_id);
  const { data: profiles } = ids.length ? await supabase.from("profiles").select("id, full_name, email").in("id", ids) : { data: [] };
  const rows: StaffRow[] = (members ?? []).map((m) => {
    const p = profiles?.find((x) => x.id === m.user_id);
    return {
      userId: m.user_id,
      name: p?.full_name ?? null,
      email: p?.email ?? null,
      role: m.role as OrgRole,
      active: m.is_active,
      branches: (bms ?? []).filter((b) => b.user_id === m.user_id).map((b) => b.branch_id),
      isSelf: m.user_id === ctx.user.id,
    };
  });
  const used = rows.filter((r) => r.active).length;
  return (
    <div className="mx-auto max-w-5xl space-y-6 p-4 lg:p-8">
      <div>
        <h1 className="text-2xl font-extrabold">{d.staff.title}</h1>
        <p className="text-sm text-muted">{fmt(d.staff.usage, { used, max: ctx.subscription.plan.max_staff })}</p>
      </div>
      <StaffManager rows={rows} branches={ctx.branches.map((b) => ({ id: b.id, name: b.name }))} atLimit={used >= ctx.subscription.plan.max_staff} />
    </div>
  );
}
