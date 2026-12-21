"use server";

import { revalidatePath } from "next/cache";
import { createUserClient } from "@/lib/supabase/server";
import { errorCode } from "@/lib/errors";

export async function setAccepting(branchId: string, accepting: boolean) {
  const supabase = await createUserClient();
  const { data, error } = await supabase.from("branches").update({ accepting_customers: accepting }).eq("id", branchId).select("id");
  if (error) return { error: errorCode(error) };
  if (!data?.length) return { error: "forbidden" };
  revalidatePath(`/dashboard/queue/${branchId}`);
  return { ok: true };
}
