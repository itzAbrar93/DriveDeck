import QRCode from "qrcode";
import { staffHandler, isUuid, type IdParams } from "@/lib/api";
import { AppError } from "@/lib/errors";
import { serverEnv } from "@/lib/env";

/** Downloadable QR code (PNG or SVG) for a branch's self-registration link. */
export const GET = staffHandler<IdParams>(async ({ req, supabase, ctx }) => {
  const { id } = await ctx.params;
  if (!isUuid(id)) throw new AppError("not_found");
  const { data } = await supabase.from("branches").select("name, public_key").eq("id", id).maybeSingle();
  if (!data) throw new AppError("not_found");
  const url = `${serverEnv.appUrl}/q/${data.public_key}?src=qr`;
  const format = new URL(req.url).searchParams.get("format") === "svg" ? "svg" : "png";
  const filename = `ping-qr-${data.public_key}.${format}`;
  if (format === "svg") {
    const svg = await QRCode.toString(url, { type: "svg", margin: 2, errorCorrectionLevel: "M", color: { dark: "#0E1116", light: "#FFFFFF" } });
    return new Response(svg, { headers: { "Content-Type": "image/svg+xml", "Content-Disposition": `attachment; filename="${filename}"` } });
  }
  const png = await QRCode.toBuffer(url, { type: "png", width: 1200, margin: 2, errorCorrectionLevel: "M", color: { dark: "#0E1116", light: "#FFFFFF" } });
  return new Response(new Uint8Array(png), { headers: { "Content-Type": "image/png", "Content-Disposition": `attachment; filename="${filename}"` } });
});
