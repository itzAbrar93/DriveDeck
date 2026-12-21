"use server";

import { redirect } from "next/navigation";
import { headers } from "next/headers";
import { z } from "zod";
import { createUserClient } from "@/lib/supabase/server";
import { rateLimit } from "@/lib/rate-limit";
import { serverEnv } from "@/lib/env";

export type FormState = { error?: string; message?: string } | null;

async function ipBucket(prefix: string, limit: number) {
  const h = await headers();
  const ip = (h.get(process.env.TRUSTED_IP_HEADER || "x-forwarded-for") || "").split(",")[0]?.trim() || "unknown";
  try {
    await rateLimit(`${prefix}:${ip}`, limit, 600);
    return null;
  } catch {
    return "rate_limited";
  }
}

function safeNext(next: unknown) {
  return typeof next === "string" && next.startsWith("/") && !next.startsWith("//") ? next : "/dashboard";
}

export async function signIn(_: FormState, form: FormData): Promise<FormState> {
  const limited = await ipBucket("login", 30);
  if (limited) return { error: limited };
  const email = String(form.get("email") || "").trim();
  const password = String(form.get("password") || "");
  const supabase = await createUserClient();
  const { error } = await supabase.auth.signInWithPassword({ email, password });
  if (error) return { error: "invalid_credentials" };
  redirect(safeNext(form.get("next")));
}

const signupSchema = z.object({
  fullName: z.string().trim().min(1).max(120),
  email: z.email().max(200),
  password: z.string().min(8).max(200),
});

export async function signUp(_: FormState, form: FormData): Promise<FormState> {
  const limited = await ipBucket("signup", 10);
  if (limited) return { error: limited };
  const parsed = signupSchema.safeParse({ fullName: form.get("fullName"), email: form.get("email"), password: form.get("password") });
  if (!parsed.success) return { error: parsed.error.issues.some((i) => i.path[0] === "password") ? "weak_password" : "invalid_input" };
  const locale = form.get("locale") === "en" ? "en" : "ar";
  const supabase = await createUserClient();
  const { data, error } = await supabase.auth.signUp({
    email: parsed.data.email,
    password: parsed.data.password,
    options: { data: { full_name: parsed.data.fullName, locale }, emailRedirectTo: `${serverEnv.appUrl}/auth/callback?next=/onboarding` },
  });
  if (error) return { error: /registered|exists/i.test(error.message) ? "email_taken" : error.message.includes("Password") ? "weak_password" : "invalid_input" };
  if (!data.session) return { message: "check_email" };
  redirect("/onboarding");
}

export async function requestReset(_: FormState, form: FormData): Promise<FormState> {
  const limited = await ipBucket("reset", 5);
  if (limited) return { error: limited };
  const email = String(form.get("email") || "").trim();
  const supabase = await createUserClient();
  await supabase.auth.resetPasswordForEmail(email, { redirectTo: `${serverEnv.appUrl}/auth/callback?next=/reset-password` });
  // Same response whether or not the account exists (no account enumeration).
  return { message: "reset_sent" };
}

export async function updatePassword(_: FormState, form: FormData): Promise<FormState> {
  const password = String(form.get("password") || "");
  if (password.length < 8) return { error: "weak_password" };
  const supabase = await createUserClient();
  const { error } = await supabase.auth.updateUser({ password });
  if (error) return { error: "unauthenticated" };
  return { message: "password_updated" };
}
