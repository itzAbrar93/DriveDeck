"use server";

import { revalidatePath } from "next/cache";
import { z } from "zod";
import { createServiceClient, createUserClient } from "@/lib/supabase/server";
import { errorCode } from "@/lib/errors";
import { getStaffContext } from "@/lib/auth";
import { serverEnv } from "@/lib/env";

export type StaffState = { error?: string; ok?: boolean } | null;

const addSchema = z.object({
  email: z.email().max(200),
  fullName: z.string().trim().min(1).max(120),
  role: z.enum(["manager", "receptionist"]),
  password: z.string().min(8).max(200),
  branches: z.array(z.uuid()).max(500),
});

async function assertOwner() {
  const ctx = await getStaffContext();
  if (!ctx || ctx.role !== "owner") throw new Error("forbidden");
  return ctx;
}

export async function addStaff(_: StaffState, form: FormData): Promise<StaffState> {
  let ctx;
  try {
    ctx = await assertOwner();
  } catch {
    return { error: "forbidden" };
  }
  const parsed = addSchema.safeParse({
    email: form.get("email"),
    fullName: form.get("fullName"),
    role: form.get("role"),
    password: form.get("password"),
    branches: form.getAll("branches"),
  });
  if (!parsed.success) return { error: parsed.error.issues.some((i) => i.path[0] === "password") ? "weak_password" : "invalid_input" };
  const input = parsed.data;

  // Plan limit is enforced again inside upsert_staff_member; check first to avoid orphan accounts.
  const supabase = await createUserClient();
  const { count } = await supabase.from("organization_memberships").select("id", { count: "exact", head: true }).eq("organization_id", ctx.org.id).eq("is_active", true);
  if ((count ?? 0) >= ctx.subscription.plan.max_staff) return { error: "plan_limit_staff" };

  const admin = createServiceClient();
  const { data: existing } = await admin.rpc("service_find_user_by_email", { p_email: input.email });
  let userId = existing as string | null;
  if (!userId) {
    const { data, error } = await admin.auth.admin.createUser({
      email: input.email,
      password: input.password,
      email_confirm: true,
      user_metadata: { full_name: input.fullName, locale: ctx.org.default_locale },
    });
    if (error || !data.user) return { error: "invalid_input" };
    userId = data.user.id;
  }
  const { error } = await supabase.rpc("upsert_staff_member", { p_org: ctx.org.id, p_user: userId, p_role: input.role, p_branch_ids: input.branches, p_active: true });
  if (error) return { error: errorCode(error) };
  revalidatePath("/dashboard/staff");
  return { ok: true };
}

export async function updateStaff(userId: string, role: "manager" | "receptionist", branches: string[], active: boolean): Promise<StaffState> {
  let ctx;
  try {
    ctx = await assertOwner();
  } catch {
    return { error: "forbidden" };
  }
  const supabase = await createUserClient();
  const { error } = await supabase.rpc("upsert_staff_member", { p_org: ctx.org.id, p_user: userId, p_role: role, p_branch_ids: branches, p_active: active });
  if (error) return { error: errorCode(error) };
  revalidatePath("/dashboard/staff");
  return { ok: true };
}

export async function sendStaffReset(email: string): Promise<StaffState> {
  try {
    await assertOwner();
  } catch {
    return { error: "forbidden" };
  }
  const supabase = await createUserClient();
  await supabase.auth.resetPasswordForEmail(email, { redirectTo: `${serverEnv.appUrl}/auth/callback?next=/reset-password` });
  return { ok: true };
}
