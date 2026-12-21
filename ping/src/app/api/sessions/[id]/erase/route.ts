import { staffHandler, unwrap, isUuid, type IdParams } from "@/lib/api";
import { AppError } from "@/lib/errors";

export const POST = staffHandler<IdParams>(async ({ supabase, ctx }) => {
  const { id } = await ctx.params;
  if (!isUuid(id)) throw new AppError("not_found");
  unwrap(await supabase.rpc("erase_session_personal_data", { p_session: id }));
  return { ok: true };
});
