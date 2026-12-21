import { staffHandler, parseJson, unwrap, isUuid, type IdParams } from "@/lib/api";
import { AppError } from "@/lib/errors";
import { moveSchema } from "@/lib/validation";

export const POST = staffHandler<IdParams>(async ({ req, supabase, ctx }) => {
  const { id } = await ctx.params;
  if (!isUuid(id)) throw new AppError("not_found");
  const input = await parseJson(req, moveSchema);
  return unwrap(
    await supabase.rpc("staff_move_session", { p_session: id, p_direction: input.direction, p_expected_version: input.version }),
  ) as object;
});
