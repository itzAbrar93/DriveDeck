import { notFound } from "next/navigation";
import QRCode from "qrcode";
import { requireManager } from "@/lib/auth";
import { serverEnv } from "@/lib/env";
import { BranchSettingsForm } from "./settings-form";

export const metadata = { title: "Branch settings" };

export default async function BranchSettingsPage({ params }: PageProps<"/dashboard/branches/[id]">) {
  const { id } = await params;
  const ctx = await requireManager();
  const branch = ctx.branches.find((b) => b.id === id);
  if (!branch) notFound();
  const registrationUrl = `${serverEnv.appUrl}/q/${branch.public_key}`;
  const qr = await QRCode.toDataURL(`${registrationUrl}?src=qr`, { width: 480, margin: 1, errorCorrectionLevel: "M", color: { dark: "#0E1116", light: "#FFFFFF" } });
  return (
    <BranchSettingsForm
      branch={branch}
      registrationUrl={registrationUrl}
      qr={qr}
      features={ctx.subscription.plan.features ?? {}}
      canDeactivate={ctx.role === "owner"}
    />
  );
}
