import Link from "next/link";
import { ChevronRight, Pause, Play } from "lucide-react";
import { requireManager } from "@/lib/auth";
import { getDict } from "@/lib/i18n/server";
import { Card, CardBody, CardHeader, Badge } from "@/components/ui/card";
import { AddBranchForm } from "./add-form";

export const metadata = { title: "Branches" };

export default async function BranchesPage() {
  const ctx = await requireManager();
  const d = await getDict();
  const active = ctx.branches.filter((b) => b.is_active).length;
  const atLimit = active >= ctx.subscription.plan.max_branches;
  return (
    <div className="mx-auto max-w-4xl space-y-6 p-4 lg:p-8">
      <h1 className="text-2xl font-extrabold">{d.branches.title}</h1>
      <Card>
        <CardHeader title={d.branches.title} description={`${active} / ${ctx.subscription.plan.max_branches}`} />
        <ul className="divide-y divide-border">
          {ctx.branches.map((b) => (
            <li key={b.id}>
              <Link href={`/dashboard/branches/${b.id}`} className="flex items-center gap-3 px-5 py-4 hover:bg-surface-2">
                <div className="min-w-0 flex-1">
                  <div className="font-semibold">{b.name}</div>
                  {b.address && <div className="truncate text-sm text-muted">{b.address}</div>}
                </div>
                {!b.is_active && <Badge className="bg-st-cancelled/12 text-st-cancelled">{d.common.inactive}</Badge>}
                {b.is_active && (b.accepting_customers ? <Play className="h-4 w-4 text-st-arrived" /> : <Pause className="h-4 w-4 text-st-postponed" />)}
                <ChevronRight className="h-4 w-4 text-muted rtl:rotate-180" />
              </Link>
            </li>
          ))}
        </ul>
        {ctx.role === "owner" && (
          <CardBody className="border-t border-border">
            {atLimit ? <p className="text-sm text-muted">{d.branches.limitReached}</p> : <AddBranchForm orgId={ctx.org.id} />}
          </CardBody>
        )}
      </Card>
    </div>
  );
}
