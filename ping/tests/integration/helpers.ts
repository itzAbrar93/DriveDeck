import { createClient, type SupabaseClient } from "@supabase/supabase-js";
import { randomBytes } from "node:crypto";

/**
 * Integration helpers. These tests run against a LOCAL Supabase stack (`supabase start`) and create
 * throwaway users and organizations with random names. They refuse to run against a remote project.
 */
export const URL_ = process.env.NEXT_PUBLIC_SUPABASE_URL ?? "";
const ANON = process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY ?? "";
const SERVICE = process.env.SUPABASE_SERVICE_ROLE_KEY ?? "";

export const enabled = /^http:\/\/(127\.0\.0\.1|localhost):/.test(URL_) && !!ANON && !!SERVICE;

const opts = { auth: { persistSession: false, autoRefreshToken: false } };
export const service = (): SupabaseClient => createClient(URL_, SERVICE, opts);
export const anon = (): SupabaseClient => createClient(URL_, ANON, opts);

export const rid = () => randomBytes(5).toString("hex");
export const nonce = () => randomBytes(18).toString("base64url");
export const phone = () => "+9665" + String(Math.floor(Math.random() * 1e8)).padStart(8, "0");

export async function makeUser(label = "u"): Promise<{ id: string; email: string; password: string; client: SupabaseClient }> {
  const email = `${label}-${rid()}@test.ping.local`;
  const password = "test-pass-" + rid();
  const { data, error } = await service().auth.admin.createUser({ email, password, email_confirm: true, user_metadata: { full_name: label } });
  if (error) throw error;
  const client = anon();
  const { error: e2 } = await client.auth.signInWithPassword({ email, password });
  if (e2) throw e2;
  return { id: data.user.id, email, password, client };
}

export async function makeOrg(planCode?: string) {
  const owner = await makeUser("owner");
  const slug = "t-" + rid();
  const { data: orgId, error } = await owner.client.rpc("create_organization", { p_name: "Org " + slug, p_slug: slug, p_branch_name: "Main", p_locale: "en" });
  if (error) throw error;
  if (planCode) await setPlan(orgId, planCode);
  const { data: branch } = await service().from("branches").select("*").eq("organization_id", orgId).single();
  return { owner, orgId: orgId as string, branch: branch as { id: string; public_key: string; organization_id: string } };
}

export async function setPlan(orgId: string, code: string) {
  const db = service();
  const { data: plan } = await db.from("subscription_plans").select("id").eq("code", code).single();
  const { error } = await db.from("subscriptions").update({ plan_id: plan!.id, status: "active", current_period_end: new Date(Date.now() + 30 * 864e5).toISOString() }).eq("organization_id", orgId);
  if (error) throw error;
}

export async function addStaff(owner: SupabaseClient, orgId: string, role: "manager" | "receptionist", branchIds: string[]) {
  const u = await makeUser(role);
  const { error } = await owner.rpc("upsert_staff_member", { p_org: orgId, p_user: u.id, p_role: role, p_branch_ids: branchIds, p_active: true });
  if (error) throw error;
  return u;
}

export async function staffCreate(client: SupabaseClient, branchId: string, extra: Record<string, unknown> = {}) {
  const { data, error } = await client.rpc("staff_create_session", { p_branch: branchId, p_name: null, p_phone: null, p_party: null, p_notes: null, p_nonce: nonce(), ...extra });
  if (error) throw error;
  return data as { id: string; ticket_code: string; ticket_number: number; version: number };
}

export async function publicRegister(branchKey: string, extra: Record<string, unknown> = {}) {
  const n = nonce();
  const { data, error } = await service().rpc("public_register", { p_branch_key: branchKey, p_name: null, p_phone: null, p_party: null, p_consent: false, p_nonce: n, p_source: "qr", ...extra });
  return { data: data as { id: string; ticket_number: number; ticket_code: string } | null, error, nonce: n };
}

/** Error code raised by a database function (the exception MESSAGE). */
export const code = (e: { message?: string } | null) => e?.message ?? null;
