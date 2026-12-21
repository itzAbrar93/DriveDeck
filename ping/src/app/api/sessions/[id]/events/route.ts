import { staffHandler, isUuid, type IdParams } from "@/lib/api";
import { AppError } from "@/lib/errors";

export const GET = staffHandler<IdParams>(async ({ supabase, ctx }) => {
  const { id } = await ctx.params;
  if (!isUuid(id)) throw new AppError("not_found");
  const [{ data: events }, { data: notifications }] = await Promise.all([
    supabase.from("queue_events").select("id, event_type, from_status, to_status, actor_type, actor_user_id, data, created_at").eq("session_id", id).order("created_at"),
    supabase.from("notifications").select("id, channel, status, provider, error, created_at").eq("session_id", id).order("created_at"),
  ]);
  return { events: events ?? [], notifications: notifications ?? [] };
});
