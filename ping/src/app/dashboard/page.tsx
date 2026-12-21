import { redirect } from "next/navigation";
import { requireStaff } from "@/lib/auth";
import { getDict } from "@/lib/i18n/server";

export default async function DashboardHome() {
  const ctx = await requireStaff();
  const branch = ctx.branches.find((b) => b.is_active);
  if (branch) redirect(`/dashboard/queue/${branch.id}`);
  const d = await getDict();
  return <div className="p-8 text-muted">{d.queue.noBranches}</div>;
}
