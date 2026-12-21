"use server";

import { redirect } from "next/navigation";
import { z } from "zod";
import { createUserClient } from "@/lib/supabase/server";
import { slugSchema } from "@/lib/validation";
import { errorCode } from "@/lib/errors";

const schema = z.object({
  name: z.string().trim().min(2).max(120),
  slug: slugSchema,
  branchName: z.string().trim().max(120).optional(),
  locale: z.enum(["ar", "en"]),
});

export async function createOrganization(_: { error?: string } | null, form: FormData) {
  const parsed = schema.safeParse({
    name: form.get("name"),
    slug: form.get("slug"),
    branchName: form.get("branchName") || undefined,
    locale: form.get("locale"),
  });
  if (!parsed.success) return { error: "invalid_input" };
  const supabase = await createUserClient();
  const { error } = await supabase.rpc("create_organization", {
    p_name: parsed.data.name,
    p_slug: parsed.data.slug,
    p_branch_name: parsed.data.branchName ?? null,
    p_locale: parsed.data.locale,
  });
  if (error) return { error: errorCode(error) };
  redirect("/dashboard");
}
