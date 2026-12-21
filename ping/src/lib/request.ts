import "server-only";

/** Best-effort client IP for rate limiting. Configure TRUSTED_IP_HEADER for your hosting platform. */
export function clientIp(req: Request): string {
  const header = (process.env.TRUSTED_IP_HEADER || "x-forwarded-for").toLowerCase();
  const raw = req.headers.get(header) || req.headers.get("x-real-ip") || "";
  const first = raw.split(",")[0]?.trim();
  return first && first.length <= 64 ? first : "unknown";
}

/** Rejects cross-site state-changing requests (defence in depth on top of SameSite cookies). */
export function assertSameOrigin(req: Request) {
  const origin = req.headers.get("origin");
  if (!origin) return; // non-browser clients / same-origin navigations without Origin
  const host = req.headers.get("x-forwarded-host") || req.headers.get("host");
  try {
    if (new URL(origin).host !== host) throw new Error("cross_origin");
  } catch {
    throw Object.assign(new Error("forbidden"), { message: "forbidden" });
  }
}
