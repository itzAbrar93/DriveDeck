#!/usr/bin/env node
/**
 * Development seed: creates a demo business, staff accounts and a super admin.
 * Usage: node --env-file=.env.local scripts/seed-dev.mjs
 * Refuses to run against a non-local Supabase URL unless SEED_ALLOW_REMOTE=true.
 */
import { createClient } from "@supabase/supabase-js";

const url = process.env.NEXT_PUBLIC_SUPABASE_URL;
const anon = process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY || process.env.NEXT_PUBLIC_SUPABASE_PUBLISHABLE_KEY;
const service = process.env.SUPABASE_SERVICE_ROLE_KEY || process.env.SUPABASE_SECRET_KEY;
if (!url || !anon || !service) throw new Error("Supabase env vars missing");
if (!/127\.0\.0\.1|localhost/.test(url) && process.env.SEED_ALLOW_REMOTE !== "true") throw new Error("Refusing to seed a remote project");

const admin = createClient(url, service, { auth: { persistSession: false } });
const PASSWORD = process.env.SEED_PASSWORD || "ping-demo-123";

async function ensureUser(email, fullName) {
  const { data: list } = await admin.auth.admin.listUsers({ perPage: 1000 });
  const found = list.users.find((u) => u.email === email);
  if (found) return found.id;
  const { data, error } = await admin.auth.admin.createUser({ email, password: PASSWORD, email_confirm: true, user_metadata: { full_name: fullName } });
  if (error) throw error;
  return data.user.id;
}

async function signedIn(email) {
  const c = createClient(url, anon, { auth: { persistSession: false } });
  const { error } = await c.auth.signInWithPassword({ email, password: PASSWORD });
  if (error) throw error;
  return c;
}

const adminId = await ensureUser("admin@ping.local", "PING Admin");
await admin.from("platform_admins").upsert({ user_id: adminId });

await ensureUser("owner@demo.ping.local", "Sara Owner");
const managerId = await ensureUser("manager@demo.ping.local", "Omar Manager");
const receptionId = await ensureUser("reception@demo.ping.local", "Lina Reception");
const owner = await signedIn("owner@demo.ping.local");

let { data: org } = await admin.from("organizations").select("id").eq("slug", "demo-cafe").maybeSingle();
if (!org) {
  const { data, error } = await owner.rpc("create_organization", { p_name: "Demo Café", p_slug: "demo-cafe", p_branch_name: "Olaya", p_locale: "ar" });
  if (error) throw error;
  org = { id: data };
}
const { data: branches } = await admin.from("branches").select("id, name, public_key").eq("organization_id", org.id);
for (const [uid, role] of [[managerId, "manager"], [receptionId, "receptionist"]]) {
  const { error } = await owner.rpc("upsert_staff_member", { p_org: org.id, p_user: uid, p_role: role, p_branch_ids: [branches[0].id], p_active: true });
  if (error && !/limit/.test(error.message)) throw error;
}

console.log("Seeded. Password for all accounts:", PASSWORD);
console.log("  super admin   admin@ping.local");
console.log("  owner         owner@demo.ping.local");
console.log("  manager       manager@demo.ping.local");
console.log("  receptionist  reception@demo.ping.local");
console.log("  registration  /q/" + branches[0].public_key);
