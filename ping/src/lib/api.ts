import "server-only";
import { NextResponse } from "next/server";
import type { z } from "zod";
import { createUserClient } from "@/lib/supabase/server";
import { AppError, errorResponse } from "@/lib/errors";
import { assertSameOrigin } from "@/lib/request";
import { rateLimit } from "@/lib/rate-limit";

type UserClient = Awaited<ReturnType<typeof createUserClient>>;

/** Wraps a staff API handler: same-origin check, authentication, per-user rate limit, error mapping. */
export function staffHandler<C>(
  fn: (args: { req: Request; supabase: UserClient; userId: string; ctx: C }) => Promise<Response | object>,
  opts: { limit?: number } = {},
) {
  return async (req: Request, ctx: C) => {
    try {
      if (req.method !== "GET") assertSameOrigin(req);
      const supabase = await createUserClient();
      const { data } = await supabase.auth.getUser();
      if (!data.user) throw new AppError("unauthenticated");
      await rateLimit(`staff:${data.user.id}`, opts.limit ?? 240, 60);
      const out = await fn({ req, supabase, userId: data.user.id, ctx });
      return out instanceof Response ? out : NextResponse.json(out);
    } catch (err) {
      return errorResponse(err);
    }
  };
}

export async function parseJson<T extends z.ZodType>(req: Request, schema: T): Promise<z.infer<T>> {
  const body = await req.json().catch(() => {
    throw new AppError("invalid_input");
  });
  const parsed = schema.safeParse(body);
  if (!parsed.success) {
    const phone = parsed.error.issues.find((i) => i.message === "invalid_phone");
    throw new AppError(phone ? "invalid_input" : "invalid_input", phone ? "invalid_phone" : parsed.error.issues[0]?.path.join("."));
  }
  return parsed.data;
}

/** Throws the database error so errorResponse can map its code. */
export function unwrap<T>(res: { data: T; error: unknown }): T {
  if (res.error) throw res.error;
  return res.data;
}

export type IdParams = { params: Promise<{ id: string }> };

export function isUuid(v: string) {
  return /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(v);
}
