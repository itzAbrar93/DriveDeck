import "server-only";
import { cache } from "react";
import { cookies } from "next/headers";
import { redirect } from "next/navigation";
import { createUserClient } from "@/lib/supabase/server";
import type { Branch, OrgRole, Organization, Plan, SubscriptionState } from "@/lib/types";

export const ORG_COOKIE = "ping_org";

export const getUser = cache(async () => {
  const supabase = await createUserClient();
  const { data } = await supabase.auth.getUser();
  return data.user ?? null;
});

export const isPlatformAdmin = cache(async () => {
  const user = await getUser();
  if (!user) return false;
  const supabase = await createUserClient();
  const { data } = await supabase.from("platform_admins").select("user_id").eq("user_id", user.id).maybeSingle();
  return !!data;
});

export interface StaffContext {
  user: { id: string; email: string | null; name: string | null };
  org: Organization;
  role: OrgRole;
  memberships: { organization_id: string; role: OrgRole; name: string }[];
  branches: Branch[];
  subscription: {
    state: SubscriptionState;
    status: string;
    trial_ends_at: string | null;
    current_period_end: string | null;
    billing_interval: string;
    plan: Plan;
  };
  isPlatformAdmin: boolean;
}

/**
 * Loads the signed-in staff member's organization context. All reads go through RLS,
 * so the result only contains what this user may see.
 */
export const getStaffContext = cache(async (): Promise<StaffContext | null> => {
  const user = await getUser();
  if (!user) return null;
  const supabase = await createUserClient();

  const { data: memberships } = await supabase
    .from("organization_memberships")
    .select("organization_id, role, organizations(name)")
    .eq("user_id", user.id)
    .eq("is_active", true);

  const list = (memberships ?? []).map((m) => ({
    organization_id: m.organization_id as string,
    role: m.role as OrgRole,
    name: (m.organizations as unknown as { name: string } | null)?.name ?? "",
  }));
  if (list.length === 0) return null;

  const preferred = (await cookies()).get(ORG_COOKIE)?.value;
  const current = list.find((m) => m.organization_id === preferred) ?? list[0];

  const [{ data: org }, { data: branches }, { data: sub }, { data: state }, { data: profile }, admin] = await Promise.all([
    supabase.from("organizations").select("*").eq("id", current.organization_id).single(),
    supabase.from("branches").select("*").eq("organization_id", current.organization_id).order("created_at"),
    supabase.from("subscriptions").select("*, subscription_plans(*)").eq("organization_id", current.organization_id).maybeSingle(),
    supabase.rpc("subscription_state", { p_org: current.organization_id }),
    supabase.from("profiles").select("full_name").eq("id", user.id).maybeSingle(),
    isPlatformAdmin(),
  ]);
  if (!org || !sub) return null;

  return {
    user: { id: user.id, email: user.email ?? null, name: profile?.full_name ?? null },
    org: org as Organization,
    role: current.role,
    memberships: list,
    branches: (branches ?? []) as Branch[],
    subscription: {
      state: state as SubscriptionState,
      status: sub.status,
      trial_ends_at: sub.trial_ends_at,
      current_period_end: sub.current_period_end,
      billing_interval: sub.billing_interval,
      plan: sub.subscription_plans as unknown as Plan,
    },
    isPlatformAdmin: admin,
  };
});

export async function requireStaff(): Promise<StaffContext> {
  const user = await getUser();
  if (!user) redirect("/login");
  const ctx = await getStaffContext();
  if (!ctx) {
    if (await isPlatformAdmin()) redirect("/admin");
    redirect("/onboarding");
  }
  return ctx;
}

export async function requireManager(): Promise<StaffContext> {
  const ctx = await requireStaff();
  if (ctx.role === "receptionist") redirect("/dashboard");
  return ctx;
}

export async function requireOwner(): Promise<StaffContext> {
  const ctx = await requireStaff();
  if (ctx.role !== "owner") redirect("/dashboard");
  return ctx;
}

export async function requirePlatformAdmin() {
  const user = await getUser();
  if (!user) redirect("/login?next=/admin");
  if (!(await isPlatformAdmin())) redirect("/dashboard");
  return user;
}

export function isOperational(state: SubscriptionState) {
  return state !== "expired" && state !== "suspended";
}
