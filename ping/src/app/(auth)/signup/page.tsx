import Link from "next/link";
import { getDict } from "@/lib/i18n/server";
import { AuthShell } from "@/components/auth/auth-shell";
import { SignupForm } from "@/components/auth/forms";

export const metadata = { title: "Create account" };

export default async function SignupPage() {
  const d = await getDict();
  return (
    <AuthShell title={d.auth.signupTitle} subtitle={d.auth.signupSubtitle} footer={<>{d.auth.haveAccount} <Link className="font-semibold text-signal-text hover:underline" href="/login">{d.auth.signIn}</Link></>}>
      <SignupForm />
    </AuthShell>
  );
}
