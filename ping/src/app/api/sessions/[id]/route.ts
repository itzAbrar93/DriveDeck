import { staffHandler, parseJson, unwrap, isUuid, type IdParams } from "@/lib/api";
import { AppError } from "@/lib/errors";
import { editSessionSchema } from "@/lib/validation";

export const PATCH = staffHandler<IdParams>(async ({ req, supabase, ctx }) => {
  const { id } = await ctx.params;
  if (!isUuid(id)) throw new AppError("not_found");
  const input = await parseJson(req, editSessionSchema);
  return unwrap(
    await supabase.rpc("staff_update_session", {
      p_session: id,
      p_expected_version: input.version,
      p_name: input.name,
      p_phone: input.phone,
      p_party: input.partySize,
      p_notes: input.notes,
    }),
  ) as object;
});
