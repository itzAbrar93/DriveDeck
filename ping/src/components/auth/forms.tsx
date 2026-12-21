"use client";
import Link from "next/link";
import { useActionState } from "react";
import { signIn, signUp, requestReset, updatePassword, type FormState } from "@/app/(auth)/actions";
import { useDict } from "@/lib/i18n/client";
import { Button } from "@/components/ui/button";
import { Field, Input } from "@/components/ui/input";

function useMessage(state: FormState) {
  const d = useDict();
  if (!state) return null;
  if (state.error) return { tone: "error" as const, text: (d.errors as Record<string, string>)[state.error] ?? d.errors.generic };
  const map: Record<string, string> = { check_email: d.auth.checkEmail, reset_sent: d.auth.resetSent, password_updated: d.auth.passwordUpdated };
  return state.message ? { tone: "ok" as const, text: map[state.message] ?? state.message } : null;
}

function Message({ state }: { state: FormState }) {
  const m = useMessage(state);
  if (!m) return null;
  return <p role={m.tone === "error" ? "alert" : "status"} className={m.tone === "error" ? "rounded-xl bg-st-no-show/10 px-3 py-2 text-sm text-st-no-show" : "rounded-xl bg-st-arrived/10 px-3 py-2 text-sm text-st-arrived"}>{m.text}</p>;
}

export function LoginForm({ next }: { next?: string }) {
  const d = useDict();
  const [state, action, pending] = useActionState(signIn, null);
  return (
    <form action={action} className="space-y-4">
      <input type="hidden" name="next" value={next ?? ""} />
      <Field label={d.common.email} htmlFor="email"><Input id="email" name="email" type="email" autoComplete="email" required dir="ltr" /></Field>
      <Field label={d.common.password} htmlFor="password"><Input id="password" name="password" type="password" autoComplete="current-password" required dir="ltr" /></Field>
      <Message state={state} />
      <Button type="submit" size="lg" className="w-full" disabled={pending}>{pending ? d.auth.signingIn : d.auth.signIn}</Button>
      <div className="text-center text-sm"><Link className="text-signal-text hover:underline" href="/forgot-password">{d.auth.forgot}</Link></div>
    </form>
  );
}

export function SignupForm() {
  const d = useDict();
  const [state, action, pending] = useActionState(signUp, null);
  return (
    <form action={action} className="space-y-4">
      <input type="hidden" name="locale" value={d.meta.locale} />
      <Field label={d.auth.fullName} htmlFor="fullName"><Input id="fullName" name="fullName" autoComplete="name" required maxLength={120} /></Field>
      <Field label={d.common.email} htmlFor="email"><Input id="email" name="email" type="email" autoComplete="email" required dir="ltr" /></Field>
      <Field label={d.common.password} hint={d.errors.weak_password} htmlFor="password"><Input id="password" name="password" type="password" autoComplete="new-password" minLength={8} required dir="ltr" /></Field>
      <Message state={state} />
      <Button type="submit" size="lg" className="w-full" disabled={pending}>{d.auth.createAccount}</Button>
      <p className="text-xs text-muted">{d.auth.agree}</p>
    </form>
  );
}

export function ForgotForm() {
  const d = useDict();
  const [state, action, pending] = useActionState(requestReset, null);
  return (
    <form action={action} className="space-y-4">
      <Field label={d.common.email} htmlFor="email"><Input id="email" name="email" type="email" required dir="ltr" /></Field>
      <Message state={state} />
      <Button type="submit" size="lg" className="w-full" disabled={pending}>{d.auth.sendReset}</Button>
    </form>
  );
}

export function ResetForm() {
  const d = useDict();
  const [state, action, pending] = useActionState(updatePassword, null);
  return (
    <form action={action} className="space-y-4">
      <Field label={d.auth.newPassword} htmlFor="password"><Input id="password" name="password" type="password" minLength={8} autoComplete="new-password" required dir="ltr" /></Field>
      <Message state={state} />
      <Button type="submit" size="lg" className="w-full" disabled={pending}>{d.auth.updatePassword}</Button>
      {state?.message === "password_updated" && <div className="text-center text-sm"><Link className="text-signal-text hover:underline" href="/dashboard">→</Link></div>}
    </form>
  );
}
