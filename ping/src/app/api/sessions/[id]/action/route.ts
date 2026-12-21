import { after } from "next/server";
import { staffHandler, parseJson, unwrap, isUuid, type IdParams } from "@/lib/api";
import { AppError } from "@/lib/errors";
import { actionSchema } from "@/lib/validation";
import { afterPing } from "@/lib/notifications/service";

export const POST = staffHandler<IdParams>(async ({ req, supabase, userId, ctx }) => {
  const { id } = await ctx.params;
  if (!isUuid(id)) throw new AppError("not_found");
  const input = await parseJson(req, actionSchema);
  const result = unwrap(
    await supabase.rpc("staff_transition", { p_session: id, p_action: input.action, p_expected_version: input.version }),
  ) as { id: string; status: string; version: number };
  if (input.action === "ping") {
    // The customer's screen updates instantly via the database broadcast; push/SMS/WhatsApp follow.
    after(() => afterPing(id, userId));
  }
  return result;
});
