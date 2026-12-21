import { notFound } from "next/navigation";
import QRCode from "qrcode";
import { requireManager } from "@/lib/auth";
import { serverEnv } from "@/lib/env";
import { getDict } from "@/lib/i18n/server";
import { PingLogo } from "@/components/brand/logo";
import { PrintButton } from "./print-button";

export default async function PosterPage({ params }: PageProps<"/dashboard/branches/[id]/poster">) {
  const { id } = await params;
  const ctx = await requireManager();
  const branch = ctx.branches.find((b) => b.id === id);
  if (!branch) notFound();
  const d = await getDict();
  const url = `${serverEnv.appUrl}/q/${branch.public_key}?src=qr`;
  const svg = await QRCode.toString(url, { type: "svg", margin: 0, errorCorrectionLevel: "M", color: { dark: "#0E1116", light: "#FFFFFF" } });
  return (
    <div className="fixed inset-0 z-50 overflow-auto bg-white text-[#0E1116] print:static">
      <div className="mx-auto flex min-h-full max-w-[210mm] flex-col items-center justify-between gap-8 p-12 text-center">
        <div>
          {ctx.org.logo_url ? (
            // eslint-disable-next-line @next/next/no-img-element
            <img src={ctx.org.logo_url} alt="" className="mx-auto h-24 object-contain" />
          ) : (
            <div className="text-4xl font-extrabold">{ctx.org.name}</div>
          )}
          <div className="mt-2 text-xl text-[#5B6472]">{branch.name}</div>
        </div>
        <div>
          <h1 className="text-5xl font-extrabold leading-tight">{d.branches.posterTitle}</h1>
          <p className="mt-3 text-2xl text-[#5B6472]">{d.branches.posterBody}</p>
        </div>
        <div className="w-[120mm] max-w-full rounded-3xl border-8 border-[#FF5A1F] p-6" dangerouslySetInnerHTML={{ __html: svg }} />
        <div className="flex flex-col items-center gap-2 text-sm text-[#5B6472]">
          <PingLogo size={30} />
          <span dir="ltr">{url.replace(/^https?:\/\//, "").replace("?src=qr", "")}</span>
        </div>
        <PrintButton label={d.common.print} />
      </div>
    </div>
  );
}
