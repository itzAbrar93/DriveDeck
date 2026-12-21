import { staffHandler, parseJson, unwrap } from "@/lib/api";
import { createSessionSchema } from "@/lib/validation";
import { newNonce, waitingUrl } from "@/lib/tokens";

export const POST = staffHandler(async ({ req, supabase }) => {
  const input = await parseJson(req, createSessionSchema);
  const nonce = newNonce();
  const created = unwrap(
    await supabase.rpc("staff_create_session", {
      p_branch: input.branchId,
      p_name: input.name,
      p_phone: input.phone,
      p_party: input.partySize,
      p_notes: input.notes,
      p_nonce: nonce,
    }),
  ) as { id: string; ticket_code: string; version: number };
  return { ...created, url: waitingUrl(nonce) };
});
