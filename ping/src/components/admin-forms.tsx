"use client";
import { useActionState, useState } from "react";
import type { AdminState } from "@/app/admin/actions";
import { useDict } from "@/lib/i18n/client";
import { Button } from "@/components/ui/button";

/** Generic form wrapper for admin server actions with status feedback. */
export function ActionForm({ action, children, submit, className }: {
  action: (s: AdminState, f: FormData) => Promise<AdminState>;
  children: React.ReactNode;
  submit: string;
  className?: string;
}) {
  const d = useDict();
  const [state, run, pending] = useActionState(action, null);
  return (
    <form action={run} className={className ?? "grid gap-4 sm:grid-cols-2"}>
      {children}
      <div className="flex items-center gap-3 sm:col-span-2">
        <Button type="submit" disabled={pending}>{submit}</Button>
        {state?.error && <span role="alert" className="text-sm text-st-no-show">{(d.errors as Record<string, string>)[state.error] ?? d.errors.generic}</span>}
        {state?.ok && <span role="status" className="text-sm text-st-arrived">{d.common.saved}</span>}
      </div>
    </form>
  );
}

export function StatusToggle({ orgId, status, run }: { orgId: string; status: "active" | "suspended"; run: (id: string, s: "active" | "suspended", reason: string) => Promise<AdminState> }) {
  const d = useDict();
  const [reason, setReason] = useState("");
  const [busy, setBusy] = useState(false);
  return (
    <div className="flex flex-wrap items-center gap-2">
      {status === "active" && <input value={reason} onChange={(e) => setReason(e.target.value)} placeholder={d.admin.suspendReason} className="h-9 min-w-48 flex-1 rounded-lg border border-border bg-surface px-3 text-sm" />}
      <Button
        size="sm"
        variant={status === "active" ? "danger" : "success"}
        disabled={busy}
        onClick={async () => {
          if (!confirm(d.common.confirm + "?")) return;
          setBusy(true);
          await run(orgId, status === "active" ? "suspended" : "active", reason);
          setBusy(false);
        }}
      >
        {status === "active" ? d.admin.suspend : d.admin.reactivate}
      </Button>
    </div>
  );
}
