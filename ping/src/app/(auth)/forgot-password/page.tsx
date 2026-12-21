import { getDict } from "@/lib/i18n/server";
import { AuthShell } from "@/components/auth/auth-shell";
import { ForgotForm } from "@/components/auth/forms";

export default async function ForgotPage() {
  const d = await getDict();
  return <AuthShell title={d.auth.resetTitle}><ForgotForm /></AuthShell>;
}
