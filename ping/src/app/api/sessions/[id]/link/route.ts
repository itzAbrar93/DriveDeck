import { staffHandler, unwrap, isUuid, type IdParams } from "@/lib/api";
import { AppError } from "@/lib/errors";
import { newNonce, waitingUrl } from "@/lib/tokens";
import { createServiceClient } from "@/lib/supabase/server";

/** Returns the waiting link for a session the staff member can see (RLS-checked). */
export const GET = staffHandler<IdParams>(async ({ supabase, ctx }) => {
  const { id } = await ctx.params;
  if (!isUuid(id)) throw new AppError("not_found");
  // Access is decided by RLS on the user's client; the nonce itself is not readable by users.
  const { data: visible } = await supabase.from("queue_sessions").select("id").eq("id", id).maybeSingle();
  if (!visible) throw new AppError("not_found");
  const { data } = await createServiceClient().from("queue_sessions").select("guest_nonce, token_revoked_at, token_expires_at").eq("id", id).single();
  if (!data) throw new AppError("not_found");
  return { url: waitingUrl(data.guest_nonce), expires_at: data.token_expires_at, revoked: !!data.token_revoked_at };
});

/** Rotates the link: the previous one stops working immediately. */
export const POST = staffHandler<IdParams>(async ({ supabase, ctx }) => {
  const { id } = await ctx.params;
  if (!isUuid(id)) throw new AppError("not_found");
  const nonce = newNonce();
  unwrap(await supabase.rpc("staff_rotate_link", { p_session: id, p_nonce: nonce }));
  return { url: waitingUrl(nonce) };
});
