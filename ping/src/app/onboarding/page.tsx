import { redirect } from "next/navigation";
import { getStaffContext, getUser } from "@/lib/auth";
import { getDict } from "@/lib/i18n/server";
import { AuthShell } from "@/components/auth/auth-shell";
import { OnboardingForm } from "./form";

export const metadata = { title: "Set up" };

export default async function OnboardingPage() {
  if (!(await getUser())) redirect("/login");
  if (await getStaffContext()) redirect("/dashboard");
  const d = await getDict();
  return (
    <AuthShell title={d.onboarding.title} subtitle={d.onboarding.subtitle}>
      <OnboardingForm />
    </AuthShell>
  );
}
