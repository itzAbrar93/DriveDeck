import { notFound } from "next/navigation";
import { requireStaff, isOperational } from "@/lib/auth";
import { createUserClient } from "@/lib/supabase/server";
import { SESSION_COLUMNS, type QueueSession } from "@/lib/types";
import { providerStatus } from "@/lib/notifications/registry";
import { DEFAULT_TEMPLATES } from "@/lib/notifications/templates";
import { serverEnv } from "@/lib/env";
import { isoHoursAgo } from "@/lib/time";
import { QueueBoard } from "@/components/queue/queue-board";

export const metadata = { title: "Queue" };

export default async function QueuePage({ params }: PageProps<"/dashboard/queue/[branchId]">) {
  const { branchId } = await params;
  const ctx = await requireStaff();
  const branch = ctx.branches.find((b) => b.id === branchId);
  if (!branch) notFound();

  const supabase = await createUserClient();
  const since = isoHoursAgo(36);
  const [{ data: sessions }, { data: tpl }] = await Promise.all([
    supabase.from("queue_sessions").select(SESSION_COLUMNS).eq("branch_id", branchId).gte("created_at", since).order("sort_key").limit(1000),
    supabase.from("notification_templates").select("body").eq("organization_id", ctx.org.id).eq("template_key", "waiting_link").eq("locale", ctx.org.default_locale).maybeSingle(),
  ]);
  const providers = providerStatus();
  const features = ctx.subscription.plan.features ?? {};

  return (
    <QueueBoard
      branch={branch}
      branches={ctx.branches.filter((b) => b.is_active).map((b) => ({ id: b.id, name: b.name }))}
      initial={(sessions ?? []) as unknown as QueueSession[]}
      canManage={ctx.role !== "receptionist"}
      operational={isOperational(ctx.subscription.state)}
      orgName={ctx.org.name}
      linkTemplate={tpl?.body ?? DEFAULT_TEMPLATES.waiting_link[ctx.org.default_locale]}
      channels={{ sms: !!providers.sms && !!features.sms, whatsapp: !!providers.whatsapp && !!features.whatsapp, smsLive: !!providers.sms?.live, whatsappLive: !!providers.whatsapp?.live }}
      registrationUrl={`${serverEnv.appUrl}/q/${branch.public_key}`}
    />
  );
}
