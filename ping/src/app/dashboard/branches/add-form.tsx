"use client";
import { useActionState } from "react";
import { Plus } from "lucide-react";
import { createBranch } from "./actions";
import { useDict } from "@/lib/i18n/client";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";

export function AddBranchForm({ orgId }: { orgId: string }) {
  const d = useDict();
  const [state, action, pending] = useActionState(createBranch, null);
  return (
    <form action={action} className="flex flex-wrap gap-2">
      <input type="hidden" name="orgId" value={orgId} />
      <Input name="name" required maxLength={120} placeholder={d.branches.newName} className="min-w-60 flex-1" aria-label={d.branches.newName} />
      <Button type="submit" disabled={pending}><Plus className="h-4 w-4" />{d.branches.add}</Button>
      {state?.error && <p role="alert" className="w-full text-sm text-st-no-show">{(d.errors as Record<string, string>)[state.error] ?? d.errors.generic}</p>}
    </form>
  );
}
