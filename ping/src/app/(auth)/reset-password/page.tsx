import { redirect } from "next/navigation";
import { getDict } from "@/lib/i18n/server";
import { getUser } from "@/lib/auth";
import { AuthShell } from "@/components/auth/auth-shell";
import { ResetForm } from "@/components/auth/forms";

export default async function ResetPage() {
  if (!(await getUser())) redirect("/forgot-password");
  const d = await getDict();
  return <AuthShell title={d.auth.updatePassword}><ResetForm /></AuthShell>;
}
