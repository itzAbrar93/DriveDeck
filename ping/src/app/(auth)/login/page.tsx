import Link from "next/link";
import { getDict } from "@/lib/i18n/server";
import { AuthShell } from "@/components/auth/auth-shell";
import { LoginForm } from "@/components/auth/forms";

export const metadata = { title: "Sign in" };

export default async function LoginPage({ searchParams }: PageProps<"/login">) {
  const d = await getDict();
  const next = (await searchParams).next;
  return (
    <AuthShell title={d.auth.loginTitle} footer={<>{d.auth.noAccount} <Link className="font-semibold text-signal-text hover:underline" href="/signup">{d.landing.navStart}</Link></>}>
      <LoginForm next={typeof next === "string" ? next : undefined} />
    </AuthShell>
  );
}
